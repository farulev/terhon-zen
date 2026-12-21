package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Explicit searches use Android intents instead of guessing screen coordinates. */
class SearchPhoneClient(
    private val request: Search,
    private val kiwixPackage: String? = null,
    private val browserPackages: Set<String> = emptySet(),
) : ModelClient {
    data class Search(val target: Target, val query: String)
    enum class Target { GOOGLE, KIWIX, WIKIMED }
    private var turns = 0

    override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                              onTextDelta: (String) -> Unit): ModelTurn {
        fun call(name: String, args: kotlinx.serialization.json.JsonObject): ModelTurn {
            check(tools.any { it.name == name }) { "Search tool unavailable: $name" }
            return ModelTurn(null, listOf(InputItem.FunctionCall("search-${++turns}",name,args.toString())),null)
        }
        fun finish(summary: String, ok: Boolean, stay: Boolean) = call("finish",buildJsonObject {
            put("summary",summary); put("success",ok); put("stay_in_app",stay)
        })
        if (turns == 0) {
            val uri = if (request.target == Target.GOOGLE) googleUri(request.query)
                else kiwixPackage?.let { kiwixUri(it,request.query) }
            if (uri == null) return finish("Kiwix search is not available on this device. Install the reader and open a ZIM archive.",false,false)
            return call("open_uri", buildJsonObject { put("uri",uri) })
        }
        val result = input.filterIsInstance<InputItem.FunctionOutput>().lastOrNull()?.output.orEmpty()
        if (result.startsWith("ERROR") || result.startsWith("CANCELLED") || result.startsWith("STOPPED"))
            return finish("Search could not be opened. No retry was made.",false,false)
        val pkg = result.lineSequence().firstOrNull { it.startsWith("app: ") }
            ?.removePrefix("app: ")?.substringBefore(" |")?.trim()
        val targetVisible = if (request.target == Target.GOOGLE) pkg in browserPackages else pkg == kiwixPackage
        val queryVisible = result.lineSequence().any {
            it.trimStart().startsWith("[") && it.contains(request.query,ignoreCase=true)
        }
        if (targetVisible && queryVisible)
            return finish("Search opened for: ${request.query}. Review the results on the screen.",true,true)
        if (turns < 5 && tools.any { it.name == "get_screen" }) {
            kotlinx.coroutines.delay(750)
            return call("get_screen", buildJsonObject { put("screenshot",false) })
        }

        return finish(if (targetVisible) "Search request opened, but results were not verified. Check the displayed app."
            else "Android accepted the search request, but the destination could not be verified.",false,targetVisible)
    }

    companion object {
        private val english = listOf(
            Regex("""^(?:open\s+)?(google|kiwix|wikimed)\s+(?:(?:and|then)\s+)?(?:find|search(?:\s+for)?|look\s+up)\s+(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(?:search(?:\s+for)?|find|look\s+up)\s+(.+?)\s+(?:in|on|using)\s+(google|kiwix|wikimed)$""",RegexOption.IGNORE_CASE)
        )
        private val russian = listOf(
            Regex("""^(?:\u043e\u0442\u043a\u0440\u043e\u0439\s+)?(google|kiwix|wikimed|\u0433\u0443\u0433\u043b|\u043a\u0438\u0432\u0438\u043a\u0441)\s+(?:\u0438\s+)?(?:\u043d\u0430\u0439\u0434\u0438|\u043f\u043e\u0438\u0449\u0438|\u043f\u043e\u0438\u0441\u043a)\s+(.+)$""",RegexOption.IGNORE_CASE),
            Regex("""^(?:\u043d\u0430\u0439\u0434\u0438|\u043f\u043e\u0438\u0449\u0438)\s+(.+?)\s+\u0432\s+(google|kiwix|wikimed|\u0433\u0443\u0433\u043b\u0435?|\u043a\u0438\u0432\u0438\u043a\u0441\u0435?)$""",RegexOption.IGNORE_CASE)
        )
        fun parse(text: String): Search? {
            val clean = PhoneCommandPrefix.clean(text)
            for (patterns in listOf(english,russian)) for ((i,p) in patterns.withIndex()) {
                val m=p.matchEntire(clean) ?: continue
                val name=m.groupValues[if(i==0)1 else 2].lowercase()
                val query=m.groupValues[if(i==0)2 else 1].trim().trimEnd('?').trim().trim('"','\u00ab','\u00bb').trim()
                if(query.isEmpty() || query.length>380 || query.any { it.isISOControl() }) return null
                val target=when(name){
                    "kiwix","\u043a\u0438\u0432\u0438\u043a\u0441","\u043a\u0438\u0432\u0438\u043a\u0441\u0435" -> Target.KIWIX
                    "wikimed" -> Target.WIKIMED
                    else -> Target.GOOGLE
                }
                return Search(target,query)
            }
            return null
        }
        private fun encode(s: String) = URLEncoder.encode(s,StandardCharsets.UTF_8.name()).replace("+","%20")
        fun googleUri(query: String) = "https://www.google.com/search?q=" + encode(query)
        fun kiwixUri(pkg: String,query: String): String? {
            if (pkg !in setOf("org.kiwix.kiwixmobile","org.kiwix.kiwixmobile.standalone","org.kiwix.kiwixcustomwikimed")) return null
            return "intent:#Intent;action=android.intent.action.PROCESS_TEXT;type=text/plain;package=$pkg;S.android.intent.extra.PROCESS_TEXT=${encode(query)};B.android.intent.extra.PROCESS_TEXT_READONLY=true;end"
        }
    }
}
