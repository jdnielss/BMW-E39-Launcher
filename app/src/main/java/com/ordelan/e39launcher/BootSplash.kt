package com.ordelan.e39launcher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Plays the boot animation once per app process, not on every return to the home screen. */
object BootState {
    var shown = false
}

/**
 * Plays the startup chime on the media stream: head units often mute or hide the system/notification streams,
 * while the media stream is the one the radio and music use. No audio focus is requested, so playback is not paused.
 */
fun playChime(context: Context): MediaPlayer? = runCatching {
    val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    MediaPlayer.create(context, R.raw.boot_chime, attrs, AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
        setVolume(1f, 1f)
        setOnCompletionListener { it.release() }
        start()
    }
}.getOrNull()

/** About 1.9 s: stripes slide in, the M appears, the name and an M-colored line draw in, then it fades out. Tap skips. */
@Composable
fun BootSplash(sound: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(sound) {
        val player = if (sound) playChime(context) else null
        onDispose { player?.release() } // also cuts the sound when the splash is skipped
    }
    val stripes = remember { List(3) { Animatable(0f) } }
    val letter = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        coroutineScope {
            stripes.forEachIndexed { i, a -> launch { delay(i * 130L); a.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) } }
            launch { delay(480); letter.animateTo(1f, tween(300)) }
            launch { delay(850); text.animateTo(1f, tween(450)) }
        }
        delay(450)
        out.animateTo(0f, tween(250))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black).graphicsLayer { alpha = out.value }
            .pointerInput(Unit) { detectTapGestures { onDone() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            MLogo(Modifier.height(96.dp).width(272.dp), stripes.map { it.value }, letter.value)
            Spacer(Modifier.height(28.dp))
            Text(
                "E39 MOTORSPORT", color = Color.White.copy(alpha = text.value), fontSize = 22.sp,
                fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, letterSpacing = 6.sp,
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.width((272 * text.value).dp).height(3.dp)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF2A65AD), Color(0xFF163B74), Color(0xFFD03D2A)))),
            )
        }
    }
}
