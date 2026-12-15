# 大肥鱼语音包管理

**一个能用微信语音消息发送语音包的 App。**

打开 App 选好音效 → 打开悬浮窗 → 微信按住说话时，它会先把这段音效放出来，
录进你发出去的那条语音里。对方收到的就是带音效的语音消息。

不用 root、不用 Shizuku、不用无障碍服务。

## 下载

- **[⬇️ 下载最新版 APK（v1.0.0）](https://github.com/lwuhua/dfy-wechat-sfx/releases/download/v1.0.0/dfysfx-v1.0.0.apk)**
- 其他版本：[Releases](https://github.com/lwuhua/dfy-wechat-sfx/releases)

> **English**: WeChat SFX (dfy-wechat-sfx) — an Android app that plays a preset sound effect when you hold to talk in WeChat, so the sound is recorded into your voice message. Import your own sounds, floating overlay window, quick SFX picker, no root required.

## 关键词 / Keywords

**中文**：微信发送语音包、微信语音包、微信预设语音、微信按住说话播放音效、微信语音条音效、微信发送预设文件、微信自定义语音、微信恶搞语音、不用 root、无需 root、不需要 Shizuku、不需要无障碍、免 Shizuku、免 root、悬浮窗音效、快捷音效、音效导入、安卓音效播放器、大肥鱼语音包

**English**: WeChat SFX, send preset sound effects on WeChat voice, WeChat voice pack, hold-to-talk sound effect, WeChat soundboard, no root, no Shizuku, no accessibility service, Android floating window audio, custom voice pack, mp3 sfx, Kotlin Android app

## 谁需要它 / Who is this for

- 想在微信语音里放**预设音效**、语音包的人
- 想要一个**不用 root、也不用 Shizuku / 无障碍**的方案的人
- 想自己**导入音效**、自由换音效的人（不依赖现成语音包）

## 功能

- **音效列表**：导入本地音频（mp3 / wav 等），点一下设为当前音效
- **多选删除**：点「多选」勾选，批量删除；长按列表项也可删除
- **悬浮窗**：可拖动并记住位置，支持小 / 中 / 大三档大小
- **预备 / 终止**：点悬浮窗切换；长按悬浮窗弹出快捷音效面板
- **快捷音效**：在设置里挑选哪些音效出现在悬浮窗快捷面板中
- **设置**：不透明度、显示音效名、悬浮窗大小、悬浮窗个性化
- **超长音效名**自动横向滚动显示

## 安装

- 下载 `app-debug.apk` 传到手机安装（需要允许「未知来源安装」）
- 支持 Android 8 及以上

## 使用步骤

1. 打开 App，授予**录音权限**和**悬浮窗权限**
2. 点「导入音效」，选一个本地音频（建议 1.2–5 秒，开头不要留静音）
3. 在列表里点选它
4. 点「开启悬浮窗」，再点「我已启动」切到后台
5. 打开微信聊天，点一下悬浮窗让它显示「预备」
6. 按住微信的「按住说话」，悬浮窗检测到麦克风打开后会立刻外放音效
7. 松手发出语音条

退出：在 App 里点「关闭悬浮窗」，或从通知栏关闭。

## 注意事项

- 检测用的是系统录音回调，**任何 App 开麦都会触发**（微信通话、录像、录音机等），所以只在「预备」状态下才监听
- 请用**外放**，蓝牙 / 有线耳机下音效会走耳机，微信麦克风收不到
- 媒体音量建议 ≥ 50%
- 某些机型在微信通话时可能压低媒体音量，属系统行为

## 权限

| 权限 | 用途 |
|---|---|
| 录音权限 | 注册录音状态回调（不录音、不占麦克风） |
| 悬浮窗权限 | 显示悬浮窗 |
| 前台服务 | 保持监听 |
| 通知权限（Android 13+） | 前台服务通知 |
