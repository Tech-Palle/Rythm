package com.techpalle.rythm.ui.player

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled

/**
 * Renders one realistic hardware skin. Used by both the full Now Playing pages and the
 * Settings preview cards so the preview always matches the shipped screen. Layouts adapt
 * to portrait and landscape from the incoming size and insets.
 */
@Composable
internal fun RealisticSkinPlayer(
    skin: PlayerSkin,
    track: SkinTrackInfo,
    positionMs: State<Long>,
    actions: SkinCallbacks,
    swipe: SkinSwipe? = null,
    isLandscape: Boolean = false,
    insets: SkinInsets = SkinInsets(),
    showcase: Boolean = false,
    onHeroTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val animations = rememberAnimationsEnabled()
    val effectiveLandscape = if (showcase) skin.showcaseLandscape else isLandscape
    val env = SkinEnv(
        track = track,
        positionMs = positionMs,
        actions = actions,
        swipe = swipe,
        isLandscape = effectiveLandscape,
        insets = if (showcase) SkinInsets() else insets,
        animations = animations,
        showcase = showcase,
        onHeroTap = onHeroTap,
    )
    BoxWithConstraints(modifier) {
        val compact = !effectiveLandscape && maxHeight < 600.dp
        val content = Modifier.fillMaxSize()
        when (skin) {
            PlayerSkin.CASSETTE -> CassetteSkin(env, compact, content)
            PlayerSkin.WALKMAN -> WalkmanSkin(env, compact, content)
            PlayerSkin.BOOMBOX -> BoomboxSkin(env, compact, content)
            PlayerSkin.DISC -> DiscSkin(env, compact, content)
            PlayerSkin.REEL -> ReelSkin(env, compact, content)
            PlayerSkin.RADIO -> RadioSkin(env, compact, content)
            PlayerSkin.AMPLIFIER -> AmplifierSkin(env, compact, content)
            PlayerSkin.JUKEBOX -> JukeboxSkin(env, compact, content)
            PlayerSkin.CLICK_WHEEL -> ClickWheelSkin(env, compact, content)
            PlayerSkin.PHOSPHOR -> PhosphorSkin(env, compact, content)
            else -> Unit
        }
    }
}
