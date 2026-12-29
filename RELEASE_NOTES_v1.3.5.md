# 音理视频 NeriVideo v1.3.5

一款主打「高规格影音 + 原生 DSP 音效」的 Android 本地视频播放器：Media3/ExoPlayer + NextLib 硬解/FFmpeg 软解自动切换，完整移植 NeriPlayer 原生 C++ DSP 音效与倍速/变调引擎，支持 HDR/Dolby Vision、外挂特效字幕（含 300MB 级 PGS/Sup）、手势与性能功耗平衡。

## 核心功能

- **本地视频播放**：SAF 授权目录或单文件打开，支持 MKV / MP4 / MOV / TS / AVI / WMV / RMVB 等；硬解优先，兼容性不足自动回退 FFmpeg 软解；支持 FIT / FILL / ZOOM / 16:9 / 4:3 画面比例。
- **HDR 与画质校准**：硬件色调映射优先、OpenGL 色调映射兜底，HDR 播放保持 SDR 输出不激发全局高亮；亮度/对比度/饱和度/色温/锐化实时可调，内置 4 套预设；SDR 片源走零 GL 直通省电。
- **原生 DSP 音效**：NeriPlayer 同款 104 参数 C++ 引擎，30 个预设、10 段图形 EQ、参数 EQ / AutoEq 导入、低音/清晰度/人声/空间/混响/压缩/限幅/扬声器优化；5.1/7.1 多声道自动下混 2.0 后进 DSP。
- **倍速与音画同步**：0.25x–3.0x 倍速、−12～+12 半音变调、音调跟随倍速、自定义音频延迟。
- **字幕**：内嵌/外挂 SRT / ASS / SSA / SUB / VTT / TTML / XML 与 Blu-ray PGS / Sup 特效字幕；ASS 走 libass 原生渲染；PGS 原生流式索引 + 懒解码，支持 300MB 级大文件与等比画布绘制；字幕/外挂字幕自动记忆。
- **播放体验**：双击播放/暂停、横滑进度、左右上下滑调亮度/音量、锁定；播放历史续播；外挂字幕记忆；多音轨/字幕轨切换。
- **视频信息**：紧凑悬浮卡片展示轨道参数、解码器、HDR 类型、封装/文件信息与实时解码/输入码率折线；缺省的帧率与音频码率通过 MediaExtractor 样本探测与送显帧 PTS 动态估算补齐。
- **性能与功耗**：按设备内存/核心数分档缓冲、可开关实时功耗监测（默认关闭，退后台自动停采）、高帧率才做刷新率匹配、SDR 直通零 GL、后台停止解码。
- **界面**：Jetpack Compose + Material 3 深色主题中文界面，首页统一设置入口，播放中调音效不暂停视频。

## 本版本更新（v1.3.5）

- **修复视频信息「帧率」「音频码率」显示 `—`**：MKV（Dolby Vision HEVC + E-AC3）轨道 Format 缺失 frameRate/bitrate 时自动回退探测。
  - 新增 `MediaInfoProbe`：后台线程用系统 MediaExtractor 读取帧率；音频码率缺失时读取开头 2–3 秒压缩样本按真实字节数/时长计算平均码率。
  - 帧率兜底链：选中视频轨道 → 其它视频轨道 → MediaExtractor 容器帧率 → 实际送显帧 PTS 动态估算（48 帧环形缓冲，跳转自动重置）→ 解码器输入格式。
  - 音频码率计入输入码率/解码码率与图例，不再漏算音轨。
- **视频信息浮层改为左上角紧凑悬浮卡片**（参考正常播放器样式）：不再整屏黑底遮挡，左列紧凑信息可滚动，右侧码率图固定 340×150dp 小窗。
- **修复外挂 PGS/Sup 字幕后纵向放大、比例失调、掉入黑边**：字幕层改为在实测 Surface 内按真实视频宽高比计算画面矩形；新增 `PgsSubtitleCanvas` 把 PGS 画布等比缩放居中绘制。
- **扩展 PGS 支持**：外挂字幕上限由 8MB 提升至 300MB，原生解析 PGS 段结构/ODS 分片/裁剪/调色板/epoch 重置并按时间懒解码。
- **实时功耗监测**：可开关（默认关闭），以 BatteryManager 电流 × 电压计算实时功耗，支持电流/电压/温度/电量显示。
- **码率检测修复**：改用解码器真实样本字节统计解码码率与内容实时码率。

## 安装包信息

- 文件：`NeriVideo-v1.3.5.apk`
- 版本：versionCode 20 / versionName 1.3.5
- 大小：约 62 MB
- 架构：`arm64-v8a` + `armeabi-v7a`
- 最低系统：Android 9（API 28），targetSdk 36
- 签名：APK Signature Scheme v3
- SHA-256：`c0e3036b5c10a24a76e7b69170a2b019110e827ee286dfca6386465ca8f09b5c`

## 开源协议

GPL-3.0。音效 DSP 原样复用自 [cwuom/NeriPlayer](https://github.com/cwuom/NeriPlayer)（GPL-3.0），解码能力依赖 [anilbeesetti/nextplayer](https://github.com/anilbeesetti/nextplayer) 的 NextLib（GPL-3.0）与 AndroidX Media3（Apache-2.0）。详见仓库 `LICENSE` 与 `NOTICE.md`。
