package dev.bulu.detour.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bulu.detour.core.Phrase
import dev.bulu.detour.core.Reason
import dev.bulu.detour.data.Pin
import kotlinx.coroutines.delay

data class GateInput(
    val appName: String,
    val icon: ImageBitmap?,
    val expired: Boolean,
    val motivation: String,
    val waitSeconds: Int,
    val opensToday: Int,
    val turnedBackToday: Int,
    val customPhrase: String,
    val extraHard: Boolean,
    val pinHash: String,
    val minutes: Int,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GateScreen(input: GateInput, onTurnBack: () -> Unit, onOpen: (Reason, Int) -> Unit, startReason: Reason? = null) {
    val cs = MaterialTheme.colorScheme
    var reason by rememberSaveable { mutableStateOf(startReason) }
    var typed by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableIntStateOf(input.minutes) }
    var left by rememberSaveable { mutableIntStateOf(input.waitSeconds) }
    LaunchedEffect(Unit) { while (left > 0 && !Still.on) { delay(1000); left-- } }

    val phrase = reason?.let { Phrase.build(input.appName, it, input.customPhrase, input.extraHard) } ?: ""
    val phraseOk = reason != null && Phrase.matches(typed, phrase)
    val pinOk = input.pinHash.isEmpty() || (pin.length >= 4 && remember(pin) { Pin.check(pin, input.pinHash) })
    val canOpen = left == 0 && phraseOk && pinOk

    Surface(Modifier.fillMaxSize(), color = cs.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = Ui.screen, vertical = 16.dp),
        ) {
            // App being opened
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (input.icon != null) Image(input.icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                else Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHigh))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (input.expired) "Time's up" else "You're opening", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Text(input.appName, style = MaterialTheme.typography.titleMedium)
                }
                Text("detour", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }

            Spacer(Modifier.height(36.dp))
            Breath(active = left > 0, done = left == 0)
            Spacer(Modifier.height(28.dp))
            Text(input.motivation, style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 36.sp), color = cs.onBackground)
            Spacer(Modifier.height(14.dp))
            Text(
                buildAnnotatedString {
                    append("Today: ")
                    withStyle(SpanStyle(color = cs.primary, fontWeight = FontWeight.SemiBold)) { append("${input.turnedBackToday} turned back") }
                    append("  ·  ${input.opensToday} opened")
                },
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onTurnBack,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(Ui.controlRadius),
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
            ) { Text("Not now — take me back", style = MaterialTheme.typography.titleMedium) }

            Spacer(Modifier.height(32.dp))
            Text("Still need it?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Pick why. The sentence you type depends on it.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Reason.entries.forEach { r ->
                    FilterChip(selected = reason == r, onClick = { if (reason != r) { reason = r; typed = "" } }, label = { Text(r.chip) })
                }
            }

            AnimatedVisibility(reason == Reason.BORED, enter = fadeIn() + expandVertically()) {
                Surface(Modifier.padding(top = 14.dp).fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.tertiaryContainer) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Bored is a signal, not an emergency.", style = MaterialTheme.typography.titleSmall, color = cs.onTertiaryContainer)
                        Spacer(Modifier.height(4.dp))
                        Text("Two minutes of something else usually beats it: water, a short walk, a text to a friend, ten pages of a book.",
                            style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer)
                    }
                }
            }

            AnimatedVisibility(reason != null, enter = fadeIn() + expandVertically()) {
                Column(Modifier.padding(top = 18.dp)) {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(Ui.cardRadius), color = cs.surfaceContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Type this, word by word", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            PhraseProgress(phrase, typed)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { if (Phrase.acceptEdit(typed, it)) typed = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Start typing…") },
                        shape = RoundedCornerShape(Ui.controlRadius),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Text,
                        ),
                        supportingText = { Text("Pasting and word suggestions don't count — type it yourself.") },
                    )
                    if (input.pinHash.isNotEmpty()) {
                        OutlinedTextField(
                            value = pin, onValueChange = { v -> pin = v.filter { it.isDigit() }.take(12) },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("PIN") },
                            shape = RoundedCornerShape(Ui.controlRadius), singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = pin.length >= 4 && !pinOk,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("For how long?", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10, 15).forEach { m ->
                            FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m min") })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { reason?.let { onOpen(it, minutes) } },
                        enabled = canOpen,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(Ui.controlRadius),
                    ) {
                        Text(
                            when {
                                left > 0 -> "Open ${input.appName} in ${left}s"
                                !phraseOk -> "Finish the sentence to open"
                                !pinOk -> "Enter your PIN"
                                else -> "Open ${input.appName} for $minutes min"
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The sentence with finished words in mint and the current word underlined. */
@Composable
private fun PhraseProgress(phrase: String, typed: String) {
    val cs = MaterialTheme.colorScheme
    val words = phrase.split(' ').filter { it.isNotBlank() }
    val typedWords = Phrase.normalize(typed).split(' ').filter { it.isNotEmpty() }
    var done = 0
    while (done < words.size && done < typedWords.size && Phrase.normalize(words[done]) == typedWords[done]) done++
    // The last typed word only counts as done when followed by a space or when it is the final word.
    if (done == typedWords.size && done > 0 && !typed.endsWith(" ") && done < words.size) done--
    Text(
        buildAnnotatedString {
            words.forEachIndexed { i, w ->
                val style = when {
                    i < done -> SpanStyle(color = cs.primary)
                    i == done -> SpanStyle(color = cs.onSurface, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold)
                    else -> SpanStyle(color = cs.onSurfaceVariant)
                }
                withStyle(style) { append(w) }
                if (i < words.lastIndex) append(' ')
            }
        },
        style = TextStyle(fontSize = 19.sp, lineHeight = 28.sp),
    )
}

/** Breathing ring: grows and shrinks while you wait, settles when the wait is over. */
@Composable
private fun Breath(active: Boolean, done: Boolean) {
    val cs = MaterialTheme.colorScheme
    val scale = if (Still.on) 0.85f else {
        val t = rememberInfiniteTransition(label = "breath")
        val s by t.animateFloat(0.62f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
        if (active) s else 0.8f
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(56.dp)) {
            val r = size.minDimension / 2
            drawCircle(cs.primary.copy(alpha = 0.16f), radius = r * scale)
            drawCircle(cs.primary, radius = r * scale, style = Stroke(width = 2.dp.toPx()))
            drawCircle(cs.primary, radius = r * 0.16f)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            if (done) "Breathe. You decide." else "Breathe in as it grows, out as it shrinks.",
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
        )
    }
}

@Composable
fun CircleDot(modifier: Modifier = Modifier) = Box(modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
