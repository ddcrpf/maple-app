package com.finguard.ui.onboarding

import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.navigation.Route
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun BudgetSetupScreen(
    navController: NavController,
    inHandSalary: String = "65000",
    viewModel: BudgetSetupViewModel = hiltViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val isSuccess by viewModel.isSuccess.collectAsState()
    val error by viewModel.error.collectAsState()

    val salary by viewModel.inHandSalary.collectAsState()
    val rent by viewModel.rent.collectAsState()
    val savings by viewModel.savings.collectAsState()
    val foodDelivery by viewModel.foodDeliveryBudget.collectAsState()

    val smsPermissions = rememberMultiplePermissionsState(
        listOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
    )

    LaunchedEffect(Unit) {
        viewModel.setInHandSalary(inHandSalary)
    }

    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            smsPermissions.launchMultiplePermissionRequest()
            navController.navigate(Route.DASHBOARD) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val dailyBudget = run {
        val inHand = salary.toDoubleOrNull() ?: 0.0
        val rentAmt = rent.toDoubleOrNull() ?: 0.0
        val savingsAmt = savings.toDoubleOrNull() ?: 0.0
        val discretionary = (inHand - rentAmt - savingsAmt).coerceAtLeast(0.0)
        (discretionary / 30).toLong()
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
        Spacer(Modifier.height(MapleTheme.space.xl))

        Text(
            text = "Set up your budget",
            style = MapleTheme.type.h2,
            color = colors.onCanvas,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(MapleTheme.space.xs))

        Text(
            text = "Confirm your numbers. You can change these in Settings later.",
            style = MapleTheme.type.body,
            color = colors.onCanvasMuted,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(MapleTheme.space.xl))

        BudgetField(
            label = "Monthly take-home salary (₹)",
            value = salary,
            onValueChange = viewModel::setInHandSalary,
            enabled = !isLoading,
            textFieldColors = textFieldColors
        )

        BudgetField(
            label = "Monthly rent (₹)",
            value = rent,
            onValueChange = viewModel::setRent,
            enabled = !isLoading,
            textFieldColors = textFieldColors
        )

        BudgetField(
            label = "Monthly savings target (₹)",
            value = savings,
            onValueChange = viewModel::setSavings,
            enabled = !isLoading,
            textFieldColors = textFieldColors
        )

        BudgetField(
            label = "Food delivery budget/month (₹)",
            value = foodDelivery,
            onValueChange = viewModel::setFoodDelivery,
            enabled = !isLoading,
            textFieldColors = textFieldColors
        )

        Spacer(Modifier.height(MapleTheme.space.lg))

        MapleCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Daily spending budget",
                    style = MapleTheme.type.label,
                    color = colors.onCanvasMuted
                )
                Text(
                    text = "₹$dailyBudget / day",
                    style = MapleTheme.type.h1,
                    color = colors.mapleGlow
                )
                Text(
                    text = "After rent and savings",
                    style = MapleTheme.type.caption,
                    color = colors.onCanvasMuted
                )
            }
        }

        if (error != null) {
            Spacer(Modifier.height(MapleTheme.space.sm))
            Text(
                text = error!!,
                color = colors.caution,
                style = MapleTheme.type.caption,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(MapleTheme.space.lg))

        if (isLoading) {
            CircularProgressIndicator(
                color = colors.mapleGlow,
                modifier = Modifier.padding(MapleTheme.space.xs)
            )
        } else {
            MapleButton(
                text = "Start guarding my spending",
                onClick = { viewModel.saveBudget() },
                enabled = !isLoading
            )
        }

        Spacer(Modifier.height(MapleTheme.space.xl))
    }
}

@Composable
private fun BudgetField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    textFieldColors: androidx.compose.material3.TextFieldColors
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        enabled = enabled,
        singleLine = true,
        colors = textFieldColors
    )
}
