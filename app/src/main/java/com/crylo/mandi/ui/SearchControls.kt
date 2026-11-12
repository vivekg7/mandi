package com.crylo.mandi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.crylo.mandi.R
import com.crylo.mandi.core.SearchSort

/**
 * One chip naming the current order, opening a menu of the three. A row of three
 * chips would cost a line of its own above the results, and the order is changed far
 * less often than the state. An assist chip rather than a filter chip, because a
 * filter chip reads to a screen reader as a checkbox, and this opens a menu.
 */
@Composable
fun SortChip(sort: SearchSort, onPick: (SearchSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(sortLabel(sort))
    val description = stringResource(R.string.search_sort_description, label)
    Box(modifier) {
        AssistChip(
            onClick = { open = true },
            label = { Text(label) },
            modifier = Modifier.semantics {
                contentDescription = description
                role = Role.DropdownList
            },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_sort), null, Modifier.size(AssistChipDefaults.IconSize))
            },
            trailingIcon = {
                Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(AssistChipDefaults.IconSize))
            },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SearchSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(sortLabel(option))) },
                    onClick = {
                        open = false
                        if (option != sort) onPick(option)
                    },
                    leadingIcon = { RadioButton(selected = option == sort, onClick = null) },
                )
            }
        }
    }
}

private fun sortLabel(sort: SearchSort): Int = when (sort) {
    SearchSort.HIGHEST -> R.string.search_sort_highest
    SearchSort.LOWEST -> R.string.search_sort_lowest
    SearchSort.LATEST -> R.string.search_sort_latest
}
