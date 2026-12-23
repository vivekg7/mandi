package com.crylo.mandi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Load
import com.crylo.mandi.core.LoadUnit
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceRow

/**
 * What the user's load would fetch at this market. The quantity stays filled in on the next
 * price opened ([MandiViewModel.loadQuantity]), so two markets can be compared for one load.
 */
@Composable
fun LoadCard(vm: MandiViewModel, row: PriceRow) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.load_title), style = MaterialTheme.typography.labelLarge)
            // The box above the chips, not beside them: the unit names are long in some
            // languages, and the chips wrap at large text sizes.
            OutlinedTextField(
                value = vm.loadQuantity,
                onValueChange = { vm.loadQuantity = Load.typedQuantity(it) },
                label = { Text(stringResource(R.string.load_quantity)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitChip(vm, LoadUnit.QUINTAL, R.string.load_unit_quintal)
                UnitChip(vm, LoadUnit.KG, R.string.load_unit_kg)
            }
            Load.value(vm.loadQuantity, vm.loadUnit, row)?.let { value ->
                Column {
                    Text(
                        Money.rupees(value.modal),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(R.string.load_at_modal), style = MaterialTheme.typography.bodyMedium)
                    if (value.low < value.high) {
                        Text(
                            stringResource(R.string.load_range, Money.rupees(value.low), Money.rupees(value.high)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        stringResource(R.string.load_note),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitChip(vm: MandiViewModel, unit: LoadUnit, label: Int) {
    FilterChip(selected = vm.loadUnit == unit, onClick = { vm.loadUnit = unit }, label = { Text(stringResource(label)) })
}
