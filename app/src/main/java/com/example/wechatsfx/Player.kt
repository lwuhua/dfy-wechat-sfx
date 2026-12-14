package com.example.wechatsfx

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * 音效播放器。SoundPool 预加载，首次出声延迟低。
 * 播放时长用于兜底停止（SoundPool 没有播放完成回调）。
 */
class Player(context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .build()

    private val handler = Handler(Looper.getMainLooper())

    private var soundId = 0
    private var streamId = 0
    private var currentFile: File? = null
    private var durationMs = 3000L

    var onCompleted: (() -> Unit)? = null

    /** 预加载音频。重复传入同一个文件不会重复加载。 */
    fun prepare(file: File) {
        if (currentFile == file && soundId != 0) return
        stop()
        currentFile = file
        durationMs = estimateDuration(file)
        soundId = soundPool.load(file.absolutePath, 1)
    }

    fun play() {
        if (soundId == 0) return
        streamId = soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
        handler.removeCallbacks(finishRunnable)
        // 兜底：时长 + 500ms 后一定结束，避免漏事件导致一直「播放中」
        handler.postDelayed(finishRunnable, durationMs + 500)
    }

    fun stop() {
        if (streamId != 0) {
            soundPool.stop(streamId)
            streamId = 0
        }
        handler.removeCallbacks(finishRunnable)
    }

    fun release() {
        stop()
        soundPool.release()
    }

    private val finishRunnable = Runnable {
        streamId = 0
        onCompleted?.invoke()
    }

    private fun estimateDuration(file: File): Long {
        return try {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(file.absolutePath)
            val d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 3000L
            mmr.release()
            d.coerceIn(200L, 30_000L)
        } catch (e: Exception) {
            3000L
        }
    }
}
