package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.library.SortChoice
import com.techpalle.rythm.ui.library.SortDraft
import com.techpalle.rythm.ui.library.SortStageEvent
import com.techpalle.rythm.ui.library.StagedSort
import com.techpalle.rythm.ui.motion.MotionLogic
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/** One option shown in [StagedSortSheet]. */
data class SortSheetOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * The single sort surface used by Library (all tabs incl. Folders), Playlists,
 * Playlist songs, Favourites, Search and any other sort popup.
 *
 * Choosing a key or a direction only stages it. Apply commits the staged
 * [SortChoice] (which the host persists) and dismisses; Cancel, system back,
 * scrim tap and swipe-down all discard it. The draft starts from the applied
 * choice every time the sheet opens and survives rotation via rememberSaveable.
 * Container colour is the song-options token through [StitchBottomSheet].
 */
@Composable
fun StagedSortSheet(
    title: String,
    countText: String,
    options: List<SortSheetOption>,
    applied: SortChoice,
    onApply: (SortChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    // Savable primitives guarantee the staged choice survives rotation/process
    // death; a plain data-class draft would be dropped by rememberSaveable.
    var stagedKey by rememberSaveable(applied.key) { mutableStateOf(applied.key) }
    var stagedAscending by rememberSaveable(applied.ascending) { mutableStateOf(applied.ascending) }
    val draft = SortDraft(applied, SortChoice(stagedKey, stagedAscending))
    val palette = screenPalette()
    val noRippleInteraction = remember { MutableInteractionSource() }

    StitchBottomSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = StitchType.screenTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = countText,
                style = StitchType.body,
                color = palette.secondaryText,
                maxLines = 1,
            )
        }
        Spacer(Modifier.size(width = 0.dp, height = 16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SortActionPill(
                label = stringResource(R.string.ascending),
                filled = draft.staged.ascending,
                onClick = { stagedAscending = true },
                modifier = Modifier.weight(1f),
            )
            SortActionPill(
                label = stringResource(R.string.descending),
                filled = !draft.staged.ascending,
                onClick = { stagedAscending = false },
                modifier = Modifier.weight(1f),
            )
        }

        // Clear section gap: the selected/pressed overlay can never touch the order pills.
        Spacer(Modifier.size(width = 0.dp, height = 20.dp))

        options.forEach { option ->
            val selected = option.key == draft.staged.key
            val stateLabel = stringResource(
                if (selected) R.string.sort_selected else R.string.sort_not_selected,
            )
            // The row keeps its >= 48 dp touch height; only the visual overlay is inset and
            // clipped to a 40 dp slab, so neighbouring highlights can never intersect.
            // No ripple: selection is indicated by the staged background/accent state.
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MotionLogic.MIN_ROW_HEIGHT_DP.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = noRippleInteraction,
                        indication = null,
                        onClick = { stagedKey = option.key },
                    )
                    .padding(vertical = MotionLogic.OVERLAY_INSET_DP.dp)
                    .semantics { stateDescription = stateLabel },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(MotionLogic.OVERLAY_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.surfaceHigh else palette.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (selected) palette.accent else palette.secondaryText,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = option.label,
                        style = StitchType.body,
                        color = if (selected) palette.accent else palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.size(width = 0.dp, height = 16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SortActionPill(
                label = stringResource(R.string.cancel),
                filled = false,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            SortActionPill(
                label = stringResource(R.string.apply),
                filled = true,
                onClick = {
                    onApply(StagedSort.commit(draft))
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SortActionPill(
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(if (filled) palette.accent else palette.surfaceHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = StitchType.label,
            color = if (filled) palette.onAccent else palette.primaryText,
            maxLines = 1,
        )
    }
}
