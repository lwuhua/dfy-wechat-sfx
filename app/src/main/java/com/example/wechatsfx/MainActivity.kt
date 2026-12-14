package com.example.wechatsfx

import android.Manifest
import android.app.AlertDialog
import android.app.ActivityManager
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var repo: SfxRepository
    private lateinit var tvStatus: TextView
    private lateinit var adapter: SfxAdapter
    private lateinit var listSfx: ListView
    private var firstLaunch = true
    private var fromSettings = false
    private var selectionMode = false
    private val checked = mutableSetOf<Int>()

    private val pickAudio =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) importSfx(uri)
        }

    private val requestPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 纸白底 + 45° 斜线纹理
        findViewById<View>(R.id.rootMain).background =
            android.graphics.drawable.LayerDrawable(
                arrayOf(
                    android.graphics.drawable.ColorDrawable(0xFFF4F4F2.toInt()),
                    HatchDrawable()
                )
            )

        repo = SfxRepository(this)
        tvStatus = findViewById(R.id.tvStatus)

        val list = findViewById<ListView>(R.id.listSfx)
        listSfx = list
        adapter = SfxAdapter(this)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            if (adapter.dialogOpen) return@setOnItemClickListener
            resetRowFeedback(list)
            if (selectionMode) {
                if (checked.contains(position)) checked.remove(position) else checked.add(position)
                adapter.checked = checked
                adapter.notifyDataSetChanged()
                updateSelectionBar()
            } else {
                repo.select(position)
                refresh()
            }
        }
        adapter.onLongPress = { position ->
            adapter.dialogOpen = true
            confirmDelete(position)
        }

        findViewById<TextView>(R.id.btnSelectMode).setOnClickListener {
            selectionMode = !selectionMode
            if (!selectionMode) checked.clear()
            adapter.selectionMode = selectionMode
            adapter.checked = checked
            adapter.notifyDataSetChanged()
            updateSelectionBar()
        }
        findViewById<TextView>(R.id.btnDeleteSelected).setOnClickListener {
            deleteSelected()
        }

        findViewById<Button>(R.id.btnImport).setOnClickListener {
            pickAudio.launch(arrayOf("audio/*"))
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            toggleOverlay()
        }
        findViewById<EfButton>(R.id.btnOverlay).wipeOnPress = false
        findViewById<EfButton>(R.id.btnStarted).wipeOnPress = false
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            fromSettings = true
            startActivity(Intent(this, SettingsActivity::class.java))
            overridePendingTransition(R.anim.page_in, R.anim.page_out)
        }
        findViewById<Button>(R.id.btnStarted).setOnClickListener {
            findViewById<EfButton>(R.id.btnStarted).playInkFill {
                finish()
            }
        }

        requestNeededPermissions()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
        updateOverlayButton()
        if (firstLaunch || fromSettings) {
            firstLaunch = false
            fromSettings = false
            listSfx.postDelayed({
                listSfx.scheduleLayoutAnimation()
                listSfx.requestLayout()
            }, 60L)
        }
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            requestPermissions.launch(needed.toTypedArray())
        }
    }

    private fun importSfx(uri: Uri) {
        val item = repo.importAudio(uri)
        Toast.makeText(
            this,
            if (item != null) "已导入：${item.name}" else "导入失败",
            Toast.LENGTH_SHORT
        ).show()
        refresh()
    }

    private fun confirmDelete(position: Int) {
        val item = repo.sfx.getOrNull(position) ?: return
        AlertDialog.Builder(this)
            .setTitle("删除音效")
            .setMessage("确定删除「${item.name}」吗？")
            .setPositiveButton("删除") { _, _ ->
                repo.delete(position)
                refresh()
                Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .setOnDismissListener {
                adapter.dialogOpen = false
                resetRowFeedback(listSfx)
            }
            .show()
    }

    private fun showItemMenu(position: Int) {
        val item = repo.sfx.getOrNull(position) ?: return
        val actions = mutableListOf<String>()
        if (position != repo.selectedIndex) actions.add("设为当前音效")
        actions.add("删除")
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setItems(actions.toTypedArray()) { _, which ->
                if (actions[which] == "删除") {
                    confirmDelete(position)
                } else {
                    repo.select(position)
                    refresh()
                }
            }
            .show()
    }

    private fun updateSelectionBar() {
        val btnSelect = findViewById<TextView>(R.id.btnSelectMode)
        val btnDelete = findViewById<TextView>(R.id.btnDeleteSelected)
        btnSelect.text = if (selectionMode) "取消" else "多选"
        btnDelete.visibility = if (selectionMode) View.VISIBLE else View.GONE
        btnDelete.text = "（${checked.size}）删除选中"
    }

    private fun deleteSelected() {
        if (checked.isEmpty()) {
            Toast.makeText(this, "先勾选要删除的音效", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("删除音效")
            .setMessage("确定删除选中的 ${checked.size} 个音效吗？")
            .setPositiveButton("删除") { _, _ ->
                val count = checked.size
                checked.sortedDescending().forEach { repo.delete(it) }
                repo = SfxRepository(this)
                checked.clear()
                selectionMode = false
                refresh()
                Toast.makeText(this, "已删除 $count 个", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toggleOverlay() {
        val button = findViewById<EfButton>(R.id.btnOverlay)
        if (isOverlayRunning()) {
            stopService(Intent(this, FloatingService::class.java))
            button.playClose()
            button.postDelayed({ updateOverlayButton() }, 900L)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestNeededPermissions()
            return
        }
        if (repo.sfx.isEmpty()) {
            Toast.makeText(this, "先导入一个音效", Toast.LENGTH_SHORT).show()
            return
        }
        startForegroundService(Intent(this, FloatingService::class.java))
        button.playOpen()
        button.postDelayed({ updateOverlayButton() }, 900L)
    }

    private fun updateOverlayButton() {
        val running = isOverlayRunning()
        val button = findViewById<EfButton>(R.id.btnOverlay)
        button.text = if (running) "关闭悬浮窗" else "开启悬浮窗"
        button.primary = running
    }

    private fun isOverlayRunning(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.getRunningServices(100).any {
            it.service.className == FloatingService::class.java.name
        }
    }

    private fun resetRowFeedback(list: ListView) {
        val snap = android.view.animation.PathInterpolator(0.16f, 1f, 0.3f, 1f)
        for (i in 0 until list.childCount) {
            val child = list.getChildAt(i) ?: continue
            child.findViewById<View>(R.id.traceBar)?.animate()
                ?.scaleY(0f)?.setDuration(200)?.setInterpolator(snap)?.start()
            child.findViewById<View>(R.id.rowContent)?.animate()
                ?.translationX(0f)?.setDuration(200)?.setInterpolator(snap)?.start()
        }
    }

    private fun playRowPress(view: View) {
        val trace = view.findViewById<View>(R.id.traceBar) ?: return
        val content = view.findViewById<View>(R.id.rowContent) ?: return
        val shift = 6 * resources.displayMetrics.density
        trace.animate().scaleY(1f).setDuration(200).start()
        content.animate().translationX(shift).setDuration(200).start()
    }

    private fun refresh() {
        val newItems = repo.sfx.map { it.name }
        val newMetas = repo.sfx.map { formatSize(it.file.length()) }
        val changed = newItems != adapter.items ||
            newMetas != adapter.metas ||
            repo.selectedIndex != adapter.currentIndex
        adapter.items = newItems
        adapter.metas = newMetas
        adapter.currentIndex = repo.selectedIndex
        adapter.selectionMode = selectionMode
        adapter.checked = checked
        if (changed) adapter.notifyDataSetChanged()
        updateSelectionBar()

        val hasAudio = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasOverlay = Settings.canDrawOverlays(this)

        tvStatus.text = buildString {
            append("录音权限：").append(if (hasAudio) "已授予" else "未授予（必须）")
            append("\n悬浮窗权限：").append(if (hasOverlay) "已授予" else "未授予（必须）")
            if (repo.sfx.isEmpty()) {
                append("\n\n还没有音效，先导入一个（建议 1.2–5 秒）")
            }
        }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1048576f)
        bytes >= 1024 -> String.format("%.1f KB", bytes / 1024f)
        else -> "$bytes B"
    }
}
