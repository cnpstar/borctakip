package com.example.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Material 3 Canonical List-Detail layout container for Expanded screens (tablets, foldables, ChromeOS).
 *
 * When [showTwoPane] is true and [detailPane] is non-null, renders the primary list pane (46% width)
 * alongside the active detail pane (54% width) separated by a subtle [VerticalDivider].
 * Otherwise renders [listPane] full-width.
 */
@Composable
fun AdaptiveListDetailPane(
    showTwoPane: Boolean,
    listPane: @Composable () -> Unit,
    detailPane: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (showTwoPane && detailPane != null) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("adaptive_list_detail_row"),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .testTag("adaptive_list_pane"),
            ) {
                listPane()
            }
            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
            Box(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .testTag("adaptive_detail_pane"),
            ) {
                detailPane()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            listPane()
        }
    }
}
