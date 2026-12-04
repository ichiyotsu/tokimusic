package com.tokimusic.app.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Icon-only control: long press shows [label], which is also the content description.
 * [labelFontFamily]/[labelFontWeight]（本轮 0133 第 3 项）：标签文字的
 * 专用字体——底部胶囊的页名标签（Home / Library）传 Fredoka SemiBold，
 * 其余调用处不传、维持默认。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokiLongPressLabel(
    label: String,
    modifier: Modifier = Modifier,
    labelFontFamily: FontFamily? = null,
    labelFontWeight: FontWeight? = null,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { TokiText(label, fontFamily = labelFontFamily, fontWeight = labelFontWeight) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        content()
    }
}
