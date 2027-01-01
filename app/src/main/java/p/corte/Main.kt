package p.corte

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private const val ELEGIR = 1

class Main : Activity() {
    private lateinit var web: WebView
    private var pendiente: ValueCallback<Array<Uri>>? = null
    private lateinit var guardado: Guardado

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
        }
        guardado = Guardado(contentResolver)
        web.addJavascriptInterface(guardado, "Android")
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean = elegir(callback, params)
        }

        // El contenedor deja sitio al teclado y a la muesca de la cámara
        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(0xFF0B0D12.toInt())
        raiz.addView(web)
        setContentView(raiz)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, insets ->
            val i = insets.getInsets(
                WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }
        pantallaCompleta()

        // Misma dirección base que antes: así se conservan tus proyectos guardados
        val html = assets.open("index.html").bufferedReader().use { it.readText() }
        web.loadDataWithBaseURL("https://corte.local/", html, "text/html", "UTF-8", null)
    }

    private fun pantallaCompleta() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) pantallaCompleta()
    }

    private fun elegir(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams
    ): Boolean {
        pendiente?.onReceiveValue(null)
        pendiente = callback
        val audio = params.acceptTypes.firstOrNull()?.startsWith("audio") == true
        val tipos = if (audio) arrayOf("audio/*") else arrayOf("video/*", "image/*")
        val intent = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, tipos)
            .putExtra(
                Intent.EXTRA_ALLOW_MULTIPLE,
                params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            )
        return try {
            startActivityForResult(intent, ELEGIR)
            true
        } catch (e: android.content.ActivityNotFoundException) {
            pendiente = null
            false
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != ELEGIR) return
        var uris: Array<Uri>? = null
        if (resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            uris = if (clip != null) {
                Array(clip.itemCount) { clip.getItemAt(it).uri }
            } else {
                data.data?.let { arrayOf(it) }
            }
        }
        pendiente?.onReceiveValue(uris)
        pendiente = null
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
