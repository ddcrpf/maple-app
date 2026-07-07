package com.finguard.ui

import android.Manifest
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.app.AlertDialog
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.finguard.ui.goals.GoalsScreen
import com.finguard.ui.grow.GrowScreen
import com.finguard.ui.guard.GuardScreen
import com.finguard.ui.habits.HabitsScreen
import com.finguard.ui.home.HomeScreen
import com.finguard.ui.maple.components.LeafMark
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.maple.voice.MapleVoiceScreen
import com.finguard.ui.money.MoneyScreen
import com.finguard.ui.navigation.Route
import com.finguard.ui.onboarding.BudgetSetupScreen
import com.finguard.ui.onboarding.OnboardingScreen
import com.finguard.ui.onboarding.PayslipUploadScreen
import com.finguard.ui.maple.knows.WhatMapleKnowsScreen
import com.finguard.ui.you.YouScreen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private const val OAUTH_REDIRECT_URI =
    "https://asia-south1-fingaurd-1b25e.cloudfunctions.net/handleOAuthCallback"
private const val EXCHANGE_ENDPOINT =
    "https://asia-south1-fingaurd-1b25e.cloudfunctions.net/exchangeOAuthToken"

private val BOTTOM_NAV_ROUTES = setOf(
    Route.HOME, Route.MONEY, Route.GROW, Route.YOU
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val splashViewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerFcmToken()
        requestNotificationPermission()
        requestUsageStatsPermissionIfNeeded()
        handleOAuthCallbackIntent(intent)
        val prefs = getSharedPreferences("maple_prefs", MODE_PRIVATE)
        setContent {
            var isDark by remember { mutableStateOf(prefs.getBoolean("dark_theme", false)) }
            MapleTheme(darkTheme = isDark) {
                val startDestination by splashViewModel.startDestination.collectAsState()
                val navController = rememberNavController()
                val navBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStack?.destination?.route
                val showBottomNav = currentRoute in BOTTOM_NAV_ROUTES

                if (startDestination == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MapleTheme.colors.canvas)
                    )
                } else {
                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MapleTheme.colors.canvas),
                        containerColor = MapleTheme.colors.canvas,
                        bottomBar = {
                            if (showBottomNav) {
                                MapleNavBar(
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        navController.navigate(route) {
                                            popUpTo(Route.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onMapleClick = {
                                        navController.navigate(Route.MAPLE_VOICE) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = startDestination!!,
                            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                            composable(Route.HOME) {
                                HomeScreen(navController)
                            }
                            composable(Route.MONEY) {
                                MoneyScreen()
                            }
                            composable(Route.MAPLE_VOICE) {
                                MapleVoiceScreen(navController)
                            }
                            composable(Route.GROW) {
                                GrowScreen(navController)
                            }
                            composable(Route.YOU) {
                                YouScreen(
                                    navController = navController,
                                    isDarkTheme = isDark,
                                    onThemeChange = { newVal ->
                                        isDark = newVal
                                        prefs.edit().putBoolean("dark_theme", newVal).apply()
                                    }
                                )
                            }
                            composable(Route.ONBOARDING) {
                                OnboardingScreen(navController = navController)
                            }
                            composable(Route.PAYSLIP_UPLOAD) {
                                PayslipUploadScreen(navController = navController)
                            }
                            composable(
                                route = Route.BUDGET_SETUP,
                                arguments = listOf(navArgument("inHandSalary") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                })
                            ) { backStackEntry ->
                                BudgetSetupScreen(
                                    navController = navController,
                                    inHandSalary = backStackEntry.arguments?.getString("inHandSalary")
                                        ?: ""
                                )
                            }
                            composable(Route.GUARD) {
                                GuardScreen(navController = navController)
                            }
                            composable(Route.GOALS) {
                                GoalsScreen(navController = navController)
                            }
                            composable(Route.HABITS) {
                                HabitsScreen()
                            }
                            composable(Route.WHAT_MAPLE_KNOWS) {
                                WhatMapleKnowsScreen(navController)
                            }
                            composable(Route.ADD_TRANSACTION) {
                                com.finguard.ui.money.AddTransactionScreen(navController)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun registerFcmToken() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .update("fcmToken", token)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthCallbackIntent(intent)
    }

    private fun handleOAuthCallbackIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "maple" || data.host != "oauth") return
        val code = data.getQueryParameter("code") ?: return
        val source = data.getQueryParameter("state") ?: return
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        sendOAuthCodeToServer(uid, code, source)
    }

    private fun sendOAuthCodeToServer(uid: String, authCode: String, source: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        lifecycleScope.launch {
            try {
                val idToken = withContext(Dispatchers.IO) {
                    user.getIdToken(false).await().token
                } ?: return@launch

                val codeVerifier = if (source == "swiggy") {
                    getSharedPreferences("maple_oauth", MODE_PRIVATE)
                        .getString("swiggy_pkce_verifier", null)
                } else null

                val bodyJson = JSONObject().apply {
                    put("uid", uid)
                    put("authCode", authCode)
                    put("source", source)
                    put("redirectUri", OAUTH_REDIRECT_URI)
                    if (codeVerifier != null) put("codeVerifier", codeVerifier)
                }.toString()

                val request = Request.Builder()
                    .url(EXCHANGE_ENDPOINT)
                    .post(bodyJson.toRequestBody("application/json".toMediaTypeOrNull()))
                    .addHeader("Authorization", "Bearer $idToken")
                    .build()

                withContext(Dispatchers.IO) {
                    OkHttpClient().newCall(request).execute().use { response ->
                        android.util.Log.i("OAuthCallback", "exchange result: ${response.code}")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("OAuthCallback", "exchange failed: ${e.message}")
            }
        }
    }

    private fun requestUsageStatsPermissionIfNeeded() {
        val am = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode = am.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        if (mode == AppOpsManager.MODE_ALLOWED) return
        AlertDialog.Builder(this)
            .setTitle("Enable Usage Access")
            .setMessage("Maple can gently remind you before opening food delivery or shopping apps. Grant Usage Access in Settings to enable this.")
            .setPositiveButton("Open Settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }
    }
}

@Composable
private fun MapleNavBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onMapleClick: () -> Unit
) {
    val colors = MapleTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .background(colors.barkDeep)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.BottomCenter)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab(
                label = "Home",
                icon = Icons.Outlined.Home,
                activeIcon = Icons.Filled.Home,
                selected = currentRoute == Route.HOME,
                onClick = { onNavigate(Route.HOME) }
            )
            NavTab(
                label = "Money",
                icon = Icons.Outlined.AccountBalanceWallet,
                activeIcon = Icons.Filled.AccountBalanceWallet,
                selected = currentRoute == Route.MONEY,
                onClick = { onNavigate(Route.MONEY) }
            )
            Spacer(Modifier.size(64.dp))
            NavTab(
                label = "Grow",
                icon = Icons.Outlined.Eco,
                activeIcon = Icons.Filled.Eco,
                selected = currentRoute == Route.GROW,
                onClick = { onNavigate(Route.GROW) }
            )
            NavTab(
                label = "You",
                icon = Icons.Outlined.Person,
                activeIcon = Icons.Filled.Person,
                selected = currentRoute == Route.YOU,
                onClick = { onNavigate(Route.YOU) }
            )
        }

        // Center FAB — rises 16dp above the nav bar (offset shifts it up while layout stays put)
        Box(
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.TopCenter)
                .offset(y = 2.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = colors.mapleCore.copy(alpha = 0.5f),
                    spotColor = colors.mapleCore.copy(alpha = 0.6f)
                )
                .background(colors.mapleCore, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onMapleClick
                ),
            contentAlignment = Alignment.Center
        ) {
            LeafMark(size = 26.dp, color = colors.textPrimary)
        }
    }
}

@Composable
private fun NavTab(
    label: String,
    icon: ImageVector,
    activeIcon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MapleTheme.colors
    val tint = if (selected) colors.mapleGlow else colors.textMuted

    Column(
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) activeIcon else icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(label, style = MapleTheme.type.caption, color = tint)
    }
}
