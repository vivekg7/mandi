package com.crylo.mandi.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.crylo.mandi.R
import com.crylo.mandi.core.VoiceQuery
import com.crylo.mandi.data.AppLanguage

/**
 * Mic button for the search field: says the crop's name instead of typing it, which is slow
 * on a phone keyboard and hard in a script one doesn't type in.
 *
 * It hands over to the system recogniser (Google's, on most phones) rather than recording
 * itself. That runs in its own process under its own microphone permission, so the app needs
 * no RECORD_AUDIO permission, and no audio ever passes through it: only the text comes back. Phones with no recogniser
 * (some without Google apps) show no button, rather than one that does nothing.
 */
@Composable
fun VoiceSearchButton(vm: MandiViewModel) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val prompt = stringResource(R.string.search_voice_prompt)
    // A language change recreates the activity, so this is built again in the new language.
    val intent = remember(context, prompt) { recogniserIntent(context, prompt) }
    // Needs the <queries> entry in the manifest: from Android 11 the package manager hides
    // other apps' activities unless the app declares what it looks for.
    val available = remember(intent) { intent.resolveActivity(context.packageManager) != null }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        // Whatever is loaded now: the commodity list search fetched on opening, which names
        // every crop, or without it the loaded states (often only the home state before the
        // first search, which still holds the common crops). With no match the first guess
        // is still used, cleaned.
        val query = VoiceQuery.best(heard, vm.knownCommodities()) ?: return@rememberLauncherForActivityResult
        vm.updateQuery(query)
        // The keyboard would cover half of the results that were just asked for.
        focus.clearFocus()
    }
    if (!available) return
    IconButton(onClick = {
        try {
            launcher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            // Disabled between showing the button and tapping it. Typing still works.
        }
    }) {
        Icon(painterResource(R.drawable.ic_mic), stringResource(R.string.search_voice))
    }
}

/**
 * Recognition follows the language picked in the app, so someone who chose Hindi on an
 * English phone is heard as Hindi. With none picked it follows the phone's own language, not
 * the interface's: a phone set to Marathi shows the app in English until it is translated,
 * but its owner still speaks Marathi.
 */
private fun recogniserIntent(context: Context, prompt: String): Intent {
    val language = AppLanguage.current(context) ?: Resources.getSystem().configuration.locales[0].toLanguageTag()
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        // The web search model is tuned for short queries rather than dictated sentences.
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, VoiceQuery.recognitionTag(language))
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_GUESSES)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
}

// Enough for the right crop to turn up among the recogniser's guesses; it rarely gives more.
private const val MAX_GUESSES = 5
