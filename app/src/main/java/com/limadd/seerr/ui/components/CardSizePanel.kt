package com.limadd.seerr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import kotlin.math.roundToInt

/** A slider with one step for each [CardSize]. The grid below it changes along. */
@Composable
fun CardSizePanel(
    cardSize: CardSize,
    onCardSizeChange: (CardSize) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Card size",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                )
                Text(
                    text = cardSize.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryDark
                )
            }
            Slider(
                value = cardSize.ordinal.toFloat(),
                onValueChange = { value ->
                    val chosen = CardSize.entries[value.roundToInt()]
                    if (chosen != cardSize) onCardSizeChange(chosen)
                },
                valueRange = 0f..CardSize.entries.lastIndex.toFloat(),
                steps = CardSize.entries.size - 2, // Between the two ends
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryTeal,
                    activeTrackColor = PrimaryTeal,
                    inactiveTrackColor = DarkSurfaceVariant,
                    inactiveTickColor = TextSecondaryDark
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Card size"
                    stateDescription = cardSize.label
                }
            )
        }
    }
}

@Preview
@Composable
private fun CardSizePanelPreview() {
    SeerrTheme { CardSizePanel(cardSize = CardSize.MEDIUM, onCardSizeChange = {}) }
}
