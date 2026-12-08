package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Android TokiLongPressLabel: a long-press tooltip carrying the control's
 * label (M3 PlainTooltip). Desktop has no long-press idiom — the equivalent
 * is a hover tooltip (TooltipArea, 500ms delay), same text and role; the
 * page-name labels (Home / Library) keep their Fredoka SemiBold via
 * [labelFontFamily]/[labelFontWeight], exactly as Android passes them.
 * Recorded as a platform difference in 0141 NOTES.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TokiLongPressLabel(
    label: String,
    modifier: Modifier = Modifier,
    labelFontFamily: FontFamily? = null,
    labelFontWeight: FontWeight? = null,
    content: @Composable () -> Unit,
) {
    TooltipArea(
        tooltip = {
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                TokiText(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = labelFontFamily,
                    fontWeight = labelFontWeight,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
        modifier = modifier,
        delayMillis = 500,
        content = content,
    )
}
