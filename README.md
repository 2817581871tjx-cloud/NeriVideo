# 音理视频（NeriVideo）

> ## 📌 开源来源明确标注
>
> **本项目的音效与倍速核心直接基于开源项目 [NeriPlayer（音理音理！）](https://github.com/cwuom/NeriPlayer) 构建，特此明确标注并致谢。**
>
> | 项目 | 说明 |
> | --- | --- |
> | 来源项目 | **NeriPlayer（音理音理！）** |
> | 原作者 / 仓库 | **cwuom** · https://github.com/cwuom/NeriPlayer |
> | 许可证 | **GPL-3.0** |
> | 本项目复用内容 | NeriPlayer 原生 104 参数 C++ DSP 音效引擎（`lib_neri.so`）、音效参数模型与 30 个预设、JNI 桥、`AudioEffectsAudioSink` 音频 Sink、倍速/变调逻辑、EQ 曲线交互与部分 Compose 视觉风格 |
> | 对应源码位置 | `app/src/main/cpp/dsp/`、`app/src/main/java/moe/ouom/neriplayer/` 及 `moe/ouom/nerivideo/effects/` 下的 NeriPlayer 派生代码 |
> | 本项目改动 | 将 NeriPlayer 的 DSP 音效/倍速管线接入 AndroidX Media3 视频播放器，并新增多声道下混、HDR 校准、PGS/Sup 字幕、视频信息浮层等视频播放能力；修改后的衍生代码同样按 **GPL-3.0** 分发 |
> | 完整声明 | 见 [NOTICE.md](NOTICE.md) 与 [LICENSE](LICENSE) |
>
> 本项目为独立第三方项目，与 NeriPlayer 原作者无隶属关系；再次分发或修改发布时请保留上述标注、NOTICE 与 GPL-3.0 许可证。

一款面向本地高规格影音播放的 Android 视频播放器：音效系统完整移植自 **NeriPlayer**（原生 C++ DSP 音效与倍速/变调引擎），视频播放基于 **AndroidX Media3 (ExoPlayer) + NextLib**（硬件解码 / FFmpeg 软解自动切换），支持 HDR/Dolby Vision 处理、外挂特效字幕（含 300MB 级 PGS/Sup）、手势与性能功耗平衡。

- **包名**：`moe.ouom.nerivideo`（与 NeriPlayer 的 `moe.ouom.neriplayer` 不同，可同机共存）
- **应用名**：音理视频 / NeriVideo
- **当前版本**：1.3.13（versionCode 28）
- **系统要求**：Android 9+（minSdk 28），ABI：`arm64-v8a` + `armeabi-v7a`
- **最新安装包**：[GitHub Releases](https://github.com/2817581871tjx-cloud/NeriVideo/releases/latest)
- **开源协议**：[GPL-3.0](LICENSE)

## 软件功能描述

### 1. 本地视频播放与解码

- 通过系统文件选择器（SAF）授权视频目录或直接「打开文件」播放本地视频，支持 MKV / MP4 / MOV / TS / AVI / WMV / RMVB 等常见封装。
- 基于 Media3 + NextLib 的硬解 / FFmpeg 软解自动切换，4K HDR / Dolby Vision / HEVC 10bit 片源优先硬件解码，兼容性不足时自动回退软解；播放页可在「更多设置」中手动切换解码模式。
- 画面缩放支持 适应屏幕（FIT）/ 拉伸铺满（FILL）/ 裁剪铺满（ZOOM）/ 16:9 / 4:3；字幕后处理层严格对齐真实视频画面矩形，宽银幕片源的字幕不会落入黑边或被整屏拉伸。

### 2. HDR 色调映射与画质校准

- 双通道 HDR→SDR：Android 12+ 优先让 MediaCodec 硬件色调映射直出 SDR；不支持的场景走 Media3 OpenGL 色调映射兜底，HDR 播放保持 SDR 输出、不触发系统全局高亮。
- 播放中实时可调：亮度、对比度、饱和度、色温，内置标准 / 影院 / 明亮 / 鲜艳预设，另有锐化强度调节；SDR 片源且校准中性时走零 GL 直通路径省电。
- 支持 SDR 窗口锁定、HDR 元数据探测与色调映射开关。

### 3. NeriPlayer 同款原生 DSP 音效

- 原样复用 NeriPlayer 的 104 参数 C++ DSP 引擎（`lib_neri.so`）：30 个内置音效预设（风格 / 音色 / 场景 / 设备）、我的自定义预设、10 段图形均衡器、10 段参数均衡器（AutoEq / Equalizer APO 导入）、低音/高音/虚拟低音、温暖度/清晰度/人声增强/人声消除、立体声宽度/环绕/交叉馈给/混响、压缩器/限幅器/输出增益、扬声器外放优化（手机/平板/大音箱）。
- 输入路由自动识别（扬声器 / 有线耳机 / 蓝牙 / USB / HDMI），支持按设备保存与自动旁路。
- 5.1 / 7.1 多声道片源自动下混为 2.0 立体声后再进 DSP，解决主流电影音轨音效与倍速失效问题。
- 倍速 0.25x–3.0x、音调 −12～+12 半音、音调跟随倍速、自定义音频延迟（音画同步），全部由同一套音频 Sink 管线承载。

### 4. 字幕体验

- 支持内嵌与挂载外挂字幕：SRT / ASS / SSA / SUB / VTT / TTML / XML，以及 Blu-ray **PGS / Sup 特效字幕**。
- ASS/SSA 走 NextLib libass 原生渲染，保留特效样式；SRT/VTT 等可自定义字号、颜色、描边/阴影、背景与底部边距。
- 外挂 PGS/Sup 原生解析：流式索引不整包读入内存，支持分片 ODS、裁剪、调色板更新、epoch 重置与按时间懒解码；字幕画布按 **等比缩放 + 居中适配** 绘制到真实画面矩形，支持 300MB 级大文件。
- 外挂字幕与 PGS 选择会自动记忆，同一视频再次打开自动恢复；播放历史支持续播。

### 5. 播放交互

- 手势：双击播放/暂停、水平滑动进度、左侧上下滑调亮度、右侧上下滑调音量、单击显示/隐藏控制栏、播放中长按画面临时 2.0x 倍速（松手恢复原倍速，不写入持久化设置）。
- 手势进度实时预览（v1.3.13）：左右滑动调节进度时，拖动期间暂停播放并以约 80ms 节流持续 seek 到目标位置，视频画面与底部时间/进度随手指同步变化；松手定位并恢复原播放状态，手势取消则回到拖动前位置。
- 屏幕锁定：左右边缘同一个按钮点按切换锁定/解锁（锁定后 3 秒自动隐藏，点击画面重新呼出，图标为开锁/闭锁状态），取消旧的顶部锁图标与中央「点击解锁」提示。
- 控制栏：播放/暂停、进度拖动、时间显示、画面比例、音效/倍速快捷面板、字幕轨/音轨切换、视频信息、更多设置。
- 视频信息面板：左上角紧凑悬浮卡片，展示视频/音频/文本轨参数（编码、语言、分辨率、帧率、码率、色彩、解码器、声道、采样率、封装、文件大小、时长、累计丢帧、色彩管线），并附带实时解码/输入码率折线图；帧率与音频码率在容器缺省时通过 MediaExtractor 样本探测与送显帧 PTS 动态估算补齐。
- 可选「实时功耗监测」（默认关闭）：开启后 1Hz 读取电池电流/电压/温度显示实时功耗，退后台自动停止，关闭不产生采样开销。

### 6. 性能与功耗平衡

- 按设备内存/核心数自适应缓冲档位，可开启低功耗缓冲配置；不再采用零 GPU 激进策略，而是按片源与设备能力在「硬解直通 / GL 色调映射 / 锐化」之间动态选择。
- 帧率匹配仅对 ≥48fps 内容提示 Surface 刷新率，避免低帧率 OLED 屏低频闪烁与额外功耗。
- 硬件色调映射优先、SDR 直通零 GL、解码器真实样本码率计量、后台停止解码等共同降低播放功耗，同时保留 4K HDR 所需性能。

### 7. 界面

- Jetpack Compose + Material 3 深色主题（深色中性底 + 淡紫主色，延续 NeriPlayer 视觉风格），中文界面。
- 首页：按文件夹展示本地视频（MediaStore bucket，文件夹名 + 视频数量），点击文件夹后再展示其中视频；支持搜索文件夹/视频、列表/网格视图切换、文件夹内搜索、右下角播放按钮直接打开文件、目录授权、统一「设置」入口（音效与倍速、播放字幕与性能、诊断日志、其他）。
- 诊断日志（v1.3.7）：设置中手动开关，默认关闭；开启后记录播放状态、解码器、轨道、打开参数、错误堆栈与每 10 秒播放心跳，可一键分享文本日志；播放错误页在开启日志时也提供「分享日志」按钮。
- 续播与 HDR 自动恢复（v1.3.8）：MKV/Dolby Vision 续播定位报 `No valid varint length mask found` 时自动回退 10 秒重试，仍失败则清空失效续播进度并改用系统解封装从头播放；HDR/Dolby Vision 片源自动跳过 NextLib 不支持的 FFmpeg 解封装，改走系统解封装 + FFmpeg 软解兜底，避免自动降级链反复撞同一错误。
- 播放页音效浮层（v1.3.9）：点击「音效」直接在视频画面内打开半透明内嵌调节面板，不再跳转二级设置页；横屏平板面板贴右侧（左侧保留画面），手机竖屏铺满宽度；预设/均衡器/音色/空间/动态/扬声器/倍速/高级 8 个分区全部实时调节，均衡器提供竖排滑杆与完整参数。
- 播放页与设置页：播放中进入设置不暂停视频，可边听边调 EQ 与音效。

## 项目背景与实现说明

把「音理音理！」（[NeriPlayer](https://github.com/cwuom/NeriPlayer)）整套**原生 DSP 音效 + 倍速/变调**搬到安卓视频播放器里：
音效模型、104 参数 C++ DSP 引擎、JNI 桥、音频 Sink 全部**原样复用 NeriPlayer 源码**；视频解码与渲染参考
[anilbeesetti/nextplayer](https://github.com/anilbeesetti/nextplayer)（Nextlib + Media3，硬解 / FFmpeg 软解自动切换），界面按 NeriPlayer 的 Compose 风格重写。

---

## 一、实现了什么

### 1. 音效（NeriPlayer 同款原生 DSP，逐参数一致）

| 分区 | 能力 |
| --- | --- |
| 音效（预设） | 30 个内置预设分 4 类（风格 / 音色 / 场景 / 设备），「我的」自定义预设保存、删除、复制分享码、粘贴导入 |
| 均衡器 | 10 段图形 EQ（31Hz–16kHz，±12 dB）可拖动曲线、双击归零、选中频段 ±0.5 dB 微调、前级增益、自动余量；耳机校正（参数 EQ 最多 10 段：PEAK / 低架 / 高架 / 低通 / 高通 / 陷波 / 带通），支持导入 AutoEq / Equalizer APO 的 ParametricEQ.txt 与 GraphicEQ |
| 音色 | 低音/高音增益与分频点、虚拟低音（量 + 频率）、温暖度、清晰度（含频率）、人声增强、人声消除 |
| 空间 | 立体声宽度（0–200%）、环绕、交叉馈给、混响（量/房间/亮度/预延迟）、低音单声道化分频点、单声道、左右声道互换 |
| 动态 | 压缩器（「压缩力度」一键映射 + 阈值/比率/启动/释放/拐点/补偿专业参数）、输出增益、限幅器（天花板/释放） |
| 扬声器 | 外放优化：手机 / 平板 / 大音箱三档、低音谐波、响度、清晰度、声场扩展、低频保护分频点 |
| 倍速 | 0.25x–3.0x 滑块（步进 0.05）、0.5/0.75/0.85/0.95/1.0/1.05/1.1/1.25/1.5/2.0x 快捷档；音调 −12～+12 半音（步进 0.5），−3/−1/0/+1/+3 快捷档；「音调跟随倍速」联动开关 |
| 高级 | 功耗/处理模式（省电 / 平衡 / 高质量）、按输出设备分别保存、重置当前音效 |

- 输入路由自动识别（扬声器 / 有线耳机 / 蓝牙 / USB / HDMI），按 NeriPlayer 的 `resolveDsp` 规则决定启用/旁路，并实时显示状态、CPU 占用、限幅压缩量。
- 音效设置保存在 `SharedPreferences("neri_video_effects") / audio_effects_settings_v2`，JSON 结构与 NeriPlayer `AudioEffectsSettingsCodec` 一致。
- 播放页点「音效」「倍速」弹出快捷底部面板；点「更多设置」进入完整 8 页签设置页（从播放页进入时设置页叠在播放器之上，**视频不暂停，边听边调**）。

### 1.5 电影多声道音轨：自动下混为立体声后再过 DSP（v1.0.1 新增）

- 问题根源：NeriPlayer 原生 DSP 引擎 `Engine::configure` 只接受 1–2 声道 PCM，`AudioEffectsAudioSink` 里 `PcmFormat.from(format, MAX_CHANNELS = 2)` 对 5.1 / 7.1 音轨直接判 `UNSUPPORTED_FORMAT` 整个旁路，所以主流电影（AAC 5.1、AC3/EAC3 解码后的 6 声道、DTS 软解等多声道片源）播放正常但音效、倍速都不生效。
- 解决：新增 `player/StereoDownmixAudioSink.kt`，套在 `AudioEffectsAudioSink` 外层（`NeriRenderersFactory.buildAudioSink` 返回 `StereoDownmixAudioSink(AudioEffectsAudioSink(DefaultAudioSink))`）：
  - `configure` 时若发现 raw PCM 声道数 3–8，就把下游格式改写成 2.0 立体声；
  - 每个 PCM 缓冲按 ITU-R BS.775 风格系数下混：左 = FL + 0.707·FC + 0.707·(BL/SL) + 0.5·LFE，右同理（BR/SR 进右，BC/FLC/FRC/顶置声道按 0.5–0.707 分配）；声道顺序按 `channelMask` 的位序取，`channelMask` 缺失时按 Media3 惯例推断标准布局（5.1=FL FR FC LFE BL BR、7.1=FL FR FC LFE BL BR SL SR 等）；
  - 保持原采样率与位深（16bit / float / 24bit / 32bit 均可），不做重采样；混叠超过 0.8 时用软限幅（tanh）收尾，既保留对白响度又不硬削波；
  - 下混后 DSP 拿到的是普通双声道 PCM，均衡器、空间、动态、扬声器优化、AutoEq、倍速与变调全部恢复生效；原系统直出的多声道不再输出，统一按 2.0 播放（手机/耳机/蓝牙场景更稳，也避免多声道下 Media3 Sonic 变速兼容问题）。
- 界面提示：片源触发下混时，「音效与倍速」设置页顶部状态区会显示「检测到 5.1 多声道片源，已自动下混为立体声后处理」。
- 若想彻底跳过音效：把总开关关掉即可，此时仍会下混为立体声输出（不影响正常听感）。

### 1.6 v1.1.0 新增：HDR 校准 / SDR 输出、外挂字幕与自定义样式、性能功耗优化

**① HDR 色彩映射校准 + 播放 HDR 不激发全局高亮（保持 SDR 输出）**

双通道 HDR→SDR 色调映射，全程不会把 HDR 画面直接送到屏幕：

| 通道 | 做法 | 适用 |
| --- | --- | --- |
| 硬件色调映射（优先，零 GPU 开销） | Android 12+ 往解码器 `MediaFormat` 写入 `KEY_COLOR_TRANSFER_REQUEST = COLOR_TRANSFER_SDR_VIDEO`，让 MediaCodec（天玑 9300+ 的 MTK 硬解）直接吐出 SDR 帧；解码器拒绝时自动 `removeKey` 回退 | HDR10 / HLG / Dolby Vision（硬解） |
| OpenGL 色调映射（兜底） | Media3 `PlaybackVideoGraphWrapper`：`setRequestOpenGlToneMapping(true)`，输出强制 `SDR_BT709_LIMITED`；仅在 `media3-effect` 效果管线激活时创建 | 低版本系统、软解、解码器不支持硬件 tone mapping |

- 防全局高亮：播放时 `Window.setColorMode(COLOR_MODE_DEFAULT)` 锁定 SDR 色彩模式，Android 15+ 同时把 `Window` 与 `SurfaceView` 的 `desiredHdrHeadroom` 设为 0，避免系统拉高屏幕峰值亮度/触发全局 HDR 高亮。
- 色彩映射校准：`HdrCalibrationEffect : RgbMatrix`（单个 GLSL pass，CPU 预算列主序 4×4 矩阵）：亮度（±50%）、对比度（0.5×–1.5×）、饱和度（0–2×）、色温（偏冷↔偏暖），内置 4 个预设（标准 / 影院 / 明亮 / 鲜艳），播放中实时热更新不重启解码。矩阵按 Rec.709 luma 加权做饱和度、0.5 中灰为轴做对比度、红蓝增益做色温。
- SDR 片源零 GL 直通：起播前用 `MediaExtractor` 在 IO 线程探测色彩元数据（仅明确 SDR 才判定），SDR 片源且校准为中性时完全不调用 `setVideoEffects`，不创建 GL 管线，硬解直出 SurfaceView；关闭色调映射且校准回中性时会卸掉效果链重开回到直通。
- GL 管线异常自愈：若个别机型 OpenGL 色调映射初始化/处理失败，自动关闭 GL 管线并重开直通（只兜底一次）。

**② 外挂字幕（srt / ass / ssa / sub / vtt / ttml / xml）+ 自定义样式面板**

- 播放页「字幕」面板 → 「加载外挂字幕」用系统文件选择器选字幕文件；`SubtitleRepository` 读取后统一归一化：UTF-8 / UTF-8 BOM / UTF-16 / GBK 等编码自动探测转码；ASS/SSA 默认按 `text/x-ssa` 交给 nextlib libass 原生渲染（保留特效）；关闭「ASS 原生渲染」后自动把外挂 ASS/SSA 转成 SRT 文本套用自定义样式；`.sub` 支持 MicroDVD 文本格式（`{起始帧}{结束帧}` 按 25fps 换算，自动识别 `{1}{1}` 声明帧率），真正的 VobSub 二进制图形字幕会明确提示不支持；`.vtt`、`.ttml/.xml/.dfxp` 走对应解析器；未知扩展名按 SRT 处理并嗅探 `[Script Info]/[Events]` 识别伪装 ASS。
- 字幕选择：外挂字幕后自动选中，轨道列表里带「外挂 ·」标记，可与内嵌字幕自由切换；面板内可「移除外挂」。
- 自定义字幕样式（`PlaybackSettingsStore` 持久化 + 播放中实时预览）：字号 12–42sp、粗体、字体（默认无衬线 / 衬线 / 等宽）、7 种文字颜色、描边样式（无 / 阴影 / 描边）+ 4 种描边色、半透明底条开关与不透明度、底部留白 0–35%；用独立 `SubtitleOverlay`（Media3 `SubtitleView` + `CaptionStyleCompat`）绘制并隐藏 PlayerView 内置字幕视图；libass 渲染 ASS 时通过 `setSubtitleViewportSize` 同步视口尺寸。
- 全屏设置页「播放、字幕与性能」（首页右上角滑块图标 / 播放页底部「播放设置」均可进入）：HDR 校准 / 字幕样式 / 性能功耗 三个页签；播放页底部也提供「HDR/校准」快捷面板与「字幕样式」面板。

**③ 天玑 9300+ 性能与功耗优化**

- 硬件解码优先 + 渲染器修复：v1.0.1 的 RenderersFactory 未开启扩展渲染器模式导致 FFmpeg 渲染器实际未挂载，v1.1.0 显式开启 `EXTENSION_RENDERER_MODE_ON` 并把 `FfmpegVideoRenderer` 作为硬解失败/手选时的兜底；硬解路径（MediaCodec `c2.mtk.*`）优先，软解仅兜底。
- SDR 直通跳过 GL：默认开启，普通 SDR 视频不建 OpenGL 效果链、不占 GPU，SurfaceView 可进 HWC 硬件叠加层。
- 低功耗缓冲（`LoadControl` 可热切换）：本地播放默认 15s 最短 / 30s 最长缓冲、0.5s 起播、1s 重缓冲、关闭 back buffer（`setBackBuffer(0,false)`）+ 时间优先；内存占用和闪存回读更少，适合本地大文件顺序播放；共享 `DefaultAllocator` 避免重复分配。
- 帧率匹配：`VideoFrameMetadataListener` 取片源 `format.frameRate`，Android 11+ 调 `Surface.setFrameRate`，Android 12+ 带 `CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS` 仅在不闪屏时切刷新率（24fps 电影在 LTPO 屏可降到 24Hz 显示）；离开播放页 `clearFrameRate()` 恢复。
- 解码统计面板：「解码」面板实时显示视频/音频解码器名、片源色彩类型（SDR/PQ/HLG/HDR10+/DV/广色域）、当前色彩管线（SDR 直通 / 硬件色调映射直通 / OpenGL 色调映射）、累计丢帧数。
- 不启用隧道播放（会旁路 AudioSink PCM，导致 NeriPlayer 音效 DSP 失效）；GL 校准热更新不重启解码。

### 1.7 v1.1.1 新增：自定义音频延迟（音画同步）

- 新增 `AudioDelayAudioSink`（套在整条音频链路最外层：`AudioDelayAudioSink → StereoDownmixAudioSink → AudioEffectsAudioSink → DefaultAudioSink`），提供 **−3000 ms ~ +3000 ms** 的自定义音频延迟，步进 10 ms，可精确输入数值，附带 −200 / −100 / −50 / 0 / +50 / +100 / +200 ms 快捷档与一键归零。
  - **正值 = 声音比画面慢**（嘴巴先动、声音后到）：在接下来的 PCM 前插入同长度静音帧（按采样率/声道/位深换算，帧对齐），下游音频时钟先走完静音段，音频内容自然延后 N ms。
  - **负值 = 声音比画面快**（声音先到）：裁掉后续 N ms 的 PCM 样本，并把首个真正送出的缓冲时间戳锚定回裁剪前起点，音频内容提前 N ms。
  - 不重采样、不做时间伸缩、不改音调，多声道下混 / NeriPlayer 音效 DSP / 倍速变调全部照常生效。
- 实时无感：不再重启解码或重建播放器——AudioSink 每收到一段 PCM 就对比目标值，差值即时以「追加静音 / 追加裁剪」方式生效；新延迟与尚未播完的静音会互相抵消。`configure / flush / reset`（seek、换音轨、下一集）后自动沿用当前设置。
- 设置持久化：`PlaybackSettings.audioDelayMs`（SharedPreferences key `sync_audio_delay_ms`）。
- 入口：播放页底部「音画同步」快捷按钮（非零时显示当前偏移量并高亮）→ 弹出面板；「音轨」面板顶部也显示「音频延迟：±N ms」直达；全屏设置页新增「音画同步」页签；「解码」面板统计信息新增「音画同步」一行显示当前偏移。

### 2. 视频解码与播放（NextPlayer 路线）

- Media3 ExoPlayer 1.11.1 + `nextlib-media3ext 1.11.1-0.19.0`：`NextRenderersFactory` + `DecoderManager` 管理视频/音频的硬解（MediaCodec）与 FFmpeg 软解。
- 解封装：常见容器（mp4/mkv/webm/mov/ts/flv/mpg/3gp/ogg…）走 Media3 默认解封装；avi/wmv/rmvb/flv 等自动走 nextlib 的 `FfmpegMediaSourceFactory`；解码面板里也能手动在「系统解封装 / FFmpeg 解封装」间切换。
- 三级自动兜底：播放失败 → ① 切 FFmpeg 解封装重试 → ② 切 FFmpeg 软解（视频+音频）重试 → ③ 弹出错误页可手动重试。
- 字幕：nextlib 自带 libass，支持内嵌文本字幕轨切换（外挂字幕文件选择未做）。

### 3. 界面与交互

- **首页**：按文件夹展示本地视频（MediaStore `BUCKET_ID` / `BUCKET_DISPLAY_NAME` 聚合，文件夹名 + 视频数量，按名称排序），不直接铺视频列表；点击文件夹进入视频列表，支持文件夹/视频搜索、列表/网格视图切换、文件夹内搜索、返回文件夹；持久化「最近播放」记录；「打开文件」走系统文件选择器（SAF，也支持外部「用其他应用打开」的 `ACTION_VIEW`）；右下角播放 FAB 直接选择本地视频；统一设置齿轮入口（音效与倍速、播放字幕与性能、打开文件）；运行时申请 `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE`。
- **播放页**：全屏沉浸（自动隐藏系统栏）、自绘控制层（顶栏标题/旋转/锁屏、中央 −10s / 播放暂停 / +10s、进度条拖动、底部横向滚动功能条：上一集/下一集/倍速/音效/字幕/音轨/解码/画面比例/播放列表）。
- **手势**：单击显隐控制层、双击播放/暂停、左右滑动快进快退（带目标时间与偏移预览）。
- **画面比例**：适应屏幕 / 拉伸铺满 / 裁剪铺满 / 16:9 / 4:3。
- **锁屏**：锁定后屏蔽手势与按钮，切屏锁定方向，点屏显示「点击解锁」。
- **播放列表**：从首页列表点进的视频会把整个可见列表作为播放队列，播完自动下一集。
- **自动暂停**：退到后台自动暂停；返回前台刷新首页。

---


### 1.7.1 v1.1.2 修复：点开视频即闪退
- 根因：v1.1.0 重写 `NeriRenderersFactory` 时漏掉了 `setDecoderManager(decoderManagerRef)`。nextlib 0.19 要求把 `DecoderManager` 设到 `NextRenderersFactory` 上，否则 `DecoderManager.attach(player)` 会直接抛 `IllegalStateException("Set this DecoderManager on NextRenderersFactory before building the player")`，而构造 `VideoPlayerEngine` 时就会执行 `attach`，所以一进播放页就闪退。
- 修复：`NeriRenderersFactory.init` 中补回 `decoderManagerRef?.let { setDecoderManager(it) }`（同时恢复 nextlib 对音频解码器切换的 selector 包装）；`VideoPlayerEngine` 中给 `attach` / `selectVideoDecoder` / `selectAudioDecoder` / `detach` 和 `effects.attachPlayer` 都加了保护与失败日志，即使扩展渲染器初始化异常也不会直接崩。
- 顺带修复的两个隐患：
  1. 性能面板里「低功耗缓冲」原先用两个 `DefaultLoadControl` 动态热切换，播放中切到未初始化过的实例时 Media3 1.11 的 `loadingStates` 查不到该 player 会 NPE；现改为创建引擎时按当前设置固定一套 `DefaultLoadControl`，切换设置后下次进入播放器生效。
  2. `HdrProbe` 原先要求必须读到明确的 SDR 传递函数才认定「明确 SDR」，普通 H.264/HEVC 视频缺少色彩元数据时会被误判成需要走 GL 色调映射；现改为「非 PQ / HLG / Dolby Vision / BT.2020 即按 SDR 直通」，普通视频走零 GL 直通，更省电也更稳；错误兜底中 GL 相关报错的匹配范围也放宽了。


### 1.7.2 v1.1.3 新增：左右两侧上下滑手势调节亮度与音量
- 播放页左半屏上下滑：调节屏幕亮度（上滑变亮、下滑变暗），使用 Activity 窗口级覆盖亮度，退出播放页自动恢复系统亮度。
- 播放页右半屏上下滑：调节媒体音量（`STREAM_MUSIC`，上滑增大、下滑减小，按系统音量档位步进）。
- 整屏高度对应满量程，拖动中屏幕中央显示图标 + 数值 + 进度条提示，松手 0.9 秒后自动消失；横向滑动快进 / 点击显隐控制栏 / 双击暂停保持不变，锁屏状态下手势禁用。


### 1.7.3 v1.1.4 修复：选择外挂字幕文件后一直显示「正在加载…」
- 根因：`LaunchedEffect(pendingSubtitleUri)` 在协程开头就把 `pendingSubtitleUri = null`，而 LaunchedEffect 以它为 key，置空触发重组直接取消了正在执行的协程，IO 读取字幕被中断，`subtitleBusy` 永远停在 true，按钮一直显示「正在加载…」。
- 修复：把清空 `pendingSubtitleUri` 挪到 `finally` 里（等字幕读取和应用完成之后），并用 `try/finally` 保证 `subtitleBusy` 一定复位；`engine.setExternalSubtitle` 也加了异常捕获，失败会弹出错误提示而不是卡死或崩溃。


### 1.7.4 v1.1.5 新增：播放历史续播 + 外挂字幕记忆
- **播放进度自动记忆**：按视频 Uri 记录观看位置（`PlaybackHistoryStore`，SharedPreferences `neri_video_history`）。播放中每前进约 4 秒、暂停、按 Home 退到后台、离开播放页、切换上/下一集时自动保存；再次打开同一视频会直接定位到上次位置并提示「已定位到上次观看 xx:xx」。播完或滑到结尾附近自动清除记录；底部功能栏新增「从头播放」一键清零从头开始；记录最多保留 300 条，超出按时间淘汰最旧。
- **外挂字幕记忆**：选择字幕文件时会把原始字幕复制到应用私有目录（`filesDir/subtitles/<视频哈希>/<原文件名>`），并记住「视频 Uri → 字幕文件 + 显示名」映射；再次打开同一视频会自动按当前设置（ASS 原生渲染 / 文本模式）重新预处理并挂载字幕，不需要每次去文件管理器选。底部字幕面板点「移除外挂」会同时清除该视频的字幕记忆；字幕文件丢失会自动清理失效记录。
- 兼容性：字幕预处理仍沿用原有编码探测与格式转换（SRT / ASS / SSA / SUB / VTT / TTML / XML），无需持久化 SAF 授权。


### 1.7.5 v1.1.6 修复：播放中调色彩校准卡住并闪退
- 根因：Media3 1.11 在播放过程中调用 `player.setVideoEffects(...)` 会触发 `PlaybackVideoGraphWrapper` 重新注册 GL 输入流并阻塞播放线程等待流切换完成；而 `PlaybackVideoGraphWrapper` 采用非自动渲染模式，需要播放线程继续释放输出帧才能让旧流结束 → 互相等待形成死锁，表现为卡住后 ANR/闪退。另外之前用 `setVideoEffects(null)` 卸载效果链也会因空指针/流重注册出问题。
- 修复：`HdrCalibrationEffect` 改为单实例 + volatile 矩阵热更新，GL 管线只挂载一次、对象永不更换；拖动校准滑块或改预设时只调用 `effect.update(calibration)` 在 GL 线程按帧生效，不再调用 `setVideoEffects`、不再重启解码器，实时且不阻塞。SDR 直通片源第一次开启校准时仍走「停止后重开并首次挂载效果链」（此时 videoSink 尚未创建，安全）；GL 管线一旦挂上就不再摘除，关闭色调映射/恢复默认校准时把矩阵复位为数学中性，避免运行中卸载效果链再次触发死锁。`reopenWithoutGl()` 兜底同样改为矩阵复位重开。

### 1.7.6 v1.1.6 修复：播放中退到桌面卡住 / 黑屏 / 后台被杀
- 退到后台时改为在 `ON_PAUSE` 就尽早暂停播放，并主动调用 `Surface.clearFrameRate()` 清除帧率提示（避免 SurfaceView 销毁瞬间与系统刷新率切换冲突导致黑屏/卡顿）；`ON_STOP` 只做观看进度快照保存。
- 观看进度写入从主线程改为后台单线程执行（`PlaybackHistoryStore.savePositionAsync`），避免在生命周期回调里同步读写 SharedPreferences。

### 1.7.7 v1.1.7 修复/优化：HDR 色彩映射偏暗、单击呼出/关闭菜单、退后台更彻底的处理
- **HDR→SDR 色调映射提亮补偿（参考 PotPlayer 的 HDR 目标亮度/SDR 映射思路）**：反编译确认 Media3 1.11.1 的 PQ/HLG→SDR 着色器（`applyPqBt2020ToBt709Ootf`）用 `sdrMaxLuminance = 500` 尼特做归一化，而 SDR 参考白通常是 100~203 尼特，导致 HDR 片源转 SDR 后画面整体偏暗、饱和度发灰。`HdrCalibrationEffect` 新增 `hdrSdrEnhance` 开关：识别为 HDR 片源且走 GL 色调映射时，自动在 gamma 域叠加约 1.38× 增益（约等于线性光 ×2.3，把 203 尼特参考白拉回接近 100% SDR 白，类似 PotPlayer 里调高 HDR→SDR 目标亮度）和 1.06× 饱和度补偿；仍可在「色彩映射校准」滑块做亮度/对比度/饱和度/色温微调。SDR 片源不启用该补偿，不影响中性直通。
- **画面清晰度（锐化）**：新增 `SharpenEffect : SeparableConvolution`，在 GL 管线内用 Media3 原生可分离卷积做 Unsharp Mask（核 `[-k, 1+2k, -k]`，默认强度 30%，可在「色彩映射校准」面板用「清晰度（锐化）」滑块 0–100% 实时调节，0 为关闭）。仅 GL 管线生效（HDR 色调映射画面及手动开启校准的片源），SDR 直通硬解仍走零 GPU 路径；效果对象只挂载一次、卷积核热更新，不触发 `setVideoEffects` 死锁。
- **单击呼出/关闭菜单**：原先把单击/双击/横滑/上下滑的 `pointerInput` 直接挂在根 Box 上，但根 Box 内有全屏 `PlayerView` 与字幕 `SubtitleOverlay` 两个 `AndroidView`，触摸事件先被 AndroidView 消费，单击经常传不到 Compose。现在把手势层抽成独立的透明 Compose 手势 Box，放在视频层和字幕层之上、控制按钮层之下：空白处单击切换控制栏显隐（锁屏时也可单击呼出/关闭解锁按钮），双击播放/暂停，横向滑动快进，左右半屏上下滑调亮度/音量；按钮本身的点击不受影响。
- **退到桌面卡住/黑屏/后台被杀（进一步处理）**：v1.1.6 只在 `ON_PAUSE` 暂停、`ON_STOP` 保存进度，解码器、Surface、GL 管线仍挂在后台，系统冻结后台时仍可能占用 MediaCodec 导致卡住黑屏或被 LMK 杀掉。v1.1.7 在 `ON_STOP` 调用 `engine.stopForBackground()`：保存当前位置、`playWhenReady=false`、`player.stop()` 释放硬件解码器与 Surface/GL 占用，同时清除窗口常亮标记；`ON_RESUME` 调用 `resumeAfterBackgroundPaused()` 重新准备同一片源、同一外挂字幕并 `seekTo` 回上次位置，保持暂停不突然出声，点播放即可继续。`ON_PAUSE` 仍保留立即暂停 + 清除帧率提示。

## 四、v1.1.7 验证记录
- `gradle :app:assembleRelease` 编译通过；`apksigner verify` v3 签名通过；`aapt2 dump badging` 确认 `versionCode=10`、`versionName=1.1.7`。
- **未在真机/模拟器实测**（当前环境无 KVM/真机），HDR 提亮幅度、锐化观感、手势层点击命中与退后台释放效果需安装到天玑 9300+ 设备实测确认；锐化/亮度觉得过头或不够可直接在面板里调滑块。

### 1.7.8 v1.1.8 修复：单击空白处关闭菜单无效 + ASS 字幕巨大
- **单击空白处收起控制栏**：v1.1.7 的手势层只负责「控制栏隐藏时单击呼出」，控制栏显示后上层控制层是一个全屏 Box，空白区域点击没有处理。现在在控制栏背景层自身加 `detectTapGestures`：控制栏显示时点击画面空白区域立即收起（按钮自身消费点击，不会误关闭）；控制栏隐藏时仍由下方透明手势层单击呼出。锁屏状态点空白可切换解锁按钮。
- **ASS 字幕显示巨大 / 位置不对**：参考 NextPlayer 的做法，不再自己叠一层全屏 `SubtitleView`（全屏层按整个屏幕而不是视频画面区域缩放，而且会挡住播放页触摸），改为直接启用 `PlayerView` 内置 `SubtitleView`（Media3 把它放在 `AspectRatioFrameLayout` 内，天然贴合视频实际显示区域和缩放模式），自定义字幕样式（字号/颜色/描边/底条/底部留白）直接应用到该内置视图。同时 libass 视口尺寸改为按视频自身宽高 `player.videoSize` 设置（nextlib 会按比例归一化到 ≤1920×1080），不再用整屏 `playerSize`，避免旋转瞬间把横屏 ASS 按竖屏视口渲染导致字幕异常放大、拉伸。移除多余的全屏字幕 AndroidView 后也少了触摸拦截源。

## 五、v1.1.8 验证记录
- `gradle :app:assembleRelease` 编译通过；APK v3 签名校验通过；`aapt2 dump badging` 确认 `versionCode=11`、`versionName=1.1.8`。
- **未在真机/模拟器实测**（当前环境无 KVM/真机）：单击收起菜单、ASS 字幕显示比例需安装后实际确认。

### 1.7.9 v1.1.9 修复：ASS 字幕仍偏大 / 落到黑边（对照正常播放器实测截图）
- 原因：`PlayerView` 内置字幕视图位于全屏的 `exo_content_frame` 里，不是视频实际画面区域；Media3 只把视频 Surface 缩放到视频画幅，字幕视图仍铺满整屏。libass 按视频画幅（如 3840×1740）渲染出位图字幕，cue 的宽高比例是相对视频画幅的，整屏 `SubtitleView` 再把这幅 2.2:1 的位图拉伸到约 1.42:1 的手机整屏（高度多出约 1.6 倍），于是字幕被放大、并被挤到下方黑边里。
- 修复：参考 NextPlayer 的 `bitmapModifier = videoModifier` 思路，在播放页里按当前缩放模式（FIT / FILL / ZOOM / 16:9 / 4:3）和视频宽高计算视频画面在屏幕中的实际显示矩形 `videoRectSize`，把独立 `SubtitleOverlay` 放进这个矩形里绘制；`PlayerView` 内置字幕视图继续隐藏。libass 视口仍按视频宽高设置（≤1920×1080），因此 ASS 位图按原始画幅比例 1:1 映射到视频区域，字号和底部位置与正常播放器一致。SRT/VTT 等文本字幕也会落在视频画面底部。
- 同时保留 v1.1.8 的单击空白收起菜单修复。

## 六、v1.1.9 验证记录
- `gradle :app:assembleRelease` 编译通过；APK v3 签名校验通过；`aapt2 dump badging` 确认 `versionCode=12`、`versionName=1.1.9`。
- **未在真机/模拟器实测**（当前环境无 KVM/真机）：字幕显示比例已按截图问题修正，仍需安装后确认。

### 1.7.10 v1.2.0 修复：ASS 字幕仍偏大 / 落到黑边底部（补上 pixelWidthHeightRatio 显示宽高）
- 复测截图确认：v1.1.9 字幕已缩小到全屏的约 0.8 倍（恰好等于 16:9 画面高度 / 手机全屏高度），位置仍在下方黑边 → 说明 `videoRectSize` 按 16:9 算了。
- 根因：宽银幕 MKV 常以「16:9 编码尺寸 + SAR/PAR 变形（pixelWidthHeightRatio）」或 `DisplayWidth/DisplayHeight` 裁剪来承载 2.2:1 / 2.35:1 画幅。Media3 `VideoSize.width/height` 是像素尺寸，`PlayerView` 计算显示画幅时才乘 `pixelWidthHeightRatio`；我们之前直接用 `width/height`，把 2.2:1 片源当成了 16:9，于是字幕层取得过高（延伸到黑边）、libass 视口也按 16:9 渲染导致字号偏大。
- 修复：`onVideoSizeChanged` 中按 `displayWidth = width * pixelWidthHeightRatio` 保存实际显示宽高，`videoRectSize` 与 `player.setSubtitleViewportSize(...)` 都使用修正后的显示宽高；同时在 `onTracksChanged` / `onPlaybackStateChanged` 兜底同步一次 `player.videoSize`，避免回调时机错过导致状态为 0。

## 七、v1.2.0 验证记录
- `gradle :app:assembleRelease` 编译通过；APK v3 签名校验通过；`aapt2 dump badging` 确认 `versionCode=13`、`versionName=1.2.0`。
- **未在真机/模拟器实测**（当前环境无 KVM/真机）。

### 1.7.11 v1.2.1 修复：字幕彻底改用纯文本渲染 + 按真实视频 Surface 定位；音频延迟拖动卡顿/崩溃

**字幕：**
- 默认关闭 libass 位图渲染（`nativeAssRendering` 默认 `false`）。旧版即使 `videoRectSize` 反复调整，外挂/内封 ASS 仍会被渲染成巨幅扁平字幕；这一版直接把 ASS/SSA 交给 Media3 官方文本字幕管线（外挂先由 `SubtitleRepository.assToSrt` 去样式转 SRT，内封由 Media3 `SsaParser` 解析），再套用自定义字幕样式的字号/描边/底部留白，不再经过 libass 位图，规避位图视口比例与拉伸问题。
- 默认字号从 22sp 调回 16sp；旧配置一次性迁移（仍在旧默认 22sp 的降到 16sp，并把 `sub_native_ass` 迁移为关闭）。
- 字幕层矩形改为**实测 PlayerView 内 `videoSurfaceView` 的实际布局 bounds**（`VideoRectTracker` 监听 layout change，读取相对 PlayerView 的坐标），不再靠 `VideoSize` / `pixelWidthHeightRatio` / `scaleMode` 公式推测；字幕 Box 用 `offset + size` 精确覆盖视频画面，不落黑边。
- libass 视口也改成实测 Surface 宽高（nextlib 自动按比例归一化），如用户手动打开“ASS libass 原生渲染（实验）”开关，视口比例与字幕 Box 一致。
- 设置页开关改名为「ASS / SSA 使用 libass 原生渲染（实验）」，默认关闭。

**音频延迟：**
- 重写 `AudioDelayAudioSink` 的静音缓冲处理：下游 `AudioSink.handleBuffer` 返回 `false` 时，保留并重试**同一个 ByteBuffer 对象**（旧实现每次重试都 `allocateDirect` 新 buffer 丢弃旧 buffer，导致 Media3 内部 pending buffer 状态错乱，拖动延迟滑块时卡顿甚至崩溃）。
- 每次 `handleBuffer` 最多推进一个静音块，不再在一个回调里循环灌多个静音块；静音没喂完就返回 `false` 让渲染器带原输入缓冲重试。
- 正/负延迟待处理量双向互相抵消，来回拖滑块不会让静音/裁剪量累积失控；补静音分块对齐完整帧。

### 1.7.12 v1.3.0 新增：视频信息面板、首页统一设置入口、跨设备性能/功耗平衡与闪烁修复

**视频信息面板（仿系统播放器信息页）：**
- 播放页功能栏新增「视频信息」按钮，点开全屏半透明浮层：
  - 视频：编码（HEVC / AV1 / Dolby Vision 等）、语言、分辨率、帧率、码率、HDR 色彩类型、实际解码器；
  - 音频：编码（AAC / E-AC3 / DTS 等）、语言、声道布局、采样率、码率、解码器；
  - 文本：字幕编码/类型与语言；文件与播放：容器/解析器、大小、时长、累计丢帧、当前色彩管线；
  - 右侧（竖屏为上方）实时折线图：最近 30 秒「输入码率（轨道标称 / 文件平均）」与「解码码率（按当前倍速估算）」，每秒采样一次，显示当前 Mbps/kb/s 数值。
- 数据来源是 Media3 `Tracks` 当前选中/可用轨道 + 引擎解码统计，不是写死的假数据；码率缺失时回退文件大小 / 时长。

**首页统一设置入口：**
- 原来标题栏的「打开文件」按钮、播放设置 Tune 图标、齿轮按钮，以及音效状态卡片里的「音效与倍速」按钮，全部收进一个齿轮「设置」按钮。
- 点开后底部弹窗提供三项：打开文件 / 音效与倍速 / 播放、字幕与性能（HDR 校准、字幕样式、音画同步、解码与性能功耗）；空列表时的「打开文件」引导按钮保留。
- 不再在首页顶部同时铺多个入口，界面更干净。

**性能与功耗平衡（修复画面中央闪烁）：**
- **帧率匹配不再降到 24/25/30Hz**：只对 ≥48fps 片源提示 Surface 刷新率；24fps 电影保持屏幕当前刷新率。部分 OLED / LTPO 屏即使无缝切到 24Hz 也会产生明显低频闪烁（暗场与画面中央高光尤其明显），这是上一版闪烁的主要诱因之一；高帧率内容仍可匹配刷新率省电。
- **不再激进“零 GPU”**：`HdrProbe` 改为保守判定——只有系统明确返回 `COLOR_TRANSFER_SDR_VIDEO` 且非 BT.2020 / 非 Dolby Vision 的片源才跳过 GL；MKV 等容器色彩元数据缺失、文件名含 HDR/DV/HLG 或探测失败时一律走 GL 管线兜底，避免把 Dolby Vision/HDR 误判成 SDR 造成输出异常与闪烁。
- **HDR→SDR 增益改为轨道解析后动态开关**：`onTracksChanged` 按 Media3 解析出的真实视频轨 `hdrKind()` 决定是否叠加 1.38× 增益；同时识别 `dvhe/dvh1/dvav/dva1` 等 Dolby Vision codecs 字符串。初始不叠加增益，解析完成后 HDR 开、SDR 关，避免 SDR 画面被误加增益闪白；`HdrCalibrationEffect.isNoOp` 固定为 false，保证动态开关/校准热更新在 GL 链内真正生效。
- **均衡本地缓冲替代激进省电缓冲**：旧版 15s/30s/0.5s 起播/关闭回看缓冲在 4K 高码率片源上容易让解码器饥饿导致闪烁、卡顿；新版按设备内存配额与核心数自动分档（高性能档 20–45s、主流档 15–35s、轻量档 12–25s），保留 1–2s 回看缓冲，仍明显低于 Media3 默认 50s 预读。
- **跨设备适配**：新增 `DeviceProfile`，按 `ActivityManager.memoryClass`、CPU 核心数、`isLowRamDevice` 自动分档，不再针对天玑 9300+ 写死；HDR 硬件色调映射请求、SurfaceView 直出、MediaCodec 优先策略适用于高通 / 联发科 / 三星 / 华为 / Google 等各厂商解码器，不支持时自动回退 OpenGL 色调映射。

## 二、NeriPlayer / NextPlayer 源码对应关系

| 本工程文件 | 来源 / 说明 |
| --- | --- |
| `moe/ouom/neriplayer/data/model/playback/PlaybackSoundModels.kt` | NeriPlayer 原样拷贝（倍速/音调常量、归一化、半音换算） |
| `moe/ouom/neriplayer/data/model/playback/effects/*.kt` | NeriPlayer 原样拷贝：`AudioEffectsModels`（设置/音色/扬声器/运行时模型）、`AudioEffectsNormalization`、`AudioEffectsPresets`（30 预设 + 应用/保存逻辑）、`AudioEffectsSoundSections`、`AudioEffectsCodec`、`AudioEffectsResponse`（resolveDsp）、`AutoEqImport`、`NeriDspParams`（104 参数映射） |
| `moe/ouom/neriplayer/core/player/audio/effects/AudioEffectsNativeBridge.kt` + `AudioEffectsRuntimeState.kt` + `AudioEffectsAudioSink.kt` | NeriPlayer 原样拷贝（JNI 桥、跨线程发布快照、音频线程按 generation 下发 DSP 的 AudioSink 包装） |
| `moe/ouom/neriplayer/core/player/audio/output/PcmTransformSink.kt` | NeriPlayer 原样拷贝（PCM 格式转换） |
| `cpp/dsp/neri_dsp_*.cpp`、`cpp/neri_dsp_jni.cpp` | NeriPlayer 原生 C++ DSP 源码（均衡器、参数均衡、动态、空间、扬声器优化、混响、限幅、JNI 入口），编译为 `lib_neri.so` |
| `moe/ouom/nerivideo/effects/EffectsController.kt` | 新建：设置持久化、输出路由检测、DSP 快照发布、倍速/音调应用到 ExoPlayer（`PlaybackParameters(speed, pitch)`，Media3 Sonic） |
| `moe/ouom/nerivideo/player/NeriRenderersFactory.kt` | 继承 nextlib `NextRenderersFactory`，重写 `buildAudioSink` 把 `DefaultAudioSink`（关浮点、关 PlaybackParams）包进 `AudioEffectsAudioSink`；类似 NeriPlayer 的 `ReactiveRenderersFactory` |
| `moe/ouom/nerivideo/player/VideoPlayerEngine.kt` | 新建：ExoPlayer 构建、`DecoderManager`、系统/FFmpeg 解封装切换、解码器切换、轨道枚举与选择（参考 NextPlayer 的 `DecoderManager` 用法） |
| `ui/theme/Theme.kt`、`ui/components/NeriComponents.kt`、`ui/effects/EqualizerGraph.kt` | 按 NeriPlayer 的 Compose 组件风格重写（深色中性底 + 淡紫主色 #C9B8FF + 粉 #FFB3C8） |
| `ui/effects/EffectsSettingsScreen.kt`、`EffectsTabs.kt`、`EffectsEditor.kt`、`EffectsQuickSheets.kt` | 对应 NeriPlayer `ui/screen/tab/settings/audio/AudioEffectsSettingsPage.kt` 等 8 个文件与 `nowplaying/toolbar/PlaybackAudioQuickSheet.kt` |
| `ui/home/HomeScreen.kt`、`ui/player/PlayerScreen.kt`、`ui/NeriVideoApp.kt` | 新建：视频库首页、播放器控制层、页面导航 |
| `res/values/strings.xml` | 中文文案沿用 NeriPlayer `values-zh/strings_audio_effects.xml` 的键名与措辞 |

---

## 三、目录结构

```
NeriVideo/
├─ app/
│  ├─ build.gradle.kts
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ cpp/                       # CMake + NeriPlayer 原生 DSP 源码 → lib_neri.so
│     ├─ java/moe/ouom/neriplayer/  # 原样复用的 NeriPlayer 音效源码（包名未改，JNI 符号必须一致）
│     ├─ java/moe/ouom/nerivideo/   # 新建：controller / player / data / ui
│     └─ res/                       # 中文文案、主题、自适应图标
├─ README.md / LICENSE / NOTICE.md
├─ .gitignore                       # 已忽略 keystore/、local.properties、build/ 等本地产物
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
```

## 四、构建

依赖：JDK 17、Android SDK Platform 36、Build-Tools 36.0.0、NDK 27.0.12077973、CMake 3.22.1、Gradle 8.14.3。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk      # 或写 local.properties 的 sdk.dir
cd NeriVideo
gradle :app:assembleRelease                   # 产物：app/build/outputs/apk/release/app-release.apk
gradle :app:assembleDebug                     # 调试包：app/build/outputs/apk/debug/app-debug.apk
```

发布签名默认从环境变量 `NERIVIDEO_KEYSTORE`、`NERIVIDEO_STORE_PASSWORD`、`NERIVIDEO_KEY_ALIAS`、`NERIVIDEO_KEY_PASSWORD` 读取，或在本地 `keystore/keystore.properties`（已 gitignore）中配置；未提供签名配置时 `assembleRelease` 产出未签名包。

> 本机打包时因网络环境使用自建信任库：`JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=... -Djavax.net.ssl.trustStorePassword=changeit"`，普通开发机无需此步。

## 开源协议

本项目以 **GNU General Public License v3.0** 开源，详见 [LICENSE](LICENSE)。由于复用了 GPL-3.0 的 NeriPlayer 与 NextLib 组件，再分发时请保留相同许可证与 [NOTICE.md](NOTICE.md) 中的署名说明。

## 五、使用小贴士

- 首次打开先在首页点「去授权」扫出全库视频；不想授权就直接点「打开文件」单选视频。
- 播放页底部「倍速 1.00x」→ 快捷调速/变调；「音效 · 原声」→ 总开关 + 风格预设一键切换；面板右下「更多设置」进完整 8 页签。
- 从播放页进设置时视频会继续播放（可把系统音量调小后边听边调 EQ）。
- 某些网络下载的冷门封装（RMVB/AVI/WMV）播放报错时不用管，会自动依次尝试 FFmpeg 解封装 → FFmpeg 软解；也可在「解码」面板手动指定。
- 外放音效（扬声器优化）只在 `当前输出=手机扬声器` 时生效，插耳机自动切到耳机配置。
- 看 HDR 电影：播放页底部「HDR/校准」→ 可开关「HDR → SDR 色调映射」「强制 SDR 窗口输出」、选预设或拖四项校准滑块；「解码」面板可确认走的是「硬件色调映射直通」还是「OpenGL 色调映射」。
- 外挂字幕：播放页底部「字幕」→「加载外挂字幕」→ 选 .srt/.ass/.ssa/.sub/.vtt 等；「字幕样式」里调字号/颜色/描边/背景/底部留白，带实时预览。
- 首页右上角滑块图标 或 播放页底部「播放设置」→ 完整设置页（HDR 校准 / 字幕样式 / 音画同步 / 性能功耗）。
- 蓝牙耳机看片口型对不上：播放页底部「音画同步」→ 拖到 +150 ~ +250 ms 试听，直到口型与声音对齐；「音轨」面板顶部也能直达。

## 六、验证情况与已知限制

- v1.1.6：修复播放中色彩校准卡住闪退（效果矩阵热更新不再重设 VideoEffects）、优化退到桌面时的暂停与帧率清理；`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功，`aapt2 dump badging` 校验 versionCode 9 / versionName 1.1.6。
- v1.1.5：新增播放进度记忆续播与外挂字幕记忆；`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功，`aapt2 dump badging` 校验 versionCode 8 / versionName 1.1.5。
- v1.1.4：修复外挂字幕选择后卡在「正在加载…」；`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功，`aapt2 dump badging` 校验 versionCode 7 / versionName 1.1.4。
- v1.1.3：新增左侧上下滑调亮度、右侧上下滑调音量手势与中央提示浮层；`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功，`aapt2 dump badging` 校验 versionCode 6 / versionName 1.1.3。
- v1.1.2：修复进入播放页闪退（补回 `setDecoderManager` 调用）并加固 LoadControl/HDR 探测；`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功，`aapt2 dump badging` 校验 versionCode 5 / versionName 1.1.2。
- v1.1.1：新增音频延迟 Sink 并通过 `compileDebugKotlin`、Release 签名打包；`aapt2 dump badging` 校验 versionCode 4 / versionName 1.1.1，dex 内含 `AudioDelayAudioSink`、`PlaybackSettingsLimits`。
- v1.1.0：`media3-effect:1.11.1`（经 `mavenLocal()` 本地仓库引入）+ nextlib `1.11.1-0.19.0`（Media3 1.12.0-rc02 需要 compileSdk 37，本机 SDK 最高 36，故沿用 1.11.1）。
- 已在本机完成：`compileDebugKotlin` 通过；Release APK 构建并 v2 签名成功；`aapt2 dump badging` 校验 `moe.ouom.nerivideo` / versionCode 3 / versionName 1.1.0；APK 内含 `lib_neri.so`、`libmedia3ext.so`、`libass.so` 及 FFmpeg 动态库，dex 中确认包含 `HdrCalibrationEffect`、`HdrProbe`、`SubtitleRepository`、`PlaybackSettingsStore`、`androidx.media3.effect.SingleInputVideoGraph` 等新类；校准矩阵已人工核算（Rec.709 luma 饱和度、0.5 灰轴对比度、红蓝色温增益、列主序平移量）。
- 已知限制（如实说明）：
  - **未做真机 / 模拟器实机运行验证**：当前构建环境没有安卓设备与可用模拟器。HDR 硬件色调映射请求在不同厂商解码器的接受度、`Window.setColorMode` / `desiredHdrHeadroom` 在具体机型上的实际亮度表现、GL 色调映射画面观感、外挂字幕样式与 libass 渲染效果、帧率切换省电幅度，均需安装后实测确认。
  - 硬件色调映射 `KEY_COLOR_TRANSFER_REQUEST` 是 Android 12+ 的「请求」，解码器可忽略；此时若 OpenGL 兜底也被关闭（或已被 GL 异常兜底关掉），HDR 片源会按原始 HDR 帧解码，但窗口仍被锁定 SDR 模式，由系统/显示侧裁剪映射，亮度和色彩可能不完全准确。
  - 校准滑块只有在 OpenGL 效果管线激活时才有画面作用：SDR 直通状态下拖校准滑块会自动以当前播放位置重启一次并启用 GL 管线（启用后不会再回到零 GL，直到关闭色调映射且校准归中性/重进播放）。
  - 自定义文字样式作用于 SRT/VTT/TTML 及「关闭 libass」后的外挂 ASS 文本字幕；开启 libass 原生渲染的 ASS/SSA 由字幕文件自带样式以位图 cue 绘制，不受字号/颜色/描边/背景设置影响（底部留白也不移动位图位置）。
  - 外挂 `.sub` 仅支持 MicroDVD 文本格式；VobSub（`.sub`+`.idx` 二进制图形字幕）、PGS 图形外挂字幕暂不支持加载外挂文件（内嵌 PGS/VobSub 仍由 libass/FFmpeg 路径渲染）；关闭 libass 时内嵌 ASS 仍走原生渲染，不做文本化。
  - 编码探测对无法识别的字符集回退 GBK/UTF-8；极端编码（如 Big5、Shift-JIS）可能出现乱码。
  - 关闭「ASS/SSA 原生渲染」只影响之后新加载的外挂字幕，已加载的需要重新加载一次。
  - 音频延迟（音画同步）的正/负偏移依赖下游 `DefaultAudioSink` 以音频时钟对齐视频：正值靠插入静音、负值靠裁剪样本 + 锚定时间戳实现，状态机已人工推演但**未真机试听验证**；不同蓝牙编码（SBC/AAC/aptX/LDAC/LC3）延迟不同且随连接波动，需要按你的耳机实测一个合适值；调整过程中（尤其大幅拖动）可能听到极短的填充/跳过感，属正常。`handleBuffer` 返回 false 等待静音逐块喂入时依赖渲染器重试同一输入缓冲，个别非常规 FFmpeg 音轨若出现轻微异常可把延迟归零并切一次音轨/seek 恢复。
  - 未实现：亮度/音量竖向手势、画中画、后台音频播放、投屏、SMB/WebDAV 远程视频、横竖屏独立进度记忆、外挂 VobSub/PGS。
- 多声道片源（5.1 / 7.1）统一下混为 2.0 立体声播放，不再保留多声道直出（HDMI 多声道功放场景如需原声道输出请用系统播放器）。
- 视频播放时倍速/音调经 Media3 Sonic 处理（与 NeriPlayer 一致：关浮点输出与 PlaybackParams），在极低倍速（<0.5x）下音质取决于 Sonic；音效 DSP 在 Sonic 之后由 `AudioEffectsAudioSink` 接管，两者互不冲突。

### 1.7.13 v1.3.1：实时码率改为采样解码器真实字节 + 可开关的实时功耗监测

**① 修复「视频信息」码率检测无效：改为读取解码器真实输入样本**

- 旧版折线图只是把轨道标称 `Format.bitrate`（MKV/HEVC 常见为 `-1`）或「文件大小 ÷ 时长」的平均值每秒重复画一遍，看起来是直线，无法反映 VBR 和实际解码吞吐。
- 新增 `player/VideoBitrateMeter.kt`：在硬解渲染器 `NeriVideoRenderer.onQueueInputBuffer()` 里读取 Media3 已 `flip()` 的输入缓冲 `data.remaining()`（即当前压缩样本的真实字节数）和 PTS，保留最近约 1 秒滑动窗口：
  - **解码吞吐码率**：窗口内真实字节数 ÷ 墙钟时间，会随倍速、卡顿、丢帧变化（比如 2x 播放约等于片源码率 ×2）。
  - **内容实时码率**：同一批样本按媒体时间轴（`maxPts − minPts`）折算，反映片源 VBR 的镜头变化；过 1.5 秒没有新样本（暂停/缓冲）自动标为无效，不把旧曲线拖成直线。
- `VideoPlayerEngine.videoInfoSnapshot()` 优先使用实测值，测不到时再回退「轨道标称码率」或「文件大小 / 时长估算」；浮层新增「码率来源」一行明确显示当前是哪种来源。
- 已知限制：仅 hook 了 Media3 硬件解码路径 `NeriVideoRenderer`；手动切换 FFmpeg 软解（`FfmpegVideoRenderer`）时自动回退标称/文件估算，码率来源会如实标注。

**② 新增实时功耗监测（默认关闭，可自行开关）**

- 新增 `player/PowerMonitor.kt`：使用 Android 公开 API `BatteryManager.getIntProperty(BATTERY_PROPERTY_CURRENT_NOW)` 读取电池电流（µA，无效时回退 `CURRENT_AVERAGE`），从粘性广播 `ACTION_BATTERY_CHANGED` 读取电压、温度、电量与充电状态，计算 `功耗(W) = |电流(µA)| × 电压(mV) / 10⁹`；不 root、不新增权限。
- 开关：设置 → 播放、字幕与性能 → 性能功耗 → **「实时功耗监测」**（`powerMonitorEnabled`，默认关闭，SharedPreferences 键 `perf_power_monitor`）。关闭时不创建采样、不刷新界面；开启后只在播放页位于前台时以 1Hz 采样，退到后台自动停采。
- 显示位置：播放页顶栏信息行显示「功耗 X.XX W」；「视频信息」浮层新增「功耗」区块，列实时功耗、电流、电压、电池温度、电量与数据来源。
- 设备不支持电流读数时（部分机型 `CURRENT_NOW` 返回 `Int.MIN_VALUE`）会显示「设备不支持电池电流读取」，不会显示假数据；充电时功耗为充电功率（会标注充电中）。
- 参考 AOSP「Measure device power」与开源电池监测应用的通用做法（BatteryManager 电流 × 电压），无需 root。


### 1.7.14 v1.3.2：外挂 PGS/Sup 特效字幕支持（取消 8MB 限制）

- 问题：旧版外挂字幕统一 `readBytes()` 整包读取并硬编码 8MB 上限，而蓝光 `.sup`（PGS 图形特效字幕）通常 20–100MB，直接报「字幕文件过大（超过 8MB）」；即使放开大小，旧流程也会把 `.sup` 当未知文本按 SRT 解码，内容必然是乱码。
- 限制调整：`PlaybackHistoryStore.importSubtitleFile` 改为 64KB 流式复制，上限 300MB（不再整包进内存）；`SubtitleRepository` 文本字幕上限 32MB，PGS `.sup/.pgs` 上限 300MB 且不再二次复制（直接交给解析器）。
- 新增 `subtitle/PgsSupSubtitle.kt`：
  - 按 PGS 段格式（PG 头 + PTS/DTS + type/size）扫描 `.sup`，支持 PCS/PDS/ODS/END 段、ODS 分片拼接、对象裁剪（crop）、epoch 状态重置、调色板更新与按 YCbCr（BT.709/BT.601）转 ARGB；
  - 只建立轻量索引（显示集开始时间 + 对象在文件中的偏移 + 调色板），不把 30MB+ 原文件或全部位图常驻内存；播放时按播放位置二分查找当前显示集，仅解码当前这一条 PGS RLE 位图并合成裁剪后的位图 Cue（最近 2 条缓存），空显示集/清除显示集自动隐藏上一句；
  - 解析逻辑对照 FFmpeg `pgssubdec.c`，已用合成 `.sup` 验证索引时间段（显示/清除/再次显示）正确。
- 播放页接入：`PlayerScreen` 管理 PGS 字幕状态，位置轮询每 200ms 同步当前显示集，IO 线程懒解码，字幕层复用 `SubtitleOverlay` 按视频实际矩形绘制；支持记住上次字幕自动恢复、字幕面板显示「外挂 · 文件名」、切换内嵌字幕或「移除外挂」时清除 PGS；支持 SRT/ASS/SSA/SUB/VTT/TTML/XML/SUP(PGS)。
- 已知限制：PGS 通过自身解析器绘制，不套用文本字幕的字号/颜色/描边样式（图形字幕本身自带样式），也不受「ASS 原生渲染」开关影响；未在真机实测（本环境无安卓设备/模拟器）。

### 1.7.15 v1.3.3 修复：外挂 PGS/Sup 特效字幕被纵向放大、比例失调并掉到下方黑边

- 问题复现（对照用户截图实测）：图1（本播放器）中文字幕带高约 76px、宽约 376px，落在视频画面下方黑边（y≈1237–1377）；图2（正常播放器）同款字幕中文高约 41px、位于视频画面内下方（y≈1031–1105）。纵向放大约 1.66 倍、横向基本一致，是典型的**非等比拉伸**。
- 根因定位：
  1. `PlayerScreen` 的 `VideoRectTracker` 直接拿 `PlayerView.videoSurfaceView` 的 bounds 当字幕层矩形；但部分解码路径下 SurfaceView 本身是全屏 4:3（2049×1440，画面由解码器/播放器在内部居中加黑边），而真实视频画面只是中间的 2.39:1 横条（约 2049×866，top≈280）。旧逻辑把全屏当成画面矩形，于是 PGS 字幕层父高度从 866 变成 1440。
  2. `PgsSupSubtitle.decodeCueAt` 把 PGS 位图交给 Media3 `SubtitleView/SubtitlePainter`，用 `left/canvasW`、`top/canvasH`、`outW/canvasW`、`outH/canvasH` 的分数分别映射到父视图宽高；父视图高度错误时纵向被单独拉长，且画布与视频宽高比不一致时也会被非等比拉伸。用全屏 2049×1440 反推：横向 2049/1920≈1.07、纵向 1440/804≈1.79，字幕高度放大 1.66 倍、y 落到约 1250，与图1实测完全吻合。
- 修复：
  1. 新增 `computeVideoContentRect`：在实测 Surface 矩形内再按视频显示宽高比（`videoWidth/videoHeight`，已含 PAR）与缩放模式（FIT / FILL / ZOOM / 16:9 / 4:3）计算**真实画面矩形**；Surface 本身比例正确时原样返回，Surface 全屏/含黑边时剔除黑边。`activeVideoRect` 与 `setSubtitleViewportSize` 都改用这个矩形，覆盖硬解/软解/各种缩放模式。
  2. PGS 不再走 Media3 的分数宽高映射：`PgsSupSubtitle` 改为返回原生帧 `PgsFrame`（裁剪位图 + PGS 画布宽高 + 画布内像素坐标）；新增 `PgsSubtitleCanvas`（Compose `Canvas.drawImage`），先把整张 PGS 画布按 `min(画面宽/画布宽, 画面高/画布高)` **等比缩放并居中**适配进真实画面矩形，再按统一比例映射位图位置和大小，字形比例不再变形、位置与正常播放器一致，也不受 Surface/设备差异影响。
- 已知限制：同 v1.3.2，本环境无真机/模拟器，修复基于参考图像素测量 + Media3 1.11.1 字节码反编译 + 几何推导，实际观感需安装后确认。

### 1.7.16 v1.3.4 调整：视频信息/码率窗口改为紧凑悬浮卡片（参考正常播放器样式）

- 问题：v1.3.0 起「视频信息」浮层是全屏黑底 + 左侧 300dp 信息列 + 右侧吃满剩余空间的大码率图，在平板上几乎盖住整个视频画面，观感突兀。
- 调整（`ui/player/VideoInfoOverlay.kt`）：
  - 改为左上角半透明圆角悬浮卡片：宽屏下宽度约 70%（上限 700dp）、高度由内容决定（约 230–280dp），不再全屏遮罩，卡片外视频完整可见并可继续操作（卡片自身吞掉点击防误触）；窄屏/手机自动改为卡片内上下布局；
  - 左列信息（视频/音频/文本/功耗/文件与播放）改为紧凑字号（10.5sp、行高 14sp、标签列 54dp），高度上限 250dp，超出可纵向滚动（包含开启后的功耗明细）；
  - 右侧码率折线图固定为 340×150dp 小窗（窄屏 132dp 高），刻度字号 9sp、边距和线宽同步收紧，图例缩小；标题与关闭按钮也同步精简。
- 保留原有全部信息字段与实时码率/功耗监测逻辑不变；仅调整信息窗布局与尺寸。

### 1.7.17 v1.3.5 修复：视频信息「帧率」「音频码率」显示 —

- 问题：MKV 片源（Dolby Vision HEVC + E-AC3 5.1）下，Media3 轨道 `Format.frameRate` 与 `Format.bitrate` 为未设置（-1），旧逻辑只读这两个字段，导致帧率永远显示 `—`、音频码率显示 `—`，同时输入/解码码率统计也漏掉了音频轨。
- 修复：
  1. 新增 `player/MediaInfoProbe.kt`：打开视频时在后台守护线程用系统 `MediaExtractor` 做一次轻量探测（不阻塞播放、按 Uri 只探一次）：
     - 视频轨读取 `KEY_FRAME_RATE` / `KEY_CAPTURE_RATE`（Android 的 Matroska 解析器会按 `DefaultDuration` 解析出 24.000 这类帧率）；
     - 音频轨先读 `KEY_BIT_RATE`，拿不到时直接读取开头 2–3 秒的压缩音频样本，按「样本总字节数 × 8 ÷ PTS 跨度（补最后一帧时长）」计算实际平均码率（如 E-AC3 5.1 约 640–768 kb/s），仅读几十 KB 数据。
  2. 帧率增加兜底链：选中视频 `Format.frameRate` → 其它视频轨 `Format.frameRate` → `MediaInfoProbe` 容器帧率 → **实际送显帧 PTS 动态估算**（最近 48 帧，跳转/暂停自动重置，每帧仅一次环形数组写入）→ 解码器输入格式帧率；`VideoFrameMetadataListener` 改为始终挂轻量回调（关闭帧率匹配时只做 PTS 统计，不触碰屏幕刷新率）。
  3. 音频码率回退到 `MediaInfoProbe` 实测值，并同步计入「输入码率 / 解码码率」与图例（之前只有视频码率，等于漏算音轨）。
- 已知限制：本环境无真机/模拟器，未实测该 MKV 的具体探测结果；若系统 `MediaExtractor` 对极端封装抛错，帧率仍可由送显帧 PTS 动态得出（约 1–2 秒后显示），音频码率则保持 `—`。

## 八、v1.2.1 验证记录

- `gradle :app:assembleRelease --offline` 编译通过（仅 Kotlin 既有弃用警告）；outputs APK versionCode 14 / versionName 1.2.1。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名/版本正确。
- 本环境无真机/模拟器，以下为静态验证：字幕路径默认走文本线路（`nativeAssRendering=false`，外挂 ASS 在 `textMode=true` 下转 SRT）；`VideoRectTracker` 读取 `PlayerView.videoSurfaceView` 相对窗口位置并更新字幕 Box 偏移/尺寸；`AudioDelayAudioSink` 已确保重试复用同一静音 ByteBuffer 并对正负 pending 双向抵消。真机效果需安装后实测确认。

## 九、v1.3.0 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 15 / versionName 1.3.0。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名/版本正确。
- 静态检查：视频信息浮层读取 Media3 轨道与文件信息并每秒采样；首页仅保留一个设置齿轮入口（底部弹窗整合三项）；帧率提示限制在 48–240fps；`HdrProbe` 仅明确 SDR 传递函数才直通，Dolby Vision codecs 字符串已覆盖；`HdrCalibrationEffect` 保持非 no-op 支持动态 HDR 增益；缓冲按 `DeviceProfile` 三档自适应。
- 本环境无真机/模拟器，闪烁修复与性能/功耗手感需安装后实机确认。


## 十、v1.3.1 验证记录

- `gradle :app:assembleRelease --offline` 编译通过（仅既有 Kotlin 弃用警告）；APK versionCode 16 / versionName 1.3.1。
- 静态验证：`javap` 确认 Media3 `DecoderInputBuffer.flip()` 会把 `data` 的 limit 设为样本末尾，`MediaCodecRenderer` 在调用 `onQueueInputBuffer` 前执行 flip，因此 `data.remaining()` 即真实压缩样本大小；`NeriVideoRenderer` 覆盖 `onQueueInputBuffer` 并上报 `VideoBitrateMeter`。
- 静态验证：`PlaybackSettings` 新增 `perf_power_monitor` 默认 false；`PlayerScreen` 的功耗采样协程由 `powerMonitorEnabled && inForeground` 控制，关闭/后台自动取消；`PowerMonitor` 仅使用公开 `BatteryManager` API。
- 本环境无真机/模拟器：码率曲线在真实硬解/软解片源上的数值、功耗读数准确度（不同厂商库仑计/电压采样差异）需安装后实测确认。你反馈的「画面中央闪烁」在 v1.3.0 已通过取消 24/30fps 帧率匹配、保守 HDR 判定与动态 HDR 增益修正，v1.3.1 未再改动渲染路径。

## 十一、v1.3.2 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 17 / versionName 1.3.2。
- 用合成 `.sup`（PCS epoch start + PDS + ODS + END，随后 PCS 0 对象清除，再下一句）在 JVM 上跑 `PgsSupSubtitle.parse/findActiveIndex`：500ms→-1、1500ms→0、3500ms→-1、5000ms→2、6200ms→2，时间索引正确。
- 修复了 END 段 payload 长度为 0 被误判为空段跳过的 bug（导致最初解析不到任何显示集）。
- 本环境无真机/模拟器：真实片源 `.sup` 的 RLE 解码画面、裁剪位置、透明混合与 30MB+ 文件加载耗时需安装后实测确认。

## 十二、v1.3.3 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 18 / versionName 1.3.3。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名/版本正确。
- 静态核对：Media3 1.11.1 `SubtitlePainter.setupBitmapLayout` 确认 bitmap cue 的宽 = `parentWidth * cueSize`、高 = `parentHeight * cueBitmapHeight`，纵向缩放完全取决于父视图高度；结合图1 实测 1440/866≈1.66 的纵向畸变与 y 偏移，定位为 SurfaceView 全屏导致字幕层父矩形取成全屏。
- 修复后几何推演：Surface=2049×1440、视频 2.39:1 → `activeVideoRect`≈2049×857（top≈291）；PGS 画布 2.39:1 时 scale≈1.066，字幕等比绘制在画面内，不再落入黑边；16:9 PGS 画布在 2.39:1 片源上按统一 scale 居中，不会拉伸。
- 本环境无真机/模拟器，实际 PGS 观感与不同缩放模式（FIT/FILL/ZOOM/16:9/4:3）需安装后实测确认。

## 十三、v1.3.4 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 19 / versionName 1.3.4。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名/版本正确。
- 静态检查：宽屏卡片宽 70%（≤700dp），左列 300dp 可滚动，右侧图 340×150dp；窄屏卡片占满宽度并改为纵向布局，信息列 210dp 高度可滚动。
- 本环境无真机/模拟器：实际卡片在手机/平板横竖屏下的高度与文字换行需安装后确认。

## 十四、v1.3.5 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 20 / versionName 1.3.5。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名/版本正确。
- 静态核对：`MediaInfoProbe` 使用 `MediaExtractor.setDataSource(context, uri, null)`，与项目已有 `HdrProbe` 同一路径；音频采样估算读取约 2–3 秒压缩样本，E-AC3 单帧 32ms 约需 64–90 帧、不到 100KB，后台线程执行；帧率动态估算环形缓冲 48 帧，送显 PTS 间隔异常（跳转/暂停/重播）时自动清零。
- 本环境无真机/模拟器：需安装后确认该 MKV 的帧率（应显示 24.000 或动态估算 24.0x）与音频码率（DDP5.1 约 768 kb/s）显示正常。

## 十五、v1.3.6 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 21 / versionName 1.3.6。
- `apksigner verify` v3 签名通过；`aapt2 dump badging` 校验包名 `moe.ouom.nerivideo` / versionCode 21 / versionName 1.3.6 / application-label 音理视频正确。
- 首页重构：新增 `VideoFolder` 与 `VideoRepository.queryFolders()`（MediaStore `BUCKET_ID` / `BUCKET_DISPLAY_NAME` 分组、文件夹按名称排序）；`HomeScreen` 默认只展示文件夹列表，点击进入文件夹视频列表，支持返回、搜索、列表/网格切换和右下角打开文件 FAB。
- 本环境无真机/模拟器：实际设备上的 MediaStore 文件夹显示名、文件夹数量与列表/网格切换视觉效果需安装后确认。

## 十六、v1.3.7 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 22 / versionName 1.3.7；`apksigner verify` v3 签名通过。
- 新增 `diagnostics/DiagnosticLog.kt`：默认关闭，SharedPreferences 手动开关；日志写入 `filesDir/diagnostics/nerivideo-diag.log`，超过 2MB 自动轮转为 `.old`；通过 `FileProvider` 导出并分享文本文件。
- 埋点：`VideoPlayerEngine` 记录引擎初始化、open 参数、解码器初始化、视频输入格式、播放状态/暂停恢复、退后台/回前台、外挂字幕、GL/FFmpeg 解封装/软解重试、播放错误与完整堆栈；`PlayerScreen` 记录 `onPlayerError` 详细上下文、轨道变化、视频尺寸变化、每 10 秒心跳；`NeriVideoApp` 记录启动与外部文件打开。
- 首页设置弹窗新增「诊断日志」开关与「分享诊断日志」入口；播放错误页在开启日志时显示「分享日志」按钮。
- 本环境无真机/模拟器：实际设备上的日志写入、FileProvider 分享面板与错误页布局需安装后确认。


## 十七、v1.3.8 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 23 / versionName 1.3.8；`apksigner verify` v3 签名通过。
- 根据 v1.3.7 实测日志修复 HDR/Dolby Vision MKV 续播报错（`MatroskaExtractor`: `No valid varint length mask found`）：
  - Media3 解封装在非零续播位置发生 IO/varint 错误时，先回退 10 秒重试一次；仍失败则清除该视频的续播进度并从头以系统解封装重开。
  - 自动降级链识别 HDR/Dolby Vision（`currentVideoHdrKind().isHdr`），不再对 HDR 片源尝试 NextLib FFmpeg 解封装（其明确拒绝 `HDR metadata is not supported by FFmpeg extraction; use HW`）。
  - 若因其他路径仍触发 FFmpeg 解封装的 HDR 拒绝错误，自动切回系统解封装 + FFmpeg 软解，不再把 FFmpeg 软解与 FFmpeg 解封装绑死重试。
  - 错误页「重试」改为恢复自动解码模式、清空续播进度并从头打开，避免用户手动重试再次进入 FFmpeg 解封装 + HDR 的死路。
- 本环境无真机/模拟器：需安装后用同一部 `2025.2160p...DV.HDR...mkv` 验证续播恢复与从头播放是否成功。


## 十八、v1.3.12 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 27 / versionName 1.3.12；`apksigner verify` 通过；`aapt2 dump badging` 校验包名 `moe.ouom.nerivideo` 正确。
- v1.3.9 内嵌音效面板：新增 `ui/effects/EffectsInlineOverlay.kt`，播放页音效改为覆盖在视频画面上的半透明浮层；`NeriComponents` 新增 `LocalNeriInlinePanel` 使卡片/胶囊在浮层内半透明；`EqualizerTab(inline=true)` 提供 10 段竖排均衡滑杆；8 个音效分区均可直接调节，倍速面板「更多」也进入该浮层。
- v1.3.10 长按倍速：`EffectsController.startTemporarySpeed()/restoreTemporarySpeed()` 临时切换 2.0x 且不改持久化设置；`PlayerScreen` 长按手势（约 0.4–0.5 秒）触发触感反馈、顶部提示「2.0x 倍速中 · 松手恢复」，松手/取消/切后台/打开面板/锁定自动恢复，并避免松手误触单击。
- v1.3.11–v1.3.12 锁屏交互：移除顶栏锁图标与中央「点击解锁」药丸；左右边缘同一个按钮切换锁定/解锁（锁定显示开锁图标，解锁显示闭锁图标）；锁定后按钮 3 秒自动隐藏，点击画面重新呼出并重新计时，点画面不会直接解锁。
- 说明：v1.3.9–v1.3.12 先经多轮真机测试迭代，本版本为合并发布版；真机上的浮层透明度、长按手感与锁按钮自动隐藏节奏仍建议按实际设备继续微调。


## 十九、v1.3.13 验证记录

- `gradle :app:assembleRelease --offline` 编译通过；APK versionCode 28 / versionName 1.3.13；`apksigner verify` v2 签名通过；`aapt2 dump badging` 校验包名 `moe.ouom.nerivideo` 正确。
- 屏幕左右滑动调进度时，`PlayerScreen` 记录拖动前 `playWhenReady` 状态并暂停播放，拖动中每 80ms 最多 `seekTo` 一次目标时间，同时更新 `positionMs` 与中央时间预览，使视频画面、底部时间和进度条同步跟随手指；松手执行最终定位并恢复原播放/暂停状态，取消手势则回到拖动前位置；拖动期间播放按钮保持拖动前图标状态。
- 本环境无真机/模拟器：实际设备上的拖动跟手帧率、不同解码器（硬解/FFmpeg 软解）下的 seek 预览延迟与松手恢复手感需安装后确认。
