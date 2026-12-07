package uz.ar.maishiytexnika.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray

/**
 * Katalogdagi bitta maishiy texnika buyumi.
 *
 * 3D model `assets/models/<id>.glb`, miniatyura esa `assets/thumbnails/<id>.png` da saqlanadi.
 * O'lchamlar santimetrda va modelning haqiqiy (1:1) o'lchamiga mos keladi.
 */
data class Appliance(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val widthCm: Int,
    val heightCm: Int,
    val depthCm: Int,
) {
    val modelPath: String get() = "models/$id.glb"
    val thumbnailPath: String get() = "thumbnails/$id.png"
    val sizeLabel: String get() = "$widthCm × $depthCm × $heightCm sm"
}

object Catalog {
    /** `assets/catalog.json` faylidan katalogni o'qiydi. */
    fun load(context: Context): List<Appliance> {
        val json = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            Appliance(
                id = o.getString("id"),
                name = o.getString("name"),
                category = o.getString("category"),
                description = o.getString("description"),
                widthCm = o.getInt("width_cm"),
                heightCm = o.getInt("height_cm"),
                depthCm = o.getInt("depth_cm"),
            )
        }
    }

    /** Miniatyuralarni bir marta yuklab, xotirada saqlaydi. */
    private val thumbnailCache = HashMap<String, Bitmap>()

    fun thumbnail(context: Context, appliance: Appliance): Bitmap? =
        thumbnailCache[appliance.id] ?: runCatching {
            context.assets.open(appliance.thumbnailPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.also { thumbnailCache[appliance.id] = it }
}
