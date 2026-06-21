package com.finguard.ui.money

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.theme.MapleTheme
import androidx.compose.foundation.text.KeyboardOptions

private val categoryLabels = listOf(
    "food_delivery" to "Food",
    "grocery" to "Grocery",
    "travel" to "Transport",
    "shopping" to "Shopping",
    "health" to "Health",
    "entertainment" to "Entertainment",
    "utilities" to "Utilities",
    "recharge" to "Recharge",
    "other" to "Other"
)

@Composable
fun AddTransactionScreen(
    navController: NavController,
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val type = MapleTheme.type

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) navController.popBackStack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg)
        ) {
            Spacer(Modifier.height(space.xl))

            // Top row: back arrow + title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onCanvas
                    )
                }
                Text(
                    text = "Add expense",
                    style = type.h2,
                    color = colors.onCanvas,
                    modifier = Modifier.padding(start = space.xs)
                )
            }

            Spacer(Modifier.height(space.xl))

            // Amount field
            Text(
                text = "Amount",
                style = type.label,
                color = colors.onCanvasMuted
            )
            Spacer(Modifier.height(space.xs))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space.xs)
            ) {
                Text(
                    text = "₹",
                    style = type.h2,
                    color = colors.onCanvasMuted
                )
                OutlinedTextField(
                    value = state.amount,
                    onValueChange = { viewModel.updateAmount(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "0",
                            style = type.heroNumber,
                            color = colors.onCanvasMuted
                        )
                    },
                    textStyle = type.heroNumber.copy(color = colors.onCanvas),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = outlinedFieldColors()
                )
            }

            Spacer(Modifier.height(space.lg))

            // Merchant field
            OutlinedTextField(
                value = state.merchant,
                onValueChange = { viewModel.updateMerchant(it) },
                label = { Text("Merchant / Description") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                colors = outlinedFieldColors()
            )

            Spacer(Modifier.height(space.lg))

            // Category picker
            Text(
                text = "Category",
                style = type.label,
                color = colors.onCanvasMuted
            )
            Spacer(Modifier.height(space.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(space.xs)
            ) {
                categoryLabels.forEach { (key, label) ->
                    CategoryChip(
                        label = label,
                        selected = state.category == key,
                        onClick = { viewModel.updateCategory(key) }
                    )
                }
            }

            Spacer(Modifier.height(space.lg))

            // Bank field (optional)
            OutlinedTextField(
                value = state.bank,
                onValueChange = { viewModel.updateBank(it) },
                label = { Text("Bank / Card (optional)") },
                placeholder = { Text("e.g. HDFC, Axis") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                colors = outlinedFieldColors()
            )

            Spacer(Modifier.height(space.xxl))

            // Save button
            MapleButton(
                text = if (state.isSaving) "Saving..." else "Save expense",
                onClick = { viewModel.saveTransaction() },
                enabled = !state.isSaving
            )

            // Error text
            if (state.error != null) {
                Spacer(Modifier.height(space.sm))
                Text(
                    text = state.error!!,
                    style = type.body,
                    color = colors.caution
                )
            }

            Spacer(Modifier.height(space.xxl))
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MapleTheme.colors
    val type = MapleTheme.type
    val bgColor = if (selected) colors.mapleCore else colors.barkSoft
    val textColor = if (selected) colors.onCanvas else colors.onCanvasMuted

    Box(
        modifier = Modifier
            .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
            .background(bgColor, MapleTheme.shapes.sm)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = type.label,
            color = textColor
        )
    }
}

@Composable
private fun outlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MapleTheme.colors.barkSoft,
    unfocusedContainerColor = MapleTheme.colors.barkSoft,
    focusedBorderColor = MapleTheme.colors.mapleGlow,
    unfocusedBorderColor = MapleTheme.colors.barkLine,
    focusedTextColor = MapleTheme.colors.onCanvas,
    unfocusedTextColor = MapleTheme.colors.onCanvas,
    focusedLabelColor = MapleTheme.colors.onCanvasMuted,
    unfocusedLabelColor = MapleTheme.colors.onCanvasMuted,
    focusedPlaceholderColor = MapleTheme.colors.onCanvasMuted,
    unfocusedPlaceholderColor = MapleTheme.colors.onCanvasMuted
)
