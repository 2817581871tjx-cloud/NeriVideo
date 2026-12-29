package moe.ouom.nerivideo.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ConvolutionFunction1D
import androidx.media3.effect.SeparableConvolution

/**
 * v1.1.7：GL 管线内可热更新的锐化（Unsharp Mask）效果。
 *
 * 使用 Media3 自带的 SeparableConvolution（横 + 纵两次 3-tap 卷积），核为 [-k, 1+2k, -k]，
 * 等价于对原图叠加一份反锐化量；strength=0 时为恒等核 [0, 1, 0]。
 * 只修改内部的 strength/kernel 引用，不更换效果对象、不调用 player.setVideoEffects()，
 * 因此可以在播放中实时拖动「清晰度/锐化」滑块而不会触发 Media3 1.11 的输入流重注册死锁。
 */
@OptIn(UnstableApi::class)
class SharpenEffect(initialStrength: Float = DEFAULT_STRENGTH) : SeparableConvolution() {

    @Volatile
    private var strength: Float = initialStrength.coerceIn(0f, 1f)

    @Volatile
    private var kernel: Kernel = Kernel(strength.coerceIn(0f, 1f) * MAX_K)

    fun update(newStrength: Float) {
        val clamped = newStrength.coerceIn(0f, 1f)
        if (kotlin.math.abs(clamped - strength) < 0.005f) return
        strength = clamped
        kernel = Kernel(clamped * MAX_K)
    }

    // 始终不声明 no-op：效果对象一旦挂载就留在链中，强度为 0 时卷积核是恒等核 [0,1,0]，
    // 这样播放中把锐化从 0 调高可以立即生效（无需重开片源）。
    override fun isNoOp(width: Int, height: Int): Boolean = false

    override fun getConvolution(presentationTimeUs: Long): ConvolutionFunction1D = kernel

    private class Kernel(val k: Float) : ConvolutionFunction1D {
        override fun domainStart(): Float = -1.5f
        override fun domainEnd(): Float = 1.5f
        override fun value(x: Float): Float = when {
            kotlin.math.abs(x) < 0.5f -> 1f + 2f * k
            kotlin.math.abs(x) < 1.5f -> -k
            else -> 0f
        }
        override fun equals(other: Any?): Boolean = other is Kernel && other.k == k
        override fun hashCode(): Int = k.hashCode()
    }

    companion object {
        const val DEFAULT_STRENGTH = 0.30f
        private const val MAX_K = 0.22f
    }
}
