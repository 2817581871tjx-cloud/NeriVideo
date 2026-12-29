# 音理视频 NeriVideo v1.3.6

一款主打「高规格影音 + 原生 DSP 音效」的 Android 本地视频播放器：音效与倍速系统基于开源项目 [NeriPlayer（音理音理！）](https://github.com/cwuom/NeriPlayer)（cwuom，GPL-3.0），视频播放基于 Media3/ExoPlayer + NextLib，支持 HDR→SDR 省电观影、外挂特效字幕（含 300MB 级 PGS/Sup）与手势操作。

## 本版本更新（v1.3.6）

- **首页改为按文件夹展示本地视频**：像文件管理器一样列出视频所在文件夹（大号文件夹图标 + 文件夹名 + 「N 个视频」），不再在首页直接铺开所有视频。
- **点击文件夹进入视频列表**：进入文件夹后展示其中的视频（缩略图、时长、分辨率、大小），并把当前文件夹的视频作为播放队列；支持顶部返回与系统返回键回到文件夹列表。
- **首页交互**：顶部标题「文件夹」；右上角提供搜索、列表/网格视图切换、设置入口；搜索支持按文件夹名或文件夹内视频名过滤；文件夹内也支持搜索。
- **右下角播放 FAB**：蓝色/主题色圆形播放按钮，点击直接调用系统文件选择器打开单个本地视频。
- **文件夹数据**：通过 MediaStore `BUCKET_ID` / `BUCKET_DISPLAY_NAME` 聚合，按文件夹名称升序排列，多文件夹内视频按添加时间倒序。
- 保留 v1.3.5 的全部修复：视频信息帧率/音频码率显示、左上角紧凑悬浮卡片、PGS/Sup 字幕等比绘制、实时功耗监测与实时码率曲线。

## 安装包信息

- 文件：`NeriVideo-v1.3.6.apk`
- 版本：versionCode 21 / versionName 1.3.6
- 大小：约 62 MB
- 架构：`arm64-v8a` + `armeabi-v7a`
- 最低系统：Android 9（API 28），targetSdk 36
- 签名：APK Signature Scheme v3
- SHA-256：`fb1dfb570a9e2b8f7d1d3a7b705a18fcac338a05872f565d94f19784259aa062`

## 开源标注与协议

GPL-3.0。音效 DSP 原样复用自 [cwuom/NeriPlayer](https://github.com/cwuom/NeriPlayer)（GPL-3.0），解码能力依赖 [anilbeesetti/nextplayer](https://github.com/anilbeesetti/nextplayer) 的 NextLib（GPL-3.0）与 AndroidX Media3（Apache-2.0）。详见仓库 `LICENSE` 与 `NOTICE.md`。