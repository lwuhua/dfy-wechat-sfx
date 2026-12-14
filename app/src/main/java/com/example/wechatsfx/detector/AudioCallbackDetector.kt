package com.example.wechatsfx.detector

import android.content.Context
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * 基于 [AudioManager.registerAudioRecordingCallback] 的麦克风检测。
 *
 * Android 10+ 对非特权应用返回的是匿名化配置：uid 被抹掉、包名为空，
 * 但 clientAudioSessionId / clientAudioSource / clientFormat 保留，
 * 所以能判断「有没有开始一次新的录音」，无法判断「是哪个 App」。
 *
 * 需要 RECORD_AUDIO 运行时权限。注意：这里只是订阅状态，不创建 AudioRecord，
 * 不占用麦克风，系统隐私指示器不会因此亮。
 */
class AudioCallbackDetector(context: Context) : RecordingDetector {

    private val audioManager: AudioManager =
        context.applicationContext.getSystemService(AudioManager::class.java)

    private val handler = Handler(Looper.getMainLooper())

    /** 已见过的录音 session，用来区分「新开一次」与「已有录音持续」。 */
    private val known = mutableSetOf<Int>()

    override var onMicOpened: (() -> Unit)? = null
    override var onMicClosed: (() -> Unit)? = null

    private val callback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
            val before = known.toSet()
            val current = configs.map { it.clientAudioSessionId }.toSet()
            val opened = current.any { it !in before }
            known.clear()
            known.addAll(current)

            if (opened && current.isNotEmpty()) {
                Log.i(TAG, "mic opened, sessions=$current")
                onMicOpened?.invoke()
            } else if (current.isEmpty() && before.isNotEmpty()) {
                Log.i(TAG, "mic closed")
                onMicClosed?.invoke()
            }
        }
    }

    override fun start() {
        try {
            // 先记下当前已经在录的 session，避免「预备」那一刻把微信已有的录音误判成新开
            known.clear()
            audioManager.activeRecordingConfigurations.forEach { known.add(it.clientAudioSessionId) }
            audioManager.registerAudioRecordingCallback(callback, handler)
            Log.i(TAG, "started, existing=$known")
        } catch (e: Exception) {
            Log.e(TAG, "start failed", e)
        }
    }

    override fun stop() {
        try {
            audioManager.unregisterAudioRecordingCallback(callback)
        } catch (e: Exception) {
            Log.e(TAG, "stop failed", e)
        }
        known.clear()
    }

    private companion object {
        const val TAG = "AudioCallbackDetector"
    }
}
