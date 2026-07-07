package com.finguard.ui.you

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import com.finguard.BuildConfig
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.Icon
import com.finguard.R
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.navigation.Route
import kotlinx.coroutines.launch
import java.math.RoundingMode

@Composable
fun YouScreen(
    navController: NavController,
    viewModel: YouViewModel = hiltViewModel(),
    isDarkTheme: Boolean = false,
    onThemeChange: (Boolean) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account & data?") },
            text = { Text("This will permanently delete your account and all associated data. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteAccount {
                        navController.navigate(Route.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }) {
                    Text("Delete", color = colors.caution)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg),
            verticalArrangement = Arrangement.spacedBy(space.sm)
        ) {
            Spacer(Modifier.height(space.xl))

            Text("YOU", style = MapleTheme.type.label, color = colors.onCanvasMuted)
            Spacer(Modifier.height(space.xs))
            Text(
                "Namaste, ${state.displayName}",
                style = MapleTheme.type.h1,
                color = colors.onCanvas
            )

            Spacer(Modifier.height(space.md))

            SectionHeader("PROFILE")
            MapleCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.md)
                ) {
                    AvatarPlaceholder(name = state.displayName)
                    Column(verticalArrangement = Arrangement.spacedBy(space.xxs)) {
                        Text(
                            state.displayName,
                            style = MapleTheme.type.bodyEmphasis,
                            color = colors.onCanvas
                        )
                        Text(
                            FirebaseAuth.getInstance().currentUser?.email ?: "—",
                            style = MapleTheme.type.caption,
                            color = colors.onCanvasMuted
                        )
                    }
                }
                Spacer(Modifier.height(space.md))
                SettingsRow("Name", state.displayName)
                SettingsRow("How Maple calls you", state.displayName.split(" ").firstOrNull() ?: state.displayName)
                SettingsRow("Email", FirebaseAuth.getInstance().currentUser?.email ?: "—")
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("MONEY SETUP")
            MapleCard {
                SettingsRow("Salary day", "${state.salaryDay}th of month")
                SettingsRow("In-hand salary", "₹${formatAmount(state.inHandSalary)}")
                SettingsRow("Savings target", "${state.savingsTargetPct}%")
                SettingsRow("Monthly budget", "Calculated automatically")
                Spacer(Modifier.height(space.md))
                MapleButton(
                    text = "Re-read my payslip",
                    onClick = { navController.navigate(Route.PAYSLIP_UPLOAD) },
                    ghost = true
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("MAPLE'S BEHAVIOUR")
            MapleCard {
                SettingsChipRow(
                    label = "Firmness",
                    options = listOf("Balanced", "Strict", "Relaxed"),
                    selected = state.firmness,
                    onSelect = { viewModel.setFirmness(it) }
                )
                Spacer(Modifier.height(space.xs))
                SettingsChipRow(
                    label = "Language",
                    options = listOf("English", "Hinglish"),
                    selected = state.language,
                    onSelect = { viewModel.setLanguage(it) }
                )
                Spacer(Modifier.height(space.xs))
                SettingsToggleRow(
                    label = "Voice on",
                    enabled = state.voiceEnabled,
                    onToggle = { viewModel.setVoiceEnabled(it) }
                )
                Column {
                    SettingsToggleRow(
                        label = "Read my mood from voice",
                        enabled = state.moodReadEnabled,
                        onToggle = { viewModel.setMoodReadEnabled(it) }
                    )
                    Text(
                        "Maple adjusts tone if you sound stressed",
                        style = MapleTheme.type.caption,
                        color = colors.onCanvasMuted,
                        modifier = Modifier.padding(start = space.xs, bottom = space.xxs)
                    )
                }
                SettingsToggleRow(
                    label = "Daily briefing",
                    enabled = state.dailyBriefingEnabled,
                    onToggle = { viewModel.setDailyBriefingEnabled(it) }
                )
                ThemeToggleRow(
                    label = "Light mode",
                    enabled = !isDarkTheme,
                    onToggle = { onThemeChange(!isDarkTheme) }
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("PRIVACY")
            MapleCard {
                Text(
                    "Raw bank messages never leave your phone — only structured data like " +
                        "{merchant, amount, category} syncs. Your voice input is processed " +
                        "on-device unless you've opted into cloud AI.",
                    style = MapleTheme.type.body,
                    color = colors.onCanvasMuted
                )
                Spacer(Modifier.height(space.md))
                MapleButton(
                    text = "Export my data",
                    onClick = {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Data export coming soon")
                        }
                    },
                    ghost = true
                )
                Spacer(Modifier.height(space.sm))
                DangerButton(
                    text = "Delete account & data",
                    onClick = { showDeleteDialog = true }
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("CONNECTIONS")
            MapleCard {
                ConnectRow(
                    iconRes = R.drawable.ic_gmail,
                    label = "Gmail",
                    description = "Receipt emails from Swiggy, Zomato, Amazon",
                    connected = state.gmailConnected,
                    connectedAt = state.gmailConnectedAt,
                    onConnect = {
                        val clientId = BuildConfig.GMAIL_OAUTH_CLIENT_ID
                        val redirectUri = Uri.encode(OAUTH_REDIRECT_URI)
                        val scope = Uri.encode("https://www.googleapis.com/auth/gmail.readonly")
                        val url = "https://accounts.google.com/o/oauth2/auth" +
                            "?client_id=$clientId" +
                            "&redirect_uri=$redirectUri" +
                            "&scope=$scope" +
                            "&response_type=code" +
                            "&access_type=offline" +
                            "&prompt=consent" +
                            "&state=gmail"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
                Spacer(Modifier.height(space.sm))
                ConnectRow(
                    iconRes = R.drawable.ic_google_calendar,
                    label = "Google Calendar",
                    description = "Upcoming events that explain spending",
                    connected = state.calendarConnected,
                    connectedAt = state.calendarConnectedAt,
                    onConnect = {
                        val clientId = BuildConfig.GMAIL_OAUTH_CLIENT_ID
                        val redirectUri = Uri.encode(OAUTH_REDIRECT_URI)
                        val scope = Uri.encode("https://www.googleapis.com/auth/calendar.readonly")
                        val url = "https://accounts.google.com/o/oauth2/auth" +
                            "?client_id=$clientId" +
                            "&redirect_uri=$redirectUri" +
                            "&scope=$scope" +
                            "&response_type=code" +
                            "&access_type=offline" +
                            "&prompt=consent" +
                            "&state=calendar"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
                Spacer(Modifier.height(space.sm))
                ConnectRow(
                    iconRes = R.drawable.ic_swiggy,
                    label = "Swiggy",
                    description = "See food orders before Maple does",
                    connected = state.swiggyConnected,
                    connectedAt = state.swiggyConnectedAt,
                    onConnect = {
                        val codeVerifier = generateCodeVerifier()
                        val codeChallenge = generateCodeChallenge(codeVerifier)
                        context.getSharedPreferences("maple_oauth", android.content.Context.MODE_PRIVATE)
                            .edit().putString("swiggy_pkce_verifier", codeVerifier).apply()
                        val url = buildSwiggyOAuthUrl(codeChallenge)
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
            }

            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(space.xs))
                MapleBrainSection(
                    reflectionState = state.reflectionState,
                    lastReflectedAt = state.lastReflectedAt,
                    onRunReflection = { viewModel.runReflection() }
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("ABOUT")
            MapleCard {
                SettingsRow("Version", "1.0.0 (Phase 1-3)")
                SettingsRow("Made with", "Chai aur code")
                Spacer(Modifier.height(space.md))
                Text(
                    "Maple started as a question: what if the responsible part of your brain " +
                        "had a face? It does now.",
                    style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                    color = colors.onCanvasMuted
                )
            }

            Spacer(Modifier.height(80.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun MapleBrainSection(
    reflectionState: ReflectionState,
    lastReflectedAt: String?,
    onRunReflection: () -> Unit
) {
    SectionHeader("MAPLE'S BRAIN [DEV]")
    MapleCard {
        BrainSectionHeader(lastReflectedAt)
        Spacer(Modifier.height(MapleTheme.space.md))
        BrainSectionAction(reflectionState, onRunReflection)
    }
}

@Composable
private fun BrainSectionHeader(lastReflectedAt: String?) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    Text(
        "Operator tool — not a shipping user feature. " +
            "Triggers on-demand reflection for your account only.",
        style = MapleTheme.type.caption,
        color = colors.onCanvasMuted
    )
    if (lastReflectedAt != null) {
        Spacer(Modifier.height(space.xs))
        Text(
            "Last reflected: $lastReflectedAt",
            style = MapleTheme.type.caption,
            color = colors.onCanvasMuted
        )
    }
}

@Composable
private fun BrainSectionAction(
    reflectionState: ReflectionState,
    onRunReflection: () -> Unit
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    when (reflectionState) {
        is ReflectionState.Running -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space.sm)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = colors.mapleCore,
                    strokeWidth = 2.dp
                )
                Text("Running reflection...", style = MapleTheme.type.body, color = colors.onCanvasMuted)
            }
        }
        is ReflectionState.Done -> {
            Text(
                "Done — ${reflectionState.factsUpdated} facts updated, " +
                    "${reflectionState.factsRetired} retired.",
                style = MapleTheme.type.body,
                color = colors.mapleCore
            )
            Spacer(Modifier.height(space.sm))
            MapleButton(text = "Run reflection", onClick = onRunReflection, ghost = true)
        }
        is ReflectionState.Failed -> {
            Text(
                "Failed: ${reflectionState.message}",
                style = MapleTheme.type.caption,
                color = colors.caution
            )
            Spacer(Modifier.height(space.sm))
            MapleButton(text = "Retry", onClick = onRunReflection, ghost = true)
        }
        is ReflectionState.Idle -> {
            MapleButton(text = "Run reflection", onClick = onRunReflection, ghost = true)
        }
    }
}

@Composable
private fun AvatarPlaceholder(name: String) {
    val colors = MapleTheme.colors
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(color = colors.barkSoft, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(initial, style = MapleTheme.type.h2, color = colors.mapleGlow)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Spacer(Modifier.height(MapleTheme.space.sm))
    Text(text, style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
    Spacer(Modifier.height(MapleTheme.space.xs))
}

@Composable
private fun SettingsRow(label: String, value: String) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Text(value, style = MapleTheme.type.bodyEmphasis, color = colors.onCanvas)
    }
}

@Composable
private fun SettingsChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier = Modifier
                        .border(
                            0.5.dp,
                            if (isSelected) colors.mapleCore else colors.barkLine,
                            MapleTheme.shapes.sm
                        )
                        .background(
                            if (isSelected) colors.mapleCore.copy(alpha = 0.12f) else colors.barkSoft,
                            MapleTheme.shapes.sm
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = space.sm, vertical = space.xs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        option,
                        style = MapleTheme.type.caption,
                        color = if (isSelected) colors.mapleCore else colors.onCanvasMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    enabled: Boolean,
    onToggle: ((Boolean) -> Unit)? = null
) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .then(
                if (onToggle != null) Modifier.clickable { onToggle(!enabled) }
                else Modifier
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        if (onToggle != null) {
            Switch(
                checked = enabled,
                onCheckedChange = onToggle
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (enabled) colors.sapBright else colors.textMuted,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun ThemeToggleRow(label: String, enabled: Boolean, onToggle: () -> Unit) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    color = if (enabled) colors.sapBright else colors.textMuted,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun ConnectRow(
    iconRes: Int,
    label: String,
    description: String,
    connected: Boolean,
    connectedAt: String? = null,
    onConnect: () -> Unit
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.sm)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = Color.Unspecified,
                modifier = Modifier.size(36.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MapleTheme.type.bodyEmphasis, color = colors.onCanvas)
                Text(
                    if (connected) "Active — data flows into Maple" else description,
                    style = MapleTheme.type.caption,
                    color = if (connected) colors.sapBright else colors.onCanvasMuted,
                    lineHeight = 16.sp
                )
            }
            if (connected) {
                Box(
                    modifier = Modifier
                        .background(colors.sapBright.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "Connected",
                        style = MapleTheme.type.caption,
                        color = colors.sapBright
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .border(1.dp, colors.barkLine, RoundedCornerShape(20.dp))
                        .clickable(onClick = onConnect)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Connect",
                        style = MapleTheme.type.caption,
                        color = colors.onCanvas
                    )
                }
            }
        }
        if (connected && connectedAt != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                "Connected $connectedAt · syncs during next reflection",
                style = MapleTheme.type.caption,
                color = colors.onCanvasMuted,
                modifier = Modifier.padding(start = 44.dp),
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun DangerButton(text: String, onClick: () -> Unit) {
    val colors = MapleTheme.colors
    val shapes = MapleTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(BorderStroke(1.dp, colors.caution.copy(alpha = 0.5f)), shapes.md)
            .background(color = colors.canvas, shape = shapes.md)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MapleTheme.type.title,
            color = colors.caution,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

private const val OAUTH_REDIRECT_URI =
    "https://asia-south1-fingaurd-1b25e.cloudfunctions.net/handleOAuthCallback"

private const val SWIGGY_AUTH_URL = "https://mcp.swiggy.com/auth/authorize"

private fun generateCodeVerifier(): String {
    val bytes = ByteArray(32)
    java.security.SecureRandom().nextBytes(bytes)
    return android.util.Base64.encodeToString(
        bytes,
        android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
    )
}

private fun generateCodeChallenge(verifier: String): String {
    val bytes = verifier.toByteArray(Charsets.US_ASCII)
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
    return android.util.Base64.encodeToString(
        digest,
        android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
    )
}

private fun buildSwiggyOAuthUrl(codeChallenge: String): String =
    "$SWIGGY_AUTH_URL?" +
        "response_type=code" +
        "&client_id=${com.finguard.BuildConfig.SWIGGY_OAUTH_CLIENT_ID}" +
        "&redirect_uri=${Uri.encode(OAUTH_REDIRECT_URI)}" +
        "&scope=mcp:tools" +
        "&state=${Uri.encode("swiggy")}" +
        "&code_challenge=${Uri.encode(codeChallenge)}" +
        "&code_challenge_method=S256"

private fun formatAmount(amount: Double): String =
    if (amount >= 1000) "${(amount / 1000).toBigDecimal().setScale(1, RoundingMode.HALF_UP)}k"
    else amount.toLong().toString()
