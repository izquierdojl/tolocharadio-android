package com.izquierdojl.tolocharadio.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.components.label
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter

/** Opciones del filtro de episodios por defecto (2 + 2). */
private const val DEFAULT_EPISODE_FILTER_FIRST_ROW = 2

/** Selector del filtro de episodios por defecto (spec 0071, US3). */
@Composable
internal fun DefaultEpisodeFilterSection(
    current: EpisodeFilter,
    onChange: (EpisodeFilter) -> Unit,
) {
    val rows =
        listOf(
            EpisodeFilter.entries.take(DEFAULT_EPISODE_FILTER_FIRST_ROW),
            EpisodeFilter.entries.drop(DEFAULT_EPISODE_FILTER_FIRST_ROW),
        )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.DEFAULT_EPISODE_FILTER),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { row ->
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, filter ->
                    SegmentedButton(
                        selected = current == filter,
                        onClick = { onChange(filter) },
                        shape =
                            SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = row.size,
                            ),
                        label = { Text(filter.label()) },
                    )
                }
            }
        }
    }
}
