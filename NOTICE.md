# 第三方组件与开源致谢

## 一、NeriPlayer 开源标注（重要）

**NeriVideo（音理视频）的音效与倍速系统基于 cwuom 的开源项目 NeriPlayer（音理音理！）构建，在此明确标注并致谢。**

- **来源项目**：NeriPlayer（音理音理！）
- **原作者**：cwuom
- **项目地址**：https://github.com/cwuom/NeriPlayer
- **许可证**：GNU General Public License v3.0（GPL-3.0）
- **本项目复用内容**：原生 104 参数 C++ DSP 音效引擎（`lib_neri.so`）、音效参数模型与内置预设、JNI 桥、`AudioEffectsAudioSink` 音频 Sink、倍速/变调处理逻辑、EQ 曲线交互与部分 Compose 视觉风格。
- **对应源码位置**：
  - `app/src/main/cpp/dsp/`（NeriPlayer 原生 C++ DSP 引擎）
  - `app/src/main/java/moe/ouom/neriplayer/`（NeriPlayer 派生 Java/Kotlin 代码）
  - `app/src/main/java/moe/ouom/nerivideo/effects/`（接入视频播放器的音效封装）
- **修改说明**：本项目在 NeriPlayer 音效与倍速模块外接入了 AndroidX Media3 视频播放管线，并新增多声道下混 2.0、音画延迟、HDR 色彩校准、PGS/Sup 字幕、视频信息浮层等视频播放能力；修改后的 NeriPlayer 衍生代码同样按 GPL-3.0 分发。
- **声明**：本项目与 NeriPlayer 原作者无隶属关系，仅为基于其开源代码的独立第三方衍生项目。再分发或修改后发布时，请保留本标注、完整源代码及 GPL-3.0 许可证。

## 二、全部第三方组件

| 组件 | 作者 / 仓库 | 许可 | 使用方式 |
| --- | --- | --- | --- |
| NeriPlayer（音理音理！） | cwuom · https://github.com/cwuom/NeriPlayer | GPL-3.0 | 复用其原生 C++ DSP 音效引擎、JNI 桥、音频 Sink、音效参数模型/预设/编解码与部分 Compose 视觉风格（相关源码位于 `moe/ouom/neriplayer/` 与 `app/src/main/cpp/dsp/`） |
| NextLib / Next Player | anilbeesetti · https://github.com/anilbeesetti/nextplayer | GPL-3.0 | 通过 `io.github.anilbeesetti:nextlib-media3ext` 提供 FFmpeg 软解、字幕抽取与 Android Media3 扩展能力 |
| AndroidX Media3 (ExoPlayer) | Android Open Source Project | Apache-2.0 | 视频/音频播放引擎、字幕解析、OpenGL 视频效果管线 |
| FFmpeg | FFmpeg Team | LGPL/GPL（随 NextLib 分发） | 通过 NextLib 提供音视频软解与封装解析 |

本项目整体遵循 **GNU General Public License v3.0** 开源，完整条款见 [LICENSE](LICENSE)。
由于复用了 GPL-3.0 的 NeriPlayer 源码与 GPL-3.0 的 NextLib，本项目必须以 GPL-3.0 兼容方式分发；再分发或修改后发布时请保留本说明与许可证。

> 说明：本项目为第三方独立客户端，与 NeriPlayer、Next Player 原作者无隶属关系；项目中不包含任何受版权保护的媒体内容、DRM 绕过方案或密钥。