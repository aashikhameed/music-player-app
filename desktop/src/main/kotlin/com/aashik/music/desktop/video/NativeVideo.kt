package com.aashik.music.desktop.video

import java.io.File

/** WKWebView hosted in the app window (native/videoview.m). macOS only; all calls are safe from any thread. */
internal object NativeVideo {
    /** False when the bridge can't be loaded (not macOS, or built without it). */
    val available: Boolean by lazy {
        runCatching {
            val lib = File.createTempFile("videoview", ".dylib").apply { deleteOnExit() }
            NativeVideo::class.java.getResourceAsStream("/libvideoview.dylib")!!.use { input -> lib.outputStream().use { input.copyTo(it) } }
            System.load(lib.absolutePath)
        }.onFailure { println("[Video] native player unavailable: ${it.message}") }.isSuccess
    }

    external fun load(html: String, baseUrl: String)
    external fun eval(js: String)
    external fun setFrame(x: Double, y: Double, width: Double, height: Double)
    external fun setVisible(visible: Boolean)
    external fun close()
    external fun poll(): String
}
