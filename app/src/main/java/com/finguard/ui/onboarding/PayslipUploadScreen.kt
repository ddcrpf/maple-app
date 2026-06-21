package com.finguard.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.navigation.Route

@Composable
fun PayslipUploadScreen(
    navController: NavController,
    viewModel: PayslipUploadViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.uploadPayslip(context, it) }
    }

    val colors = MapleTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MapleTheme.space.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(MapleTheme.space.xxl))

        Text(
            text = "Your payslip",
            style = MapleTheme.type.h2,
            color = colors.onCanvas,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(MapleTheme.space.xs))

        Text(
            text = "Upload your salary slip to set up your budget",
            style = MapleTheme.type.body,
            color = colors.onCanvasMuted,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(MapleTheme.space.xxl))

        when (val state = uiState) {
            is PayslipUiState.Idle -> {
                MapleCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.barkLine, MapleTheme.shapes.md),
                    shape = MapleTheme.shapes.md
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = MapleTheme.space.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            tint = colors.onCanvasMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(MapleTheme.space.sm))
                        Text(
                            text = "Tap to upload",
                            style = MapleTheme.type.body,
                            color = colors.onCanvasMuted
                        )
                    }
                }

                Spacer(Modifier.height(MapleTheme.space.lg))

                MapleButton(
                    text = "Upload Payslip PDF",
                    onClick = { pdfPicker.launch("application/pdf") }
                )

                Spacer(Modifier.height(MapleTheme.space.sm))

                MapleButton(
                    text = "Skip, I'll enter my salary manually",
                    onClick = { navController.navigate(Route.budgetSetup(65000.0)) },
                    ghost = true
                )
            }

            is PayslipUiState.Loading -> {
                CircularProgressIndicator(
                    color = colors.mapleGlow
                )
                Spacer(Modifier.height(MapleTheme.space.md))
                Text(
                    text = "Reading your payslip...",
                    style = MapleTheme.type.body,
                    color = colors.onCanvasMuted
                )
            }

            is PayslipUiState.Success -> {
                MapleCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Extracted from payslip",
                        style = MapleTheme.type.label,
                        color = colors.mapleGlow
                    )
                    Spacer(Modifier.height(MapleTheme.space.sm))
                    SalaryRow("Monthly take-home", "₹${state.data.inHandSalary.toLong()}")
                    if (state.data.grossSalary > 0) {
                        SalaryRow("Gross salary", "₹${state.data.grossSalary.toLong()}")
                    }
                }

                if (state.data.warnings.isNotEmpty()) {
                    Spacer(Modifier.height(MapleTheme.space.md))
                    MapleCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Things to check",
                            style = MapleTheme.type.label,
                            color = colors.caution
                        )
                        Spacer(Modifier.height(MapleTheme.space.xs))
                        state.data.warnings.forEach { warning ->
                            Text(
                                text = "- $warning",
                                style = MapleTheme.type.caption,
                                color = colors.onCanvasMuted,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(MapleTheme.space.lg))

                MapleButton(
                    text = "Looks right, continue",
                    onClick = { navController.navigate(Route.budgetSetup(state.data.inHandSalary)) }
                )

                Spacer(Modifier.height(MapleTheme.space.xs))

                MapleButton(
                    text = "Upload a different file",
                    onClick = { viewModel.reset() },
                    ghost = true
                )
            }

            is PayslipUiState.Error -> {
                Text(
                    text = state.message,
                    color = colors.caution,
                    style = MapleTheme.type.body,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(MapleTheme.space.md))
                MapleButton(
                    text = "Try Again",
                    onClick = { viewModel.reset() }
                )
                Spacer(Modifier.height(MapleTheme.space.xs))
                MapleButton(
                    text = "Skip, enter manually",
                    onClick = { navController.navigate(Route.budgetSetup(65000.0)) },
                    ghost = true
                )
            }
        }

        Spacer(Modifier.height(MapleTheme.space.xl))
    }
}

@Composable
private fun SalaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MapleTheme.type.body,
            color = MapleTheme.colors.onCanvas
        )
        Text(
            text = value,
            style = MapleTheme.type.number,
            color = MapleTheme.colors.onCanvas
        )
    }
}
