package com.example.wechatsfx

import android.app.AlertDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.page_in, R.anim.page_out)
    }
    private lateinit var repo: SfxRepository
    private lateinit var adapter: QuickListAdapter
    private lateinit var listQuick: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<android.view.View>(R.id.rootSettings).background =
            android.graphics.drawable.LayerDrawable(
                arrayOf(
                    android.graphics.drawable.ColorDrawable(0xFFF4F4F2.toInt()),
                    HatchDrawable()
                )
            )

        repo = SfxRepository(this)

        // 不透明度（24 格分段进度条）
        val seg = findViewById<EfSegBar>(R.id.seekAlpha)
        val label = findViewById<TextView>(R.id.tvAlphaValue)
        seg.progress = prefs.getInt(KEY_ALPHA, 40)
        label.text = "${seg.progress}%"
        seg.onProgressChange = { value ->
            label.text = "$value%"
            prefs.edit().putInt(KEY_ALPHA, value).apply()
            updatePreview()
        }

        // 显示音效名
        val switch = findViewById<EfSwitch>(R.id.switchShowName)
        switch.isChecked = prefs.getBoolean(KEY_SHOW_NAME, true)
        switch.onCheckedChange = { value ->
            prefs.edit().putBoolean(KEY_SHOW_NAME, value).apply()
            updatePreview()
        }

        // 启用快捷音效
        val quickSwitch = findViewById<EfSwitch>(R.id.switchQuick)
        val quickTitle = findViewById<TextView>(R.id.quickTitle)
        val quickList = findViewById<ListView>(R.id.listQuick)
        val quickAdd = findViewById<Button>(R.id.btnAddQuick)
        fun updateQuickVisibility(enabled: Boolean) {
            val state = if (enabled) android.view.View.VISIBLE else android.view.View.GONE
            quickTitle.visibility = state
            quickList.visibility = state
            quickAdd.visibility = state
        }
        quickSwitch.isChecked = prefs.getBoolean(KEY_QUICK_ENABLED, true)
        quickSwitch.onCheckedChange = { value ->
            prefs.edit().putBoolean(KEY_QUICK_ENABLED, value).apply()
            updateQuickVisibility(value)
            if (value) {
                playQuickListAnim()
            }
        }
        updateQuickVisibility(quickSwitch.isChecked)

        // 悬浮窗大小（三段选择）
        val sizeViews = listOf(
            findViewById<TextView>(R.id.sizeSmall),
            findViewById<TextView>(R.id.sizeMedium),
            findViewById<TextView>(R.id.sizeLarge)
        )
        fun updateSizeViews(selected: Int) {
            sizeViews.forEachIndexed { index, view ->
                val on = index == selected
                view.setBackgroundColor(if (on) 0xFF161616.toInt() else 0xFFFFFFFF.toInt())
                view.setTextColor(if (on) 0xFFFFFFFF.toInt() else 0xFF161616.toInt())
            }
        }
        var currentSize = prefs.getInt(KEY_SIZE, 1).coerceIn(0, 2)
        updateSizeViews(currentSize)
        sizeViews.forEachIndexed { index, view ->
            view.setOnClickListener {
                currentSize = index
                prefs.edit().putInt(KEY_SIZE, index).apply()
                updateSizeViews(index)
                updatePreview()
            }
        }

        // 悬浮窗个性化分组（展开：逐行通电）
        val personalizeHeader = findViewById<android.view.View>(R.id.personalizeHeader)
        val personalizeContent = findViewById<android.view.ViewGroup>(R.id.personalizeContent)
        val personalizeArrow = findViewById<TextView>(R.id.personalizeArrow)
        personalizeHeader.setOnClickListener {
            if (personalizeContent.visibility == android.view.View.VISIBLE) {
                personalizeContent.visibility = android.view.View.GONE
                personalizeArrow.text = "▾"
            } else {
                personalizeContent.visibility = android.view.View.VISIBLE
                personalizeArrow.text = "▴"
                val mech = android.view.animation.PathInterpolator(0.7f, 0f, 0.2f, 1f)
                for (i in 0 until personalizeContent.childCount) {
                    val child = personalizeContent.getChildAt(i)
                    child.alpha = 0f
                    child.translationY = 10 * resources.displayMetrics.density
                    child.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(260L)
                        .setStartDelay(i * 100L)
                        .setInterpolator(mech)
                        .start()
                }
            }
        }

        // 快捷音效：上面显示已添加，点一下移除
        val list = findViewById<ListView>(R.id.listQuick)
        listQuick = list
        adapter = QuickListAdapter(this, mutableListOf())
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val target = quickSfx().getOrNull(position) ?: return@setOnItemClickListener
            val order = quickOrder()
            order.remove(target.file.absolutePath)
            saveQuickOrder(order)
            loadQuick()
            Toast.makeText(this, "已移除：${target.name}", Toast.LENGTH_SHORT).show()
        }

        findViewById<EfButton>(R.id.btnAddQuick).primary = true
        findViewById<EfButton>(R.id.btnAddQuick).setOnClickListener {
            showAddDialog()
        }

        loadQuick()
        updatePreview()
        if (prefs.getBoolean(KEY_QUICK_ENABLED, true)) {
            playQuickListAnim()
        }
    }

    private fun playQuickListAnim() {
        adapter.animateAll = true
        adapter.notifyDataSetChanged()
        listQuick.postDelayed({ adapter.animateAll = false }, 1500L)
    }

    private fun updatePreview() {
        val preview = findViewById<android.view.View>(R.id.previewFloat) ?: return
        val state = preview.findViewById<TextView>(R.id.tvFloatState)
        val sfx = preview.findViewById<TextView>(R.id.tvFloatSfx)

        preview.alpha = prefs.getInt(KEY_ALPHA, 40) / 100f
        sfx.visibility =
            if (prefs.getBoolean(KEY_SHOW_NAME, true)) android.view.View.VISIBLE else android.view.View.GONE

        val density = resources.displayMetrics.density
        val size = prefs.getInt(KEY_SIZE, 1)
        val widthDp = when (size) {
            0 -> 76
            2 -> 140
            else -> 108
        }
        val heightDp = when (size) {
            0 -> 46
            2 -> 86
            else -> 64
        }
        preview.layoutParams = android.widget.FrameLayout.LayoutParams(
            (widthDp * density).toInt(),
            (heightDp * density).toInt()
        ).apply {
            gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
        }

        when (size) {
            0 -> {
                state.textSize = 9f
                sfx.textSize = 7f
                preview.setPadding(8, 3, 8, 3)
            }
            2 -> {
                state.textSize = 18f
                sfx.textSize = 13f
            }
            else -> {
                state.textSize = 13f
                sfx.textSize = 10f
                preview.setPadding(12, 8, 12, 8)
            }
        }
        state.text = "预备"
        sfx.text = repo.current()?.name ?: "未选音效"
    }

    private fun quickOrder(): MutableList<String> {
        val raw = prefs.getString(KEY_QUICK_ORDER, null)
        if (raw != null) return raw.split("\n").filter { it.isNotBlank() }.toMutableList()
        return (prefs.getStringSet(KEY_QUICK, emptySet()) ?: emptySet()).toMutableList()
    }

    private fun saveQuickOrder(order: List<String>) {
        prefs.edit()
            .putString(KEY_QUICK_ORDER, order.joinToString("\n"))
            .putStringSet(KEY_QUICK, order.toSet())
            .apply()
    }

    private fun quickSfx(): List<Sfx> {
        val order = quickOrder()
        return order.mapNotNull { path ->
            repo.sfx.firstOrNull { it.file.absolutePath == path }
        }
    }

    private fun loadQuick() {
        adapter.clear()
        quickSfx().forEach { adapter.add(it.name) }
        adapter.notifyDataSetChanged()
    }

    private fun showAddDialog() {
        val order = quickOrder()
        val candidates = repo.sfx.filter { it.file.absolutePath !in order }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "所有音效都已添加", Toast.LENGTH_SHORT).show()
            return
        }
        val dialog = android.app.Dialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_add_quick, null)
        view.background = CutPanelDrawable(26 * resources.displayMetrics.density)
        val list = view.findViewById<ListView>(R.id.dialogList)
        var selected = 0
        val dialogAdapter = object : ArrayAdapter<String>(
            this,
            R.layout.item_dialog_sfx,
            R.id.dialogItemName,
            candidates.map { it.name }
        ) {
            override fun getView(
                position: Int,
                convertView: android.view.View?,
                parent: android.view.ViewGroup
            ): android.view.View {
                val itemView = super.getView(position, convertView, parent)
                itemView.setBackgroundColor(
                    if (position == selected) 0xFFFFF900.toInt() else android.graphics.Color.TRANSPARENT
                )
                return itemView
            }
        }
        list.adapter = dialogAdapter
        list.setOnItemClickListener { _, _, position, _ ->
            selected = position
            dialogAdapter.notifyDataSetChanged()
        }
        view.findViewById<TextView>(R.id.dialogAdd).setOnClickListener {
            val target = candidates[selected]
            order.add(target.file.absolutePath)
            saveQuickOrder(order)
            adapter.animateIndex = quickSfx()
                .indexOfFirst { it.file.absolutePath == target.file.absolutePath }
            loadQuick()
            dialog.dismiss()
        }
        view.findViewById<TextView>(R.id.dialogCancel).setOnClickListener {
            dialog.dismiss()
        }
        dialog.setContentView(view)
        dialog.window?.setWindowAnimations(R.style.EfDialogAnim)
        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        )
        dialog.show()
    }

    companion object {
        const val KEY_ALPHA = "overlay_alpha"
        const val KEY_SHOW_NAME = "show_sfx_name"
        const val KEY_QUICK = "quick_paths"
        const val KEY_QUICK_ORDER = "quick_order"
        const val KEY_QUICK_ENABLED = "quick_enabled"
        const val KEY_SIZE = "overlay_size"
    }
}
