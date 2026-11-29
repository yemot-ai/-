package com.yemotai.hakolmitmunah

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredProject(val layers: List<EditorLayer>, val backgroundColor: Int)

object ProjectStore {
    private fun projectDirectory(context: Context): File =
        File(context.filesDir, "hakol_mitmunah_project").apply { mkdirs() }

    fun save(context: Context, layers: List<EditorLayer>, backgroundColor: Int) {
        val dir = projectDirectory(context)
        val array = JSONArray()
        layers.forEachIndexed { index, layer ->
            val item = JSONObject()
            item.put("id", layer.id)
            when (layer) {
                is PhotoLayer -> {
                    val name = "photo_$index.png"
                    File(dir, name).outputStream().use { layer.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    item.put("type", "photo")
                    item.put("file", name)
                    item.put("x", layer.x); item.put("y", layer.y)
                    item.put("scale", layer.scale); item.put("rotation", layer.rotation)
                    item.put("base", layer.isBase)
                }
                is TextLayer -> {
                    item.put("type", "text")
                    item.put("text", layer.text)
                    item.put("x", layer.x); item.put("y", layer.y)
                    item.put("size", layer.size); item.put("color", layer.color)
                    item.put("bold", layer.bold); item.put("rotation", layer.rotation)
                    item.put("outline", layer.outline)
                }
                is BrushLayer -> {
                    item.put("type", "brush")
                    item.put("color", layer.color); item.put("width", layer.width)
                    val points = JSONArray()
                    layer.points.forEach { p ->
                        points.put(JSONObject().put("x", p.x).put("y", p.y))
                    }
                    item.put("points", points)
                }
            }
            array.put(item)
        }
        val root = JSONObject().put("version", 1).put("background", backgroundColor).put("layers", array)
        File(dir, "project.json").writeText(root.toString())
    }

    fun load(context: Context): StoredProject? {
        return try {
            val dir = projectDirectory(context)
            val file = File(dir, "project.json")
            if (!file.exists()) null else {
            val root = JSONObject(file.readText())
        val array = root.getJSONArray("layers")
        val layers = buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val id = item.getString("id")
                when (item.getString("type")) {
                    "photo" -> {
                        val bitmap = BitmapFactory.decodeFile(File(dir, item.getString("file")).absolutePath)
                        if (bitmap != null) add(PhotoLayer(
                            id = id, bitmap = bitmap,
                            x = item.optDouble("x", 0.5).toFloat(),
                            y = item.optDouble("y", 0.5).toFloat(),
                            scale = item.optDouble("scale", 0.42).toFloat(),
                            rotation = item.optDouble("rotation", 0.0).toFloat(),
                            isBase = item.optBoolean("base", false)
                        ))
                    }
                    "text" -> add(TextLayer(
                        id = id, text = item.optString("text"),
                        x = item.optDouble("x", 0.5).toFloat(),
                        y = item.optDouble("y", 0.5).toFloat(),
                        size = item.optDouble("size", 0.065).toFloat(),
                        color = item.optInt("color", android.graphics.Color.WHITE),
                        bold = item.optBoolean("bold", true),
                        rotation = item.optDouble("rotation", 0.0).toFloat(),
                        outline = item.optBoolean("outline", true)
                    ))
                    "brush" -> {
                        val pointsJson = item.optJSONArray("points") ?: JSONArray()
                        val points = (0 until pointsJson.length()).map { p ->
                            val point = pointsJson.getJSONObject(p)
                            BrushPoint(point.optDouble("x", 0.0).toFloat(), point.optDouble("y", 0.0).toFloat())
                        }
                        add(BrushLayer(id, points, item.optInt("color", android.graphics.Color.BLACK),
                            item.optDouble("width", 0.008).toFloat()))
                    }
                }
            }
        }
            StoredProject(layers, root.optInt("background", android.graphics.Color.WHITE))
            }
        } catch (_: Exception) {
            null
        }
    }
}
