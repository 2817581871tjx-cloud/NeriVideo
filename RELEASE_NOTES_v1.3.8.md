# 音理视频 v1.3.8

## 修复
- 修复 Dolby Vision / HDR MKV 播放到一定进度后无法续播的问题（Media3 `MatroskaExtractor` 报 `No valid varint length mask found`）：
  - 续播定位失败时自动回退 10 秒重试；
  - 仍失败则清除该视频失效的续播进度，改用系统解封装从头播放。
- 修复 HDR / Dolby Vision 片源自动降级时反复尝试 FFmpeg 解封装的问题（NextLib 明确不支持 HDR 元数据提取），HDR 片源改为仅走系统解封装 + FFmpeg 软解兜底。
- 修复错误页「重试」按钮在 HDR 片源上强制走 FFmpeg 解封装导致再次失败的问题，改为恢复自动解码模式并从头重开。

## 说明
- 版本：1.3.8（versionCode 23）
- 保留 v1.3.7 的诊断日志功能；如仍有问题，可在首页「设置 → 诊断日志」开启后复现并分享日志。
