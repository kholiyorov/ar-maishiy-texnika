package uz.ar.maishiytexnika.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** AR-sahna skrinshotini telefon galereyasiga ("Pictures/AR Texnika") saqlaydi. */
object GallerySaver {
    private const val ALBUM = "AR Texnika"

    /** @return saqlangan rasm joylashuvi (foydalanuvchiga ko'rsatish uchun) yoki xato bo'lsa null */
    suspend fun save(context: Context, bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        val name = "AR_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Galereya › Pictures/$ALBUM/$name"
            } else {
                // Android 9 va undan eski: ilovaning o'z rasmlar papkasi (ruxsat talab qilinmaydi)
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), ALBUM)
                dir.mkdirs()
                val file = File(dir, name)
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/jpeg"), null)
                file.absolutePath
            }
        }.getOrNull()
    }
}
