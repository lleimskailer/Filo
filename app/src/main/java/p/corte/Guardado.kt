package p.corte

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import java.io.OutputStream

/** Recibe desde index.html el video exportado, por trozos, y lo guarda en Movies/Corte. */
class Guardado(private val resolver: ContentResolver) {
    private var salida: OutputStream? = null
    private var destino: Uri? = null

    @JavascriptInterface
    fun start(name: String, mime: String): Boolean = try {
        val datos = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, mime)
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Corte")
            put(MediaStore.Video.Media.IS_PENDING, 1) // oculto hasta terminar
        }
        destino = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, datos)
        salida = destino?.let { resolver.openOutputStream(it) }
        salida != null || descartar()
    } catch (e: Exception) {
        descartar()
    }

    @JavascriptInterface
    fun chunk(s: String): Boolean = try {
        salida!!.write(Base64.decode(s, Base64.DEFAULT))
        true
    } catch (e: Exception) {
        descartar()
    }

    @JavascriptInterface
    fun end(): Boolean = try {
        salida!!.close()
        val listo = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
        resolver.update(destino!!, listo, null, null)
        salida = null
        destino = null
        true
    } catch (e: Exception) {
        descartar()
    }

    /** Borra el archivo a medias. Siempre devuelve false. */
    private fun descartar(): Boolean {
        runCatching { salida?.close() }
        runCatching { destino?.let { resolver.delete(it, null, null) } }
        salida = null
        destino = null
        return false
    }
}
