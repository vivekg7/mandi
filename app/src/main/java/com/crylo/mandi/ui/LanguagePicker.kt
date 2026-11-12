package com.crylo.mandi.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Languages
import com.crylo.mandi.data.AppLanguage
import com.crylo.mandi.ui.widget.MandiWidget

/**
 * Top-bar button for the interface language. It is an icon rather than a word because the
 * person who needs it most is the one who can't read the language the app is showing.
 */
@Composable
fun LanguageButton() {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_translate), stringResource(R.string.language_title))
    }
    if (open) LanguageDialog(onDismiss = { open = false })
}

/** Picking a row applies it at once, so there is no OK button, only a way out. */
@Composable
private fun LanguageDialog(onDismiss: () -> Unit) {
    val activity = LocalActivity.current ?: return
    val current = remember { AppLanguage.current(activity) }
    val choices = listOf(null to stringResource(R.string.language_system)) + Languages.all.map { it.tag to it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_title)) },
        text = {
            // Ten languages don't fit a phone screen at large text sizes; the last ones were cut off.
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                choices.forEach { (tag, name) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = tag == current, role = Role.RadioButton) {
                                onDismiss()
                                AppLanguage.set(activity, tag)
                                // Recreating the activity doesn't reach the home-screen widget.
                                MandiWidget.requestRefresh(activity)
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = tag == current, onClick = null)
                        HSpace(16)
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
