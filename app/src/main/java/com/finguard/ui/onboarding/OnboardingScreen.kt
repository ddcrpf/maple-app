package com.finguard.ui.onboarding

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.GoogleAuthProvider
import com.finguard.R
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.maple.tree.YourMaple
import com.finguard.ui.navigation.Route

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    navController: NavController,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var salaryDayExpanded by remember { mutableStateOf(false) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken != null) {
                    viewModel.signInWithGoogle(idToken)
                }
            } catch (e: ApiException) {
                viewModel.setError("Google Sign-In failed: ${e.message}")
            }
        }
    }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            navController.navigate(Route.PAYSLIP_UPLOAD) {
                popUpTo(Route.ONBOARDING) { inclusive = true }
            }
        }
    }

    fun launchGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("812453127824-qbdejbsor26u59l705a6fal1qq70auhr.apps.googleusercontent.com")
            .requestEmail()
            .build()
        val googleSignInClient = GoogleSignIn.getClient(context, gso)
        googleSignInLauncher.launch(googleSignInClient.signInIntent)
    }

    val colors = MapleTheme.colors
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.barkSoft,
        unfocusedContainerColor = colors.barkSoft,
        focusedBorderColor = colors.mapleGlow,
        unfocusedBorderColor = colors.barkLine,
        focusedTextColor = colors.onCanvas,
        unfocusedTextColor = colors.onCanvas,
        focusedLabelColor = colors.mapleGlow,
        unfocusedLabelColor = colors.onCanvasMuted,
        cursorColor = colors.mapleGlow
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MapleTheme.space.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(MapleTheme.space.xl))

        YourMaple(
            health = 0.85f,
            animate = true,
            modifier = Modifier.size(180.dp)
        )

        Spacer(modifier = Modifier.height(MapleTheme.space.lg))

        Text(
            text = "Welcome to Maple",
            style = MapleTheme.type.h1,
            color = colors.onCanvas,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(MapleTheme.space.xs))

        Text(
            text = "Your personal finance companion",
            style = MapleTheme.type.body,
            color = colors.onCanvasMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(MapleTheme.space.xl))

        OutlinedTextField(
            value = uiState.name,
            onValueChange = { viewModel.updateName(it) },
            label = { Text(stringResource(R.string.onboarding_name_label)) },
            placeholder = { Text(stringResource(R.string.onboarding_name_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MapleTheme.space.xs),
            enabled = !uiState.isLoading,
            colors = textFieldColors
        )

        OutlinedTextField(
            value = uiState.salary,
            onValueChange = { viewModel.updateSalary(it) },
            label = { Text(stringResource(R.string.onboarding_salary_label)) },
            placeholder = { Text(stringResource(R.string.onboarding_salary_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MapleTheme.space.xs),
            enabled = !uiState.isLoading,
            colors = textFieldColors
        )

        ExposedDropdownMenuBox(
            expanded = salaryDayExpanded,
            onExpandedChange = { salaryDayExpanded = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MapleTheme.space.xs)
        ) {
            OutlinedTextField(
                value = uiState.salaryDay.toString(),
                onValueChange = {},
                label = { Text(stringResource(R.string.onboarding_salary_day_label)) },
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = salaryDayExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                enabled = !uiState.isLoading,
                colors = textFieldColors
            )
            ExposedDropdownMenu(
                expanded = salaryDayExpanded,
                onDismissRequest = { salaryDayExpanded = false }
            ) {
                (25..31).forEach { day ->
                    DropdownMenuItem(
                        text = { Text(day.toString()) },
                        onClick = {
                            viewModel.updateSalaryDay(day)
                            salaryDayExpanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = uiState.alreadySpent,
            onValueChange = { viewModel.updateAlreadySpent(it) },
            label = { Text(stringResource(R.string.onboarding_already_spent_label)) },
            placeholder = { Text(stringResource(R.string.onboarding_already_spent_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MapleTheme.space.xs),
            enabled = !uiState.isLoading,
            colors = textFieldColors
        )

        if (uiState.error != null) {
            Spacer(modifier = Modifier.height(MapleTheme.space.xs))
            Text(
                text = uiState.error!!,
                color = colors.caution,
                style = MapleTheme.type.caption
            )
        }

        Spacer(modifier = Modifier.height(MapleTheme.space.lg))

        if (uiState.isLoading) {
            CircularProgressIndicator(
                color = colors.mapleGlow,
                modifier = Modifier.padding(MapleTheme.space.xs)
            )
        } else {
            MapleButton(
                text = stringResource(R.string.onboarding_google_signin_btn),
                onClick = { launchGoogleSignIn() },
                enabled = !uiState.isLoading
            )
        }

        Spacer(modifier = Modifier.height(MapleTheme.space.xl))
    }
}
