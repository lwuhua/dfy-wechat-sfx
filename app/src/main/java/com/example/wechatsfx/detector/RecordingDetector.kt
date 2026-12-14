package com.example.wechatsfx.detector

/**
 * 麦克风检测器的抽象。
 * 主实现是 [AudioCallbackDetector]（RECORD_AUDIO + 录音状态回调）。
 * 抽成接口是为了将来换实现（比如输入法方案）时只动一个类。
 */
interface RecordingDetector {

    /** 开始监听。重复调用应安全。 */
    fun start()

    /** 停止监听。 */
    fun stop()

    /** 检测到「麦克风被打开」时回调。 */
    var onMicOpened: (() -> Unit)?

    /** 检测到「麦克风被关闭」（松手/停止录音）时回调。 */
    var onMicClosed: (() -> Unit)?
}
