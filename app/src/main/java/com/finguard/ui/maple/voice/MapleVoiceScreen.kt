package com.finguard.ui.maple.voice

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleMotion
import com.finguard.ui.maple.theme.MapleTheme
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.Canvas

@Composable
fun MapleVoiceScreen(
    navController: NavController,
    viewModel: MapleVoiceViewModel = hiltViewModel()
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val type = MapleTheme.type
    val context = LocalContext.current

    val sessionState by viewModel.sessionState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startListening(context)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.barkDeep)
    ) {
        // Back / close button
        IconButton(
            onClick = {
                viewModel.reset()
                navController.popBackStack()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = space.md, top = space.lg)
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = colors.textMuted)
        }

        // Center column: waveform + title + subtitle/transcript
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val waveAmplitude = when (val s = sessionState) {
                is VoiceSessionState.Listening -> s.amplitude
                else -> -1f
            }

            OrganicWaveform(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .padding(horizontal = space.lg),
                primary = colors.mapleGlow,
                secondary = colors.sapBright,
                amplitude = waveAmplitude
            )

            Spacer(Modifier.height(48.dp))

            val titleText = when (sessionState) {
                is VoiceSessionState.Idle -> "Ask Maple anything"
                is VoiceSessionState.Connecting -> "Connecting..."
                is VoiceSessionState.Listening -> "Listening"
                is VoiceSessionState.Processing -> "Thinking..."
                is VoiceSessionState.Response -> "Maple says"
                is VoiceSessionState.Error -> "Something went wrong"
            }
            val titleColor = when (sessionState) {
                is VoiceSessionState.Connecting,
                is VoiceSessionState.Processing -> colors.onCanvasMuted
                is VoiceSessionState.Error -> colors.caution
                else -> colors.onCanvas
            }

            Text(titleText, style = type.h2, color = titleColor)

            Spacer(Modifier.height(space.sm))

            when (val s = sessionState) {
                is VoiceSessionState.Idle -> {
                    Text(
                        "Tap the mic and speak",
                        style = type.body,
                        color = colors.onCanvasMuted
                    )
                }
                is VoiceSessionState.Listening -> {
                    AnimatedVisibility(
                        visible = s.partialTranscript.isNotEmpty(),
                        enter = fadeIn(tween(MapleMotion.quick)),
                        exit = fadeOut(tween(MapleMotion.quick))
                    ) {
                        Text(
                            s.partialTranscript,
                            style = type.body.copy(fontStyle = FontStyle.Italic),
                            color = colors.onCanvasMuted,
                            modifier = Modifier.padding(horizontal = space.lg)
                        )
                    }
                }
                is VoiceSessionState.Error -> {
                    Text(
                        s.message,
                        style = type.body,
                        color = colors.onCanvasMuted,
                        modifier = Modifier.padding(horizontal = space.lg)
                    )
                }
                else -> {}
            }
        }

        // Response card at the bottom
        if (sessionState is VoiceSessionState.Response) {
            val s = sessionState as VoiceSessionState.Response
            val verdictLabel = when (s.verdict) {
                "APPROVE" -> "Approved"
                "DENY" -> "Hold on"
                else -> "Maybe later"
            }
            val verdictColor = when (s.verdict) {
                "APPROVE" -> colors.sapBright
                "DENY" -> colors.caution
                else -> colors.onCanvasMuted
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = space.lg, vertical = space.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MapleCard(modifier = Modifier.fillMaxWidth()) {
                    Text(verdictLabel, style = type.title, color = verdictColor)
                    Spacer(Modifier.height(space.sm))
                    Text(
                        s.reasoning,
                        style = type.body.copy(fontStyle = FontStyle.Italic),
                        color = colors.onCanvas
                    )
                    if (s.alternative.isNotEmpty()) {
                        Spacer(Modifier.height(space.sm))
                        Text(
                            "Alternative: ${s.alternative}",
                            style = type.caption,
                            color = colors.onCanvasMuted
                        )
                    }
                }
                Spacer(Modifier.height(space.md))
                MapleButton(
                    text = "Ask something else",
                    onClick = { viewModel.reset() },
                    ghost = true
                )
            }
        }

        // Error "Try again" button
        if (sessionState is VoiceSessionState.Error) {
            MapleButton(
                text = "Try again",
                onClick = { viewModel.reset() },
                ghost = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = space.lg, vertical = 72.dp)
            )
        }

        // Mic / Stop FAB
        val showFab = sessionState !is VoiceSessionState.Response &&
            sessionState !is VoiceSessionState.Error
        val fabEnabled = sessionState is VoiceSessionState.Idle ||
            sessionState is VoiceSessionState.Listening
        val isListening = sessionState is VoiceSessionState.Listening

        if (showFab) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 72.dp)
                    .size(72.dp)
                    .alpha(if (fabEnabled) 1f else 0.4f)
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = colors.mapleCore.copy(alpha = 0.5f),
                        spotColor = colors.mapleCore.copy(alpha = 0.5f)
                    )
                    .background(colors.mapleCore, CircleShape)
                    .clickable(enabled = fabEnabled) {
                        if (isListening) {
                            viewModel.stopListening()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isListening) {
                    Icon(
                        Icons.Filled.Stop,
                        contentDescription = "Stop recording",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Start speaking",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OrganicWaveform(
    modifier: Modifier,
    primary: Color,
    secondary: Color,
    amplitude: Float = -1f
) {
    val transition = rememberInfiniteTransition(label = "waveform")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(3400, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "phase"
    )

    val phase2 by transition.animateFloat(
        initialValue = (PI).toFloat(),
        targetValue = (3f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(4800, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "phase2"
    )

    val breathe by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(MapleMotion.ambient, easing = MapleMotion.breathe),
            RepeatMode.Reverse
        ),
        label = "breathe"
    )

    // If amplitude >= 0, use real audio amplitude; otherwise use breathing animation.
    val effectiveAmplitude = if (amplitude >= 0f) amplitude.coerceIn(0.15f, 1f) else breathe

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val steps = 160

        fun envelope(t: Float) = sin(PI.toFloat() * t).coerceAtLeast(0f)

        fun drawWave(
            waveAmplitude: Float,
            frequency: Float,
            wavePhase: Float,
            color: Color,
            strokePx: Float
        ) {
            val path = Path()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = w * t
                val env = envelope(t)
                val y = cy + waveAmplitude * env * sin(2f * PI.toFloat() * frequency * t + wavePhase)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
        }

        drawWave(62f * effectiveAmplitude, 2.2f, phase, primary.copy(alpha = 0.10f), 18.dp.toPx())
        drawWave(62f * effectiveAmplitude, 2.2f, phase, primary.copy(alpha = 0.18f), 10.dp.toPx())
        drawWave(62f * effectiveAmplitude, 2.2f, phase, primary.copy(alpha = 0.9f), 2.5.dp.toPx())
        drawWave(36f * effectiveAmplitude * 0.8f, 3.1f, phase2, secondary.copy(alpha = 0.5f), 1.8.dp.toPx())
        drawWave(18f * effectiveAmplitude, 4.4f, phase * 1.5f, primary.copy(alpha = 0.22f), 1.2.dp.toPx())
    }
}
