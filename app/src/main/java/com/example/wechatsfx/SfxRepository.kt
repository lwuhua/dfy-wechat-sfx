package com.example.wechatsfx

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一个音效条目。 */
data class Sfx(val name: String, val file: File)

/**
 * 音效仓库：把导入的音频复制到 App 私有目录，元数据存在 SharedPreferences。
 * 只支持本地音频（系统文件选择器），不申请存储权限。
 */
class SfxRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("sfx", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "sfx").apply { mkdirs() }

    val sfx = mutableListOf<Sfx>()
    var selectedIndex: Int = -1
        private set

    init {
        load()
    }

    /** 导入一个音频 Uri，成功返回条目，失败返回 null。 */
    fun importAudio(uri: Uri): Sfx? {
        return try {
            val name = queryName(uri) ?: "音效_${System.currentTimeMillis()}"
            val dest = File(dir, "${System.currentTimeMillis()}_${sanitize(name)}")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null

            val item = Sfx(name, dest)
            sfx.add(item)
            if (selectedIndex < 0) selectedIndex = 0
            save()
            item
        } catch (e: Exception) {
            null
        }
    }

    fun select(index: Int) {
        if (index in sfx.indices) {
            selectedIndex = index
            save()
        }
    }

    fun delete(index: Int): Boolean {
        if (index !in sfx.indices) return false
        val removed = sfx.removeAt(index)
        removed.file.delete()
        if (selectedIndex >= sfx.size) selectedIndex = sfx.size - 1
        if (selectedIndex < 0 && sfx.isNotEmpty()) selectedIndex = 0
        save()
        return true
    }

    fun current(): Sfx? = sfx.getOrNull(selectedIndex)

    private fun load() {
        val arr = try {
            JSONArray(prefs.getString("list", "[]") ?: "[]")
        } catch (e: Exception) {
            JSONArray()
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val f = File(o.optString("path"))
            if (f.exists()) sfx.add(Sfx(o.optString("name"), f))
        }
        selectedIndex = prefs.getInt("selected", if (sfx.isEmpty()) -1 else 0)
        if (selectedIndex >= sfx.size) selectedIndex = sfx.size - 1
    }

    private fun save() {
        val arr = JSONArray()
        sfx.forEach {
            arr.put(JSONObject().put("name", it.name).put("path", it.file.absolutePath))
        }
        prefs.edit()
            .putString("list", arr.toString())
            .putInt("selected", selectedIndex)
            .apply()
    }

    private fun queryName(uri: Uri): String? {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return null
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[/\\\\:*?\"<>|]"), "_")
}
