package com.phoneuse.organism

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.kiwix.libzim.Archive
import org.kiwix.libzim.Query
import org.kiwix.libzim.Searcher
import org.kiwix.libzim.SuggestionSearcher
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Built-in offline knowledge (alpha113) on top of the official Kiwix libraries (org.kiwix:libkiwix, libzim + Xapian).
 * Reads ZIM archives (Wikipedia, WikiMed...) stored in the app's own folder or picked by the user, searches them with
 * the archive's full-text index (title suggestions as fallback) and returns plain-text excerpts for the model.
 * Nothing leaves the phone; downloads only start from an explicit user tap.
 */
object KiwixLibrary {
    data class CatalogItem(val prefix: String, val title: String, val approxSize: String)
    data class RemoteZim(val item: CatalogItem, val file: String, val size: String) { val url get() = "https://download.kiwix.org/zim/wikipedia/$file" }
    data class LocalZim(val name: String, val title: String, val sizeBytes: Long, val articles: Int, val fulltext: Boolean, val source: String)
    data class Hit(val zim: String, val title: String, val path: String, val text: String)

    /** Curated, resolved to the newest file in the Kiwix mirror at download time. */
    val catalog = listOf(
        CatalogItem("wikipedia_ru_top_mini", "Wikipedia RU: top articles (short)", "~220 MB"),
        CatalogItem("wikipedia_en_top_mini", "Wikipedia EN: top articles (short)", "~280 MB"),
        CatalogItem("wikipedia_ru_medicine_nopic", "WikiMed RU: medicine", "~130 MB"),
        CatalogItem("wikipedia_en_medicine_nopic", "WikiMed EN: medicine", "~1 GB"),
        CatalogItem("wikipedia_ru_all_mini", "Wikipedia RU: all articles (short)", "~5.6 GB"),
        CatalogItem("wikipedia_en_all_mini", "Wikipedia EN: all articles (short)", "~13 GB"),
    )

