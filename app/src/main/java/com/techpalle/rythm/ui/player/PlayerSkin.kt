package com.techpalle.rythm.ui.player

import androidx.annotation.StringRes
import com.techpalle.rythm.R

/**
 * The Now Playing skins shown in Settings -> Player style. The first four are the shipped
 * skins (Vinyl, Classic, Full Bleed, Cinema); the ten after them are realistic hardware
 * skins rendered by `SkinPlayer.kt` and the `SkinHardwareA/B.kt` pages.
 */
enum class PlayerSkin(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    @StringRes val formatRes: Int,
    val isDefault: Boolean = false,
    val isRealistic: Boolean = false,
    /** When true, tapping the device opens the wide hardware layout (landscape). */
    val showcaseLandscape: Boolean = false,
) {
    VINYL(R.string.skin_vinyl_title, R.string.skin_vinyl_desc, R.string.skin_format_vinyl),
    CLASSIC(R.string.skin_classic_title, R.string.skin_classic_desc, R.string.skin_format_lossless),
    FULL_BLEED(R.string.skin_full_bleed_title, R.string.skin_full_bleed_desc, R.string.skin_format_lossless, isDefault = true),
    CINEMA(R.string.skin_cinema_title, R.string.skin_cinema_desc, R.string.skin_format_cinema),

    CASSETTE(R.string.skin_cassette_title, R.string.skin_cassette_desc, R.string.skin_format_cassette, isRealistic = true, showcaseLandscape = true),
    WALKMAN(R.string.skin_walkman_title, R.string.skin_walkman_desc, R.string.skin_format_walkman, isRealistic = true),
    BOOMBOX(R.string.skin_boombox_title, R.string.skin_boombox_desc, R.string.skin_format_boombox, isRealistic = true),
    DISC(R.string.skin_disc_title, R.string.skin_disc_desc, R.string.skin_format_disc, isRealistic = true),
    REEL(R.string.skin_reel_title, R.string.skin_reel_desc, R.string.skin_format_reel, isRealistic = true, showcaseLandscape = true),
    RADIO(R.string.skin_radio_title, R.string.skin_radio_desc, R.string.skin_format_radio, isRealistic = true),
    AMPLIFIER(R.string.skin_amplifier_title, R.string.skin_amplifier_desc, R.string.skin_format_amplifier, isRealistic = true, showcaseLandscape = true),
    JUKEBOX(R.string.skin_jukebox_title, R.string.skin_jukebox_desc, R.string.skin_format_jukebox, isRealistic = true),
    CLICK_WHEEL(R.string.skin_click_wheel_title, R.string.skin_click_wheel_desc, R.string.skin_format_click_wheel, isRealistic = true),
    PHOSPHOR(R.string.skin_phosphor_title, R.string.skin_phosphor_desc, R.string.skin_format_phosphor, isRealistic = true, showcaseLandscape = true),
}

/** Resolves a stored skin name; unknown or empty values fall back to Full Bleed. */
fun playerSkinFor(name: String): PlayerSkin =
    runCatching { PlayerSkin.valueOf(name) }.getOrDefault(PlayerSkin.FULL_BLEED)
