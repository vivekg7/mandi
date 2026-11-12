package com.crylo.mandi.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.MspKind
import com.crylo.mandi.core.Msp
import com.crylo.mandi.core.PriceRow

/**
 * The Minimum Support Price for this report, as a fair-price baseline, and a note when
 * the modal price is below it. Nothing at all for crops without an MSP.
 *
 * The below-MSP note is a tonal label with words, not red text: a mandi price under the
 * MSP is common and worth knowing, not an error, and the words carry it without colour.
 */
@Composable
fun MspNote(row: PriceRow, modifier: Modifier = Modifier) {
    val key = row.key
    val msp = Msp.lookup(key.commodity, key.variety, key.grade, row.arrival) ?: return
    Column(modifier) {
        Text(
            stringResource(R.string.msp_line, msp.season, Money.quintal(msp.perQuintal.toDouble())),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        msp.kind?.let { kind ->
            val label = stringResource(kindLabel(kind))
            Text(
                if (msp.assumed) stringResource(R.string.msp_lower_rate, label) else label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        msp.shortfall(row.modal)?.let { gap ->
            Surface(
                modifier = Modifier.padding(top = 6.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    stringResource(R.string.msp_below, Money.quintal(gap.toDouble())),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private fun kindLabel(kind: MspKind): Int = when (kind) {
    MspKind.PADDY_COMMON -> R.string.msp_paddy_common
    MspKind.PADDY_GRADE_A -> R.string.msp_paddy_grade_a
    MspKind.JOWAR_HYBRID -> R.string.msp_jowar_hybrid
    MspKind.JOWAR_MALDANDI -> R.string.msp_jowar_maldandi
    MspKind.COTTON_MEDIUM_STAPLE -> R.string.msp_cotton_medium
    MspKind.COTTON_LONG_STAPLE -> R.string.msp_cotton_long
}
