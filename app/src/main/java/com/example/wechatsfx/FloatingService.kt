package com.example.wechatsfx

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import com.example.wechatsfx.detector.AudioCallbackDetector
import com.example.wechatsfx.detector.RecordingDetector

/**
 * 前台服务 + 悬浮窗。
 *
 * 状态机：
 *   IDLE --点「预备」--> ARMED --检测到开麦--> PLAYING --播完--> ARMED
 *   ARMED / PLAYING --点「终止」--> IDLE
 */
class FloatingService : Service() {

    private enum class State { IDLE, ARMED, PLAYING }

    private lateinit var windowManager: WindowManager
    private var rootView: View? = null
    private var tvState: TextView? = null
    private var tvSfx: TextView? = null

    private lateinit var repo: SfxRepository
    private var player: Player? = null
    private var detector: RecordingDetector? = null

    private var state = State.IDLE
    private var lastPlayAt = 0L

    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            "show_sfx_name" -> applyShowName()
            "overlay_alpha" -> {
                rootView?.alpha = getSharedPreferences("settings", MODE_PRIVATE)
                    .getInt("overlay_alpha", 40) / 100f
            }
        }
    }

    private fun applyShowName() {
        tvSfx?.visibility =
            if (getSharedPreferences("settings", MODE_PRIVATE).getBoolean("show_sfx_name", true)) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }

    override fun onCreate() {
        super.onCreate()
        getSharedPreferences("settings", MODE_PRIVATE)
            .edit().putBoolean("overlay_running", true).apply()
        getSharedPreferences("settings", MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefsListener)
        repo = SfxRepository(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        showOverlay()
        render()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_ARM -> if (state == State.IDLE) arm()
            ACTION_DISARM -> if (state != State.IDLE) disarm()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        getSharedPreferences("settings", MODE_PRIVATE)
            .edit().putBoolean("overlay_running", false).apply()
        getSharedPreferences("settings", MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefsListener)
        detector?.stop()
        player?.release()
        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootView = null
        super.onDestroy()
    }

    private fun showOverlay() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            y = prefs.getInt("overlay_y", 240)
        }
        val density = resources.displayMetrics.density
        when (prefs.getInt("overlay_size", 1)) {
            0 -> {
                lp.width = (76 * density).toInt()
                lp.height = (46 * density).toInt()
            }
            2 -> {
                lp.width = (140 * density).toInt()
                lp.height = (86 * density).toInt()
            }
            else -> {
                lp.width = (108 * density).toInt()
                lp.height = (64 * density).toInt()
            }
        }
        // 右边缘对齐：小/中/大的右边缘都在同一条线上
        val rightMargin = prefs.getInt("overlay_right_margin", (16 * density).toInt())
        lp.x = resources.displayMetrics.widthPixels - rightMargin - lp.width

        val view = LayoutInflater.from(this).inflate(R.layout.floating_window, null)
        tvState = view.findViewById(R.id.tvFloatState)
        tvSfx = view.findViewById(R.id.tvFloatSfx)
        val targetAlpha = prefs.getInt("overlay_alpha", 40) / 100f
        view.alpha = 0f
        view.animate().alpha(targetAlpha).setDuration(200).start()
        when (prefs.getInt("overlay_size", 1)) {
            0 -> {
                view.setPadding(8, 3, 8, 3)
                tvState?.textSize = 9f
                tvSfx?.textSize = 7f
            }
            2 -> {
                view.setPadding(16, 14, 16, 14)
                tvState?.textSize = 18f
                tvSfx?.textSize = 13f
            }
            else -> {
                view.setPadding(12, 8, 12, 8)
                tvState?.textSize = 13f
                tvSfx?.textSize = 10f
            }
        }
        tvSfx?.visibility =
            if (prefs.getBoolean("show_sfx_name", true)) View.VISIBLE else View.GONE

        // 拖到哪就固定在哪；没拖动就是点击
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longPressed = false
        val longPress = Runnable {
            longPressed = true
            showPanel()
        }
        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    longPressed = false
                    handler.postDelayed(longPress, 450)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (!moved && (kotlin.math.abs(dx) > 12 || kotlin.math.abs(dy) > 12)) moved = true
                    if (moved) {
                        handler.removeCallbacks(longPress)
                        lp.x = startX + dx
                        lp.y = startY + dy
                        runCatching { windowManager.updateViewLayout(v, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPress)
                    if (moved) {
                        val screenW = resources.displayMetrics.widthPixels
                        prefs.edit()
                            .putInt("overlay_right_margin", screenW - lp.x - lp.width)
                            .putInt("overlay_y", lp.y)
                            .apply()
                    } else if (!longPressed) {
                        toggle()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    true
                }
                else -> false
            }
        }

        rootView = view
        runCatching { windowManager.addView(view, lp) }
    }

    private fun showPanel() {
        if (!getSharedPreferences("settings", MODE_PRIVATE).getBoolean("quick_enabled", true)) {
            Toast.makeText(this, "快捷音效已关闭（设置里打开）", Toast.LENGTH_SHORT).show()
            return
        }
        repo = SfxRepository(this)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val orderRaw = prefs.getString("quick_order", null)
        val quickItems = if (orderRaw != null) {
            orderRaw.split("\n").filter { it.isNotBlank() }.mapNotNull { path ->
                repo.sfx.firstOrNull { it.file.absolutePath == path }
            }
        } else {
            val quick = prefs.getStringSet("quick_paths", emptySet()) ?: emptySet()
            repo.sfx.filter { it.file.absolutePath in quick }
        }
        if (quickItems.isEmpty()) {
            Toast.makeText(
                this,
                "快捷音效为空（设置里添加快捷音效）",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val content = LayoutInflater.from(this).inflate(R.layout.panel_picker, null)
        val list = content.findViewById<ListView>(R.id.panelList)
        val currentPath = repo.current()?.file?.absolutePath
        val names = quickItems.map { it.name }
        val adapter = QuickAdapter(this, names, quickItems.indexOfFirst { it.file.absolutePath == currentPath })
        list.adapter = adapter

        val width = (resources.displayMetrics.widthPixels * 0.8).toInt()
        val popup = PopupWindow(content, width, WindowManager.LayoutParams.WRAP_CONTENT, true)
        popup.isOutsideTouchable = true
        popup.setBackgroundDrawable(ColorDrawable(Color.WHITE))

        list.setOnItemClickListener { _, _, position, _ ->
            val target = quickItems[position]
            val index = repo.sfx.indexOfFirst { it.file.absolutePath == target.file.absolutePath }
            if (index >= 0) repo.select(index)
            render()
            Toast.makeText(this, "已切换：${target.name}", Toast.LENGTH_SHORT).show()
            popup.dismiss()
        }

        content.findViewById<TextView>(R.id.panelArm).setOnClickListener {
            arm()
            popup.dismiss()
        }
        content.findViewById<TextView>(R.id.panelDisarm).setOnClickListener {
            disarm()
            popup.dismiss()
        }

        rootView?.let { popup.showAsDropDown(it, 0, 0) }
    }

    private fun toggle() {
        when (state) {
            State.IDLE -> arm()
            State.ARMED, State.PLAYING -> disarm()
        }
    }

    private fun arm() {
        // 每次预备都重读一遍，保证用的是 MainActivity 里最新选中的音效
        repo = SfxRepository(this)
        val item = repo.current() ?: return

        player?.release()
        player = Player(this).also {
            it.onCompleted = { onPlayFinished() }
            it.prepare(item.file)
        }

        detector?.stop()
        detector = AudioCallbackDetector(this).also { d ->
            d.onMicOpened = { onMicOpened() }
            d.onMicClosed = { onMicClosed() }
        }
        detector?.start()

        state = State.ARMED
        render()
    }

    private fun disarm() {
        detector?.stop()
        player?.stop()
        state = State.IDLE
        render()
    }

    private fun onMicOpened() {
        if (state != State.ARMED) return
        // 去抖：一次按住可能产生多条配置回调
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayAt < 800) return
        lastPlayAt = now

        state = State.PLAYING
        render()
        player?.play()
    }

    private fun onPlayFinished() {
        if (state == State.PLAYING) {
            state = State.ARMED
            render()
        }
    }

    /** 松手/停止录音：音效立刻停，不等播完 */
    private fun onMicClosed() {
        if (state == State.PLAYING) {
            player?.stop()
            state = State.ARMED
            render()
        }
    }

    private fun render() {
        when (state) {
            State.IDLE -> {
                tvState?.text = "预备"
                tvSfx?.text = "未预备"
            }
            State.ARMED -> {
                tvState?.text = "终止"
                tvSfx?.text = repo.current()?.name ?: "等麦克风…"
            }
            State.PLAYING -> {
                tvState?.text = "终止"
                tvSfx?.text = "播放中"
            }
        }
        updateNotification()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "预备包", NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val armAction = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingService::class.java).setAction(ACTION_ARM),
            PendingIntent.FLAG_IMMUTABLE
        )
        val disarmAction = PendingIntent.getService(
            this, 3,
            Intent(this, FloatingService::class.java).setAction(ACTION_DISARM),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("微信语音预备包")
            .setContentText("悬浮窗运行中")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_play, "预备", armAction)
            .addAction(android.R.drawable.ic_media_pause, "终止", disarmAction)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "退出", stop)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "floating"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.wechatsfx.STOP"
        const val ACTION_ARM = "com.example.wechatsfx.ARM"
        const val ACTION_DISARM = "com.example.wechatsfx.DISARM"
    }
}
