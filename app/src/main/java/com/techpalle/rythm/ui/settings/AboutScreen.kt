package com.techpalle.rythm.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.library.WaveformMark
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.libraryPalette

/** About page following the Stitch About design. Rows are informational placeholders. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(onBack: () -> Unit = {}) {
    val palette = libraryPalette()
    Column(Modifier.fillMaxSize().background(palette.background)) {
        AboutHeader(palette, onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .bottomOverscrollStretch()
                .padding(
                    PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 24.dp,
                        bottom = listBottomPadding(),
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            IdentityHero(palette)
            AudioEngineSection(palette)
            AboutSection(palette, stringResource(R.string.about_section_support)) {
                AboutRow(
                    palette = palette,
                    icon = Icons.Filled.History,
                    iconTint = palette.accent,
                    title = stringResource(R.string.about_whats_new),
                    description = stringResource(R.string.about_whats_new_desc),
                )
                AboutDivider(palette)
                AboutRow(
                    palette = palette,
                    icon = Icons.Filled.Code,
                    title = stringResource(R.string.about_source_code),
                    description = stringResource(R.string.about_source_code_desc),
                    trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                )
                AboutDivider(palette)
                AboutRow(
                    palette = palette,
                    icon = Icons.Filled.Star,
                    title = stringResource(R.string.about_rate),
                    description = stringResource(R.string.about_rate_desc),
                )
            }
            AboutSection(palette, stringResource(R.string.about_section_legal)) {
                AboutRow(
                    palette = palette,
                    icon = Icons.Filled.VerifiedUser,
                    title = stringResource(R.string.about_privacy),
                    description = stringResource(R.string.about_privacy_desc),
                )
                AboutDivider(palette)
                AboutRow(
                    palette = palette,
                    icon = Icons.Filled.Description,
                    title = stringResource(R.string.about_licenses),
                    description = stringResource(R.string.about_licenses_desc),
                )
            }
            Text(
                text = stringResource(R.string.about_footer),
                style = StitchType.meta.copy(color = palette.secondaryText, fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun AboutHeader(palette: LibraryPalette, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.rowHighlightFill, CircleShape)
                    .border(1.dp, palette.glassBorder, CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.about_back),
                    tint = palette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.about_title),
                color = palette.primaryText,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                modifier = Modifier.semantics { heading() },
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.glassBorder.copy(alpha = 0.6f))
    }
}

@Composable
private fun IdentityHero(palette: LibraryPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.glassFill, RoundedCornerShape(24.dp))
            .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(palette.rowHighlightFill, RoundedCornerShape(16.dp))
                .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            WaveformMark(color = palette.accent)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = palette.primaryText,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
            )
            Text(
                text = stringResource(R.string.about_tagline),
                style = StitchType.body,
                color = palette.secondaryText,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = stringResource(R.string.about_version),
            color = palette.accent,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            modifier = Modifier
                .background(palette.rowHighlightFill, CircleShape)
                .border(0.5.dp, palette.glassBorder.copy(alpha = 0.6f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioEngineSection(palette: LibraryPalette) {
    AboutSection(palette, stringResource(R.string.about_section_engine)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.about_dsp_title),
                        style = StitchType.rowTitle,
                        color = palette.primaryText,
                    )
                    Text(
                        text = stringResource(R.string.about_dsp_desc),
                        style = StitchType.body,
                        color = palette.secondaryText,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.about_sample_rate),
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
            )
        }
        AboutDivider(palette)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            stringArrayResource(R.array.about_formats).forEach { format ->
                Text(
                    text = format,
                    color = palette.primaryText,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(palette.rowHighlightFill, RoundedCornerShape(6.dp))
                        .border(0.5.dp, palette.glassBorder.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutSection(
    palette: LibraryPalette,
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = StitchType.meta.copy(
                color = palette.secondaryText,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.glassFill, RoundedCornerShape(24.dp))
                .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
        ) {
            content()
        }
    }
}

@Composable
private fun AboutDivider(palette: LibraryPalette) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = palette.glassBorder.copy(alpha = 0.4f),
    )
}

@Composable
private fun AboutRow(
    palette: LibraryPalette,
    icon: ImageVector,
    title: String,
    description: String,
    iconTint: Color = palette.secondaryText,
    trailingIcon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchType.rowTitle,
                color = palette.primaryText,
            )
            Text(
                text = description,
                style = StitchType.body,
                color = palette.secondaryText,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}
