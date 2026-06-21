package com.finguard.ui.guard

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.delay

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun GuardScreen(navController: NavController? = null, viewModel: GuardViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.initializeAudioSystem(context)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (uiState) {
            is GuardUiState.Idle -> IdleState(viewModel, micPermission, onBack = { navController?.popBackStack() })
            is GuardUiState.Recording -> RecordingState(uiState as GuardUiState.Recording, viewModel)
            is GuardUiState.Processing -> ProcessingState(uiState as GuardUiState.Processing)
            is GuardUiState.VerdictDisplay -> VerdictState(uiState as GuardUiState.VerdictDisplay, viewModel, onDone = { navController?.popBackStack() })
            is GuardUiState.Ordering -> OrderingState(uiState as GuardUiState.Ordering)
            is GuardUiState.Error -> ErrorState(uiState as GuardUiState.Error, viewModel, onBack = { navController?.popBackStack() })
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun IdleState(viewModel: GuardViewModel, micPermission: com.google.accompanist.permissions.PermissionState, onBack: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Button(
            onClick = {
                if (micPermission.status == com.google.accompanist.permissions.PermissionStatus.Granted) {
                    viewModel.startGuard(context, "", "")
                } else {
                    micPermission.launchPermissionRequest()
                }
            },
            modifier = Modifier.size(120.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Mic", modifier = Modifier.size(60.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }

        Spacer(modifier = Modifier.height(32.dp))
        Text("Tap to record your spending", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(24.dp))
        TextButton(onClick = onBack) { Text("Back to dashboard", color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun RecordingState(state: GuardUiState.Recording, viewModel: GuardViewModel) {
    var recordingDuration by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(100)
            recordingDuration++
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        // Recording indicator with pulsing effect
        var pulseSize by remember { mutableStateOf(100.dp) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(500)
                pulseSize = if (pulseSize == 100.dp) 110.dp else 100.dp
            }
        }

        Box(
            modifier = Modifier
                .size(pulseSize)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Mic,
                contentDescription = "Recording",
                modifier = Modifier.size(50.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("🎤 Recording...", style = MaterialTheme.typography.headlineSmall)
        Text("${recordingDuration / 10}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

        Spacer(modifier = Modifier.height(32.dp))
        if (state.transcript.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), shape = RoundedCornerShape(12.dp)) {
                Text("Real-time: ${state.transcript}", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Text("(Speak now...)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }

        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { viewModel.stopRecording() }) { Text("Stop & Send") }
    }
}

@Composable
private fun ProcessingState(state: GuardUiState.Processing) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        var dotCount by remember { mutableStateOf(1) }
        var elapsedSeconds by remember { mutableStateOf(0) }

        LaunchedEffect(Unit) {
            while (true) {
                delay(600)
                dotCount = (dotCount % 3) + 1
                elapsedSeconds++
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { i ->
                Box(modifier = Modifier.size(12.dp).background(if (i < dotCount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape))
            }
        }
        Spacer(modifier = Modifier.height(32.dp))

        // Debug status messages for each step
        val statusText = when (state.step) {
            0 -> "🎤 Recording audio..."
            1 -> "🔊 Processing voice..."
            2 -> "🤖 Analyzing with Claude..."
            else -> "⏳ Getting verdict..."
        }

        Text(statusText, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)

        // Show elapsed time
        Spacer(modifier = Modifier.height(16.dp))
        Text("${elapsedSeconds}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

        // Timeout warning after 30 seconds
        if (elapsedSeconds > 30) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "⚠️ Taking longer than expected...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun VerdictState(state: GuardUiState.VerdictDisplay, viewModel: GuardViewModel, onDone: () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val emotionColor = when (state.verdict.detectedEmotion) {
            "calm" -> Color(0xFF9CA3AF); "eager" -> Color(0xFF3B82F6); "urgent" -> Color(0xFFF59E0B); "desperate" -> Color(0xFFEF4444); "uncertain" -> Color(0xFFA78BFA); else -> Color.Gray
        }
        Surface(shape = RoundedCornerShape(16.dp), color = emotionColor.copy(alpha = 0.2f)) {
            Text("${state.verdict.detectedEmotion.replaceFirstChar { it.uppercase() }} (${(state.verdict.emotionConfidence * 100).toInt()}%)", modifier = Modifier.padding(8.dp, 4.dp), color = emotionColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(24.dp))
        val verdictColor = when (state.verdict.verdict) { "APPROVE" -> Color(0xFF2D8659); "DENY" -> Color(0xFFDC2626); else -> Color(0xFFF59E0B) }
        Text(state.verdict.verdict, style = MaterialTheme.typography.displaySmall, color = verdictColor, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), shape = RoundedCornerShape(12.dp)) {
            Text(state.verdict.reasoning, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Text("Instead: ${state.verdict.alternative}", modifier = Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { viewModel.cancel(); onDone() }, modifier = Modifier.fillMaxWidth()) { Text("Theek hai") }
    }
}

@Composable
private fun OrderingState(state: GuardUiState.Ordering) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Placing order...", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(32.dp))
        val steps = listOf("Finding products", "Adding to cart", "Confirming items", "Placing order")
        steps.forEachIndexed { index, step ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(32.dp).background(if (index < state.progress) Color(0xFF2D8659) else Color.Gray.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
                    if (index < state.progress) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(step, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ErrorState(state: GuardUiState.Error, viewModel: GuardViewModel, onBack: () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Oops!", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.error)
        Spacer(modifier = Modifier.height(16.dp))
        Text(state.message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = { viewModel.cancel() }) { Text("Try Again") }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = { viewModel.cancel(); onBack() }) { Text("Back to dashboard") }
    }
}
