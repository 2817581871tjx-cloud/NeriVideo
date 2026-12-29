# 音理视频 NeriVideo v1.3.7

一款主打「高规格影音 + 原生 DSP 音效」的 Android 本地视频播放器：音效与倍速系统基于开源项目 [NeriPlayer（音理音理！）](https://github.com/cwuom/NeriPlayer)（cwuom，GPL-3.0），视频播放基于 Media3/ExoPlayer + NextLib，支持 HDR→SDR 省电观影、外挂特效字幕（含 300MB 级 PGS/Sup）与手势操作。

## 本版本更新（v1.3.7）

- **新增诊断日志抓取功能（手动开关，默认关闭）**：用于定位「看着看着突然无法播放」这类问题。
  - 开启方式：首页右上角设置 → 底部弹窗底部「诊断日志」开关。
  - 复现问题后：回到设置点击「分享诊断日志」；若已弹出播放错误页，开启日志时错误页也会出现「分享日志」按钮。
  - 记录内容：设备与 App 版本信息、每次打开视频的完整参数（封装/解封装模式、解码模式、HDR 与 GL 管线开关、字幕配置）、解码器初始化、视频输入格式（codec/分辨率/帧率/HDR/色彩）、轨道快照、播放状态变化、每 10 秒播放心跳（位置/缓冲/解码器/丢帧）、外挂字幕切换、业务错误码与完整异常堆栈、自动回退重试（GL 管线 / FFmpeg 解封装 / FFmpeg 软解）全过程。
  - 日志默认关闭，开启后才写入应用私有目录，本地自动轮转（单文件 2MB），不会自动上传；仅在你主动点击分享时导出为文本文件。
- **首页继续使用文件夹视图**：按 MediaStore 文件夹聚合展示，点击文件夹进入视频列表，支持搜索、列表/网格切换与右下角打开文件按钮。
- 保留 v1.3.5 / v1.3.6 的全部功能与修复。

## 安装包信息

- 文件：`NeriVideo-v1.3.7.apk`
- 版本：versionCode 22 / versionName 1.3.7
- 大小：约 62 MB
- 架构：`arm64-v8a` + `armeabi-v7a`
- 最低系统：Android 9（API 28），targetSdk 36
- 签名：APK Signature Scheme v3
- SHA-256：`4434ee1b6f92d2450560287d37d6fb5d67d94925cc19e2f067d9233386f36199`

## 开源标注与协议

GPL-3.0。音效 DSP 原样复用自 [cwuom/NeriPlayer](https://github.com/cwuom/NeriPlayer)（GPL-3.0），解码能力依赖 [anilbeesetti/nextplayer](https://github.com/anilbeesetti/nextplayer) 的 NextLib（GPL-3.0）与 AndroidX Media3（Apache-2.0）。详见仓库 `LICENSE` 与 `NOTICE.md`。