    private val lock = Mutex()
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS).build()
    @Volatile private var nativeState: Boolean? = null
    private val open = HashMap<String, Archive>()
    /** Picked files: the descriptor has to outlive the archive, so it is kept here for the process. */
    private val pfds = HashMap<String, ParcelFileDescriptor>()

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("terhon_kiwix", Context.MODE_PRIVATE)
    fun dir(c: Context): File = File(c.getExternalFilesDir(null) ?: c.filesDir, "zim").apply { mkdirs() }

    /** Loads libkiwix/libzim once. False on ABIs the library is not bundled for (32-bit) or when loading fails. */
    fun nativeReady(c: Context): Boolean {
        nativeState?.let { return it }
        synchronized(this) {
            nativeState?.let { return it }
            val ok = try { org.kiwix.libkiwix.JNIKiwix(c.applicationContext); true }
            catch (t: Throwable) { android.util.Log.w("KiwixLibrary", "libkiwix unavailable", t); false }
            nativeState = ok
            return ok
        }
    }

    private fun pickedUris(c: Context): Set<String> = prefs(c).getStringSet("picked", emptySet()).orEmpty()

    /** User picked a .zim through the system file picker (any folder, SD card); access is persisted. */
    fun addPicked(c: Context, uri: Uri) {
        runCatching { c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs(c).edit().putStringSet("picked", pickedUris(c) + uri.toString()).apply()
    }

    private fun openArchive(c: Context, key: String): Archive? {
        open[key]?.let { return it }
        val a = runCatching {
            if (key.startsWith("content:")) {
                val pfd: ParcelFileDescriptor = c.contentResolver.openFileDescriptor(Uri.parse(key), "r") ?: return@runCatching null
                pfds[key] = pfd
                Archive(pfd.fileDescriptor)
            } else Archive(key)
        }.getOrNull() ?: return null
        open[key] = a
        return a
    }

    private fun keys(c: Context): List<String> =
        dir(c).listFiles { f -> f.isFile && f.name.endsWith(".zim") && f.length() > 0 }.orEmpty().sortedBy { it.name }.map { it.absolutePath } +
            pickedUris(c).toList()

    suspend fun installed(c: Context): List<LocalZim> = withContext(Dispatchers.IO) {
        if (!nativeReady(c)) return@withContext emptyList()
        lock.withLock {
            keys(c).mapNotNull { k ->
                val a = openArchive(c, k) ?: return@mapNotNull null
                val title = runCatching { a.getMetadata("Title") }.getOrNull()?.takeIf { it.isNotBlank() } ?: k.substringAfterLast('/').removeSuffix(".zim")
                LocalZim(k, title, runCatching { a.filesize }.getOrDefault(0L), runCatching { a.articleCount }.getOrDefault(0),
                    runCatching { a.hasFulltextIndex() }.getOrDefault(false), if (k.startsWith("content:")) "picked" else "app")
            }
        }
    }

    fun hasAny(c: Context): Boolean = keys(c).isNotEmpty()

    /** Full-text search across every installed ZIM; up to [limit] hits with a plain-text excerpt of each article. */
    suspend fun search(c: Context, query: String, limit: Int = 3, excerptChars: Int = 900): List<Hit> = withContext(Dispatchers.IO) {
        val q = query.trim().take(200)
        if (q.isEmpty() || !nativeReady(c)) return@withContext emptyList()
        lock.withLock {
            val hits = ArrayList<Hit>()
            for (k in keys(c)) {
                if (hits.size >= limit) break
                val a = openArchive(c, k) ?: continue
                val paths = LinkedHashMap<String, String>()
                runCatching {
                    if (a.hasFulltextIndex()) {
                        val s = Searcher(a)
                        val it = s.search(Query(q)).getResults(0, limit)
                        while (it.hasNext() && paths.size < limit) { val e = it.next(); paths[e.path] = e.title }
                    }
                }
                if (paths.isEmpty()) runCatching {
                    val it = SuggestionSearcher(a).suggest(q).getResults(0, limit)
                    while (it.hasNext() && paths.size < limit) { val e = it.next(); paths[e.path] = e.title }
                }
                for ((path, title) in paths) {
                    if (hits.size >= limit) break
                    val text = runCatching {
                        val item = a.getEntryByPath(path).getItem(true)
                        if (!item.mimetype.startsWith("text/html")) return@runCatching ""
                        htmlToText(String(item.data.data, Charsets.UTF_8))
                    }.getOrDefault("")
                    if (text.isNotBlank()) hits += Hit(k.substringAfterLast('/'), title, path, text.take(excerptChars))
                }
            }
            hits
        }
    }

    internal fun htmlToText(html: String): String = html
        .replace(Regex("(?is)<(script|style|noscript|table|figure|sup)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?i)<br\\s*/?>|</p>|</h[1-6]>|</li>"), "\n")
        .replace(Regex("(?s)<[^>]+>"), " ")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
        .replace(Regex("\\n\\s*\\n+"), "\n").trim()

    /** Resolves the newest file of each curated archive from the Kiwix mirror listing. */
    suspend fun remoteCatalog(): List<RemoteZim> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("https://download.kiwix.org/zim/wikipedia/").build()
        val body = http.newCall(req).execute().use { r -> check(r.isSuccessful) { "HTTP " + r.code }; r.body.string() }
        val rows = Regex("""href="(wikipedia_[a-z0-9_]+_\d{4}-\d{2}\.zim)">[^<]*</a>\s+\S+ \S+\s+(\S+)""").findAll(body).map { it.groupValues[1] to it.groupValues[2] }.toList()
        catalog.mapNotNull { item ->
            rows.filter { (f, _) -> f.startsWith(item.prefix + "_") && Regex("""_\d{4}-\d{2}\.zim$""").containsMatchIn(f) && f.removePrefix(item.prefix + "_").matches(Regex("""\d{4}-\d{2}\.zim""")) }
                .maxByOrNull { it.first }?.let { (f, s) -> RemoteZim(item, f, s) }
        }
    }

    /** Android's DownloadManager does the resumable transfer into the app folder (no storage permission needed). */
    fun download(c: Context, z: RemoteZim, allowMobile: Boolean): Long {
        val dm = c.getSystemService(DownloadManager::class.java)
        val req = DownloadManager.Request(Uri.parse(z.url))
            .setTitle("Terhon offline: " + z.item.title)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(c, null, "zim/" + z.file)
            .setAllowedOverMetered(allowMobile)
        val id = dm.enqueue(req)
        prefs(c).edit().putLong("download", id).putString("download_name", z.item.title).apply()
        return id
    }

    data class DownloadState(val active: Boolean, val title: String = "", val percent: Int = -1, val failed: Boolean = false)
    fun downloadState(c: Context): DownloadState {
        val id = prefs(c).getLong("download", -1)
        if (id < 0) return DownloadState(false)
        val dm = c.getSystemService(DownloadManager::class.java)
        dm.query(DownloadManager.Query().setFilterById(id))?.use { cur ->
            if (!cur.moveToFirst()) return DownloadState(false)
            val status = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val title = prefs(c).getString("download_name", "") ?: ""
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> { prefs(c).edit().remove("download").apply(); DownloadState(false, title) }
                DownloadManager.STATUS_FAILED -> { prefs(c).edit().remove("download").apply(); DownloadState(false, title, failed = true) }
                else -> DownloadState(true, title, if (total > 0) (done * 100 / total).toInt() else -1)
            }
        }
        return DownloadState(false)
    }
    fun cancelDownload(c: Context) {
        val id = prefs(c).getLong("download", -1)
        if (id >= 0) c.getSystemService(DownloadManager::class.java).remove(id)
        prefs(c).edit().remove("download").apply()
    }

    /** Removes one archive from Terhon (deletes the app-folder file, or forgets a picked file without touching it). */
    suspend fun remove(c: Context, key: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            open.remove(key)?.let { runCatching { it.dispose() } }
            pfds.remove(key)?.let { runCatching { it.close() } }
            if (key.startsWith("content:")) prefs(c).edit().putStringSet("picked", pickedUris(c) - key).apply()
            else File(key).takeIf { it.parentFile == dir(c) }?.delete()
        }
    }

    /** The block given to the model when it answers offline; empty when nothing relevant was found. */
    suspend fun contextFor(c: Context, question: String, maxChars: Int = 900): String {
        val hits = runCatching { search(c, question, limit = 2, excerptChars = maxChars) }.getOrDefault(emptyList())
        if (hits.isEmpty()) return ""
        val per = maxChars / hits.size
        return hits.joinToString("\n\n") { "[" + it.title + "] " + it.text.take(per) }
    }
}
