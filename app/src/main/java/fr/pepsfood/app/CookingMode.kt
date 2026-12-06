package fr.pepsfood.app

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import kotlinx.coroutines.delay
import org.json.JSONObject

@Composable
internal fun CookingMode(recipe: JSONObject) {
    var open by remember(recipe.getString("id")) { mutableStateOf(false) }
    OutlinedButton({ open = !open }) {
        Text(if (open) "Quitter le mode cuisine" else "Mode cuisine")
    }
    if (!open) return
    val c = LocalContext.current
    val steps = recipe.getJSONArray("steps")
    var index by remember { mutableIntStateOf(0) }
    var until by remember { mutableLongStateOf(0L) }
    var remaining by remember { mutableLongStateOf(0L) }
    val speech = remember { mutableStateOf<TextToSpeech?>(null) }
    var ready by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        lateinit var tts: TextToSpeech
        tts =
            TextToSpeech(c) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val voice =
                        tts.voices?.firstOrNull {
                            !it.isNetworkConnectionRequired &&
                                it.locale.language == Locale.FRENCH.language
                        }
                    if (voice != null) {
                        tts.voice = voice
                        ready = true
                    }
                }
            }
        speech.value = tts
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    LaunchedEffect(until) {
        while (until > 0) {
            remaining = ((until - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)
            if (remaining == 0L) break
            delay(300)
        }
    }
    Text("Étape ${index+1} sur ${steps.length()}", style = MaterialTheme.typography.titleLarge)
    Text(steps.getString(index))
    if (ready)
        TextButton({
            speech.value?.speak(steps.getString(index), TextToSpeech.QUEUE_FLUSH, null, "step")
        }) {
            Text("Lire l’étape")
        }
    if (index > 0) TextButton({ index-- }) { Text("Étape précédente") }
    if (index < steps.length() - 1) Button({ index++ }) { Text("Étape suivante") }
    val minutes = field("Minuteur en minutes", "5")
    OutlinedButton(
        { until = SystemClock.elapsedRealtime() + minutes.value.toLong() * 60000 },
        enabled = minutes.value.toIntOrNull() in 1..1440,
    ) {
        Text("Démarrer le minuteur")
    }
    if (until > 0)
        Text(
            if (remaining == 0L) "Minuteur terminé."
            else "%d min %02d s".format(remaining / 60, remaining % 60)
        )
}
