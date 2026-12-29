# 第三方组件与致谢

NeriVideo（音理视频）基于以下开源项目构建，感谢原作者与社区：

| 组件 | 作者 / 仓库 | 许可 | 使用方式 |
| --- | --- | --- | --- |
| NeriPlayer（音理音理！） | cwuom · https://github.com/cwuom/NeriPlayer | GPL-3.0 | 复用其原生 C++ DSP 音效引擎、JNI 桥、音频 Sink、音效参数模型/预设/编解码与部分 Compose 视觉风格（相关源码位于 `moe/ouom/neriplayer/` 与 `app/src/main/cpp/dsp/`） |
| NextLib / Next Player | anilbeesetti · https://github.com/anilbeesetti/nextplayer | GPL-3.0 | 通过 `io.github.anilbeesetti:nextlib-media3ext` 提供 FFmpeg 软解、字幕抽取与 Android Media3 扩展能力 |
| AndroidX Media3 (ExoPlayer) | Android Open Source Project | Apache-2.0 | 视频/音频播放引擎、字幕解析、OpenGL 视频效果管线 |
| FFmpeg | FFmpeg Team | LGPL/GPL（随 NextLib 分发） | 通过 NextLib 提供音视频软解与封装解析 |

本项目整体遵循 **GNU General Public License v3.0** 开源，完整条款见 [LICENSE](LICENSE)。
由于复用了 GPL-3.0 的 NeriPlayer 源码与 GPL-3.0 的 NextLib，本项目必须以 GPL-3.0 兼容方式分发；再分发或修改后发布时请保留本说明与许可证。

> 说明：本项目为第三方独立客户端，与 NeriPlayer、Next Player 原作者无隶属关系；项目中不包含任何受版权保护的媒体内容、DRM 绕过方案或密钥。
