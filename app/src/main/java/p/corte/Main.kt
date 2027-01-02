package p.corte

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
    private var espera: Intent? = null
    private lateinit var galeria: Galeria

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
        galeria = Galeria(this, web)
        web.addJavascriptInterface(galeria, "Galeria")
        web.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldInterceptRequest(
                view: android.webkit.WebView,
                request: android.webkit.WebResourceRequest
            ): android.webkit.WebResourceResponse? = galeria.servir(request.url)
        }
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
        val pedido = params.acceptTypes.firstOrNull().orEmpty()
        val tipos = when {
            pedido.startsWith("audio") -> arrayOf("audio/*")
            pedido == "video/*" || pedido == "image/*" -> arrayOf(pedido)
            else -> arrayOf("video/*", "image/*")
        }
        val intent = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, tipos)
            .putExtra(
                Intent.EXTRA_ALLOW_MULTIPLE,
                params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            )
        // Antes de abrir el selector se pide permiso para leer los archivos
        val permisos = if (Build.VERSION.SDK_INT >= 33) arrayOf(
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_AUDIO"
        ) else arrayOf("android.permission.READ_EXTERNAL_STORAGE")
        espera = intent
        if (permisos.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
            requestPermissions(permisos, ELEGIR)
        } else abrir()
        return true
    }

    private fun abrir() {
        val intent = espera ?: return
        espera = null
        try {
            startActivityForResult(intent, ELEGIR)
        } catch (e: android.content.ActivityNotFoundException) {
            pendiente?.onReceiveValue(null)
            pendiente = null
        }
    }

    // El selector del sistema funciona aunque se niegue el permiso
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode == ELEGIR) abrir()
        if (requestCode == PERMISO_GALERIA) galeria.avisar()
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
