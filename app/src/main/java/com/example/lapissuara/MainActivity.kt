package com.example.lapissuara

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

class MainActivity : Activity() {

    private lateinit var web: WebView
    private var pendingPerm: PermissionRequest? = null
    private var fileCb: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC

        web = WebView(this)
        setContentView(web)

        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false

        web.addJavascriptInterface(SaveBridge(), "AndroidSave")

        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    val wantsMic = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                    if (!wantsMic) {
                        request.deny()
                    } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    } else {
                        pendingPerm = request
                        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_PERM)
                    }
                }
            }

            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCb?.onReceiveValue(null)
                fileCb = callback
                return try {
                    startActivityForResult(params!!.createIntent(), REQ_FILE)
                    true
                } catch (e: Exception) {
                    fileCb = null
                    false
                }
            }
        }

        // Base URL https://localhost agar dianggap konteks aman (mic dan decode audio jalan).
        val html = assets.open("index.html").bufferedReader().use { it.readText() }
        web.loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null)
    }

    /** Jembatan simpan berkas ke folder Download, dikirim potongan demi potongan dari JS. */
    private inner class SaveBridge {
        private var out: OutputStream? = null
        private var uri: Uri? = null

        @JavascriptInterface
        fun begin(name: String, mime: String): Boolean {
            try {
                closeQuietly()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val v = ContentValues()
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    v.put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1)
                    val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                    if (u == null) return false
                    uri = u
                    out = contentResolver.openOutputStream(u)
                } else {
                    val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    if (dir == null) return false
                    dir.mkdirs()
                    out = FileOutputStream(File(dir, name))
                }
                return out != null
            } catch (e: Exception) {
                return false
            }
        }

        @JavascriptInterface
        fun chunk(b64: String): Boolean {
            try {
                val o = out
                if (o == null) return false
                o.write(Base64.decode(b64, Base64.DEFAULT))
                return true
            } catch (e: Exception) {
                return false
            }
        }

        @JavascriptInterface
        fun end(): Boolean {
            try {
                val o = out
                if (o == null) return false
                o.flush()
                o.close()
                out = null
                val u = uri
                if (u != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val v = ContentValues()
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    contentResolver.update(u, v, null, null)
                    uri = null
                }
                return true
            } catch (e: Exception) {
                return false
            }
        }

        private fun closeQuietly() {
            try {
                out?.close()
            } catch (e: Exception) {
            }
            out = null
            uri = null
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERM) {
            val r = pendingPerm
            pendingPerm = null
            if (r != null) {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    r.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                } else {
                    r.deny()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_FILE) {
            fileCb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCb = null
        }
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private companion object {
        const val REQ_PERM = 1
        const val REQ_FILE = 2
    }
}
