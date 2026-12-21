package com.phoneuse.ui.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.graphics.YuvImage
import android.hardware.Camera
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.io.ByteArrayOutputStream

/** Foreground preview only. Frames stay in memory and are sampled at most once every two seconds. */
@Composable
internal fun LiveCameraPreview(
    frontCamera: Boolean,
    modifier: Modifier = Modifier,
    onFrame: (ByteArray) -> Unit,
    onStatus: (String) -> Unit,
) {
    val context = LocalContext.current
    val frame = rememberUpdatedState(onFrame)
    val status = rememberUpdatedState(onStatus)
    val view = remember(context) { LiveCameraView(context, { frame.value(it) }, { status.value(it) }) }
    val lifecycle = (LocalActivity.current as? LifecycleOwner)?.lifecycle
    DisposableEffect(view, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) view.dispose()
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer); view.dispose() }
    }
    AndroidView(factory = { view }, modifier = modifier, update = { it.selectCamera(frontCamera) })
}

/** Camera is deliberately owned by this visible view, never by a service. */
@Suppress("DEPRECATION")
private class LiveCameraView(
    context: Context,
    private val onFrame: (ByteArray) -> Unit,
    private val onStatus: (String) -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private val worker = HandlerThread("terhon-camera").apply { start() }
    private val handler = Handler(worker.looper)
    @Volatile private var disposed = false
    @Volatile private var previewSurface: SurfaceTexture? = null
    private var camera: Camera? = null
    private var front = false
    private var selectedFront = false
    private var lastFrameAt = 0L
    private var rotation = 0

    init { surfaceTextureListener = this }

    fun selectCamera(useFront: Boolean) {
        if (selectedFront == useFront) return
        selectedFront = useFront
        handler.post {
            if (disposed || front == useFront) return@post
            front = useFront
            releaseCamera()
            previewSurface?.let { open(it) }
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        previewSurface = surface
        handler.post { open(surface) }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        handler.post {
            if (previewSurface !== surface || disposed) return@post
            releaseCamera()
            open(surface)
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        previewSurface = null
        handler.post { releaseCamera() }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun report(message: String) { post { if (!disposed) onStatus(message) } }

    @SuppressLint("MissingPermission")
    private fun open(surface: SurfaceTexture) {
        if (disposed || previewSurface !== surface || camera != null) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            report("Camera permission required")
            return
        }
        try {
            val wanted = if (front) Camera.CameraInfo.CAMERA_FACING_FRONT else Camera.CameraInfo.CAMERA_FACING_BACK
            val id = (0 until Camera.getNumberOfCameras()).firstOrNull {
                val info = Camera.CameraInfo()
                Camera.getCameraInfo(it, info)
                info.facing == wanted
            } ?: error("Requested camera unavailable")
            val info = Camera.CameraInfo().also { Camera.getCameraInfo(id, it) }
            val opened = Camera.open(id)
            camera = opened
            if (disposed || previewSurface !== surface) { releaseCamera(); return }
            val parameters = opened.parameters
            val sizes = parameters.supportedPreviewSizes
            val size = sizes.filter { maxOf(it.width, it.height) <= 640 }.maxByOrNull { it.width * it.height }
                ?: sizes.minByOrNull { it.width * it.height }
                ?: error("Camera preview unavailable")
            require(size.width * size.height <= 1920 * 1080) { "Camera preview is too large" }
            parameters.setPreviewSize(size.width, size.height)
            parameters.previewFormat = ImageFormat.NV21
            if (parameters.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) == true) {
                parameters.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
            }
            parameters.supportedPreviewFpsRange?.filter { it[0] <= 15000 && it[1] >= 10000 }
                ?.minByOrNull { it[1] }?.let { parameters.setPreviewFpsRange(it[0], it[1]) }
            opened.parameters = parameters
            val degrees = when (display?.rotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            rotation = if (front) (info.orientation + degrees) % 360 else (info.orientation - degrees + 360) % 360
            opened.setDisplayOrientation(if (front) (360 - rotation) % 360 else rotation)
            val rotatedWidth = if (rotation % 180 == 0) size.width else size.height
            val rotatedHeight = if (rotation % 180 == 0) size.height else size.width
            post {
                if (!disposed && width > 0 && height > 0) {
                    val ratio = (rotatedWidth.toFloat() / rotatedHeight) / (width.toFloat() / height)
                    setTransform(Matrix().apply { setScale(maxOf(1f, ratio), maxOf(1f, 1f / ratio), width / 2f, height / 2f) })
                }
            }
            opened.setPreviewTexture(surface)
            lastFrameAt = -2000L
            opened.setPreviewCallbackWithBuffer { data, source ->
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (!disposed && previewSurface === surface && now - lastFrameAt >= 2000L) {
                        lastFrameAt = now
                        encode(data, size.width, size.height)?.let { if (!disposed && previewSurface === surface) onFrame(it) }
                    }
                } catch (_: Exception) {
                    report("Camera frame unavailable")
                } finally {
                    if (!disposed && camera === source && previewSurface === surface) runCatching { source.addCallbackBuffer(data) }
                }
            }
            repeat(2) { opened.addCallbackBuffer(ByteArray(size.width * size.height * 3 / 2)) }
            opened.startPreview()
            report(if (front) "Front camera on" else "Rear camera on")
        } catch (_: Exception) {
            releaseCamera()
            report("Camera unavailable. Voice can continue.")
        }
    }

    private fun encode(data: ByteArray, width: Int, height: Int): ByteArray? {
        val raw = ByteArrayOutputStream()
        if (!YuvImage(data, ImageFormat.NV21, width, height, null).compressToJpeg(Rect(0, 0, width, height), 65, raw)) return null
        val jpeg = raw.toByteArray()
        val decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return null
        var bitmap = decoded
        try {
            val scale = minOf(1f, 640f / maxOf(width, height))
            if (rotation != 0 || scale != 1f) {
                val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
                bitmap = Bitmap.createBitmap(decoded, 0, 0, width, height, matrix, true)
            }
            for (quality in intArrayOf(65, 45, 25)) {
                val output = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                if (output.size() <= 96 * 1024) return output.toByteArray()
            }
            return null
        } finally {
            if (bitmap !== decoded) bitmap.recycle()
            decoded.recycle()
        }
    }

    private fun releaseCamera() {
        val current = camera
        camera = null
        runCatching { current?.setPreviewCallbackWithBuffer(null) }
        runCatching { current?.stopPreview() }
        runCatching { current?.release() }
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        previewSurface = null
        handler.post { releaseCamera(); worker.quitSafely() }
    }
}
