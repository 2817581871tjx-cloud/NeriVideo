cmake_minimum_required(VERSION 3.22.1)

project(neri_dsp LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
set(CMAKE_C_VISIBILITY_PRESET hidden)
set(CMAKE_CXX_VISIBILITY_PRESET hidden)
set(CMAKE_VISIBILITY_INLINES_HIDDEN ON)

# NeriPlayer 原生 DSP 引擎（modules/native/src/main/cpp/dsp）原样复用：
# 104 个 float 参数的完整音效链，JNI 类名保持 moe.ouom.neriplayer.core.player.audio.effects.AudioEffectsNativeBridge
add_library(neri_dsp SHARED
    dsp/neri_dsp_primitives.cpp
    dsp/neri_dsp_filter_stages.cpp
    dsp/neri_dsp_space_stages.cpp
    dsp/neri_dsp_dynamics_stages.cpp
    dsp/neri_dsp_engine.cpp
    dsp/neri_dsp_chain_nodes.cpp
    dsp/neri_dsp_chain_tone.cpp
    dsp/neri_dsp_chain_space.cpp
    dsp/neri_dsp_chain_stereo.cpp
    dsp/neri_dsp_chain.cpp
    dsp/neri_dsp_jni.cpp
)

target_compile_features(neri_dsp PRIVATE cxx_std_17)
target_compile_options(neri_dsp PRIVATE -Wall -Wextra -Werror -ffunction-sections -fdata-sections -Oz)
target_include_directories(neri_dsp PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(neri_dsp PRIVATE log)
set_target_properties(neri_dsp PROPERTIES OUTPUT_NAME "_neri")
target_link_options(neri_dsp PRIVATE -Wl,-z,max-page-size=16384 "$<$<NOT:$<CONFIG:Debug>>:-Wl,--gc-sections>")
