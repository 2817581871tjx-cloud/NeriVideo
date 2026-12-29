package moe.ouom.nerivideo.player;

import androidx.media3.common.Effect;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.List;

/** Java 侧小工具：Kotlin 无法给 ExoPlayer.setVideoEffects 传 null，这里用来真正卸掉 GL 效果链 */
final class EffectCompat {
    private EffectCompat() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void clearVideoEffects(ExoPlayer player) {
        player.setVideoEffects((List<Effect>) (List) null);
    }
}
