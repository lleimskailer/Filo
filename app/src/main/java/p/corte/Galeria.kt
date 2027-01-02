package p.corte

import android.app.Activity
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.webkit.JavascriptInterface
import android.webkit.WebResourceResponse
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

const val PERMISO_GALERIA = 2

/** Galería propia: lista fotos y videos y los sirve a la página. */
class Galeria(private val act: Activity, private val web: WebView) {
    private val coleccion = MediaStore.Files.getContentUri("external")

    private fun permisos(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO"
        )
        else -> arrayOf("android.permission.READ_EXTERNAL_STORAGE")
    }

    @JavascriptInterface
    fun pedir() {
        act.runOnUiThread {
            if (permisos().any { act.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) avisar()
            else act.requestPermissions(permisos(), PERMISO_GALERIA)
        }
    }

    fun avisar() = web.evaluateJavascript("window.galOk&&galOk()", null)

    @JavascriptInterface
    fun lista(): String {
        val salida = JSONArray()
        try {
            val campos = arrayOf("_id", "media_type", "_display_name", "mime_type", "duration")
            act.contentResolver.query(coleccion, campos, "media_type IN (1,3)", null, "date_added DESC")?.use { c ->
                while (c.moveToNext() && salida.length() < 600) {
                    salida.put(
                        JSONObject()
                            .put("id", c.getLong(0))
                            .put("v", c.getInt(1) == 3)
                            .put("n", c.getString(2) ?: "archivo")
                            .put("m", c.getString(3) ?: "")
                            .put("d", c.getLong(4) / 1000)
                    )
                }
            }
        } catch (e: Exception) {
            // Sin acceso: se devuelve lo que haya
        }
        return salida.toString()
    }

    /** Responde a https://corte.local/media/ID y /thumb/ID */
    fun servir(url: Uri): WebResourceResponse? {
        if (url.host != "corte.local" || url.pathSegments.size != 2) return null
        val id = url.pathSegments[1].toLongOrNull() ?: return null
        val uri = ContentUris.withAppendedId(coleccion, id)
        return try {
            when (url.pathSegments[0]) {
                "media" -> WebResourceResponse(
                    act.contentResolver.getType(uri) ?: "application/octet-stream",
                    null,
                    act.contentResolver.openInputStream(uri)
                )
                "thumb" -> {
                    val bytes = ByteArrayOutputStream()
                    act.contentResolver.loadThumbnail(uri, Size(240, 240), null)
                        .compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bytes)
                    WebResourceResponse("image/jpeg", null, ByteArrayInputStream(bytes.toByteArray()))
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}
