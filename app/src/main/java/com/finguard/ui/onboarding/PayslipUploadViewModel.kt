package com.finguard.ui.onboarding

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class PayslipData(
    val inHandSalary: Double,
    val grossSalary: Double,
    val warnings: List<String>
)

sealed class PayslipUiState {
    object Idle : PayslipUiState()
    object Loading : PayslipUiState()
    data class Success(val data: PayslipData) : PayslipUiState()
    data class Error(val message: String) : PayslipUiState()
}

@HiltViewModel
class PayslipUploadViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<PayslipUiState>(PayslipUiState.Idle)
    val uiState: StateFlow<PayslipUiState> = _uiState.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    fun uploadPayslip(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = PayslipUiState.Loading
            try {
                val pdfBytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.readBytes()
                        ?: throw Exception("Could not read PDF file")
                }

                val base64 = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
                val jsonBody = JSONObject().put("pdfBase64", base64).toString()

                val request = Request.Builder()
                    .url("https://fingaurd-guard-812453127824.us-central1.run.app/parse-payslip")
                    .post(jsonBody.toRequestBody("application/json".toMediaType()))
                    .build()

                val responseBody = withContext(Dispatchers.IO) {
                    httpClient.newCall(request).execute().use { it.body?.string() ?: "" }
                }

                val json = JSONObject(responseBody)
                if (json.has("error")) throw Exception(json.getString("error"))

                val warnings = mutableListOf<String>()
                json.optJSONArray("warnings")?.let { arr ->
                    for (i in 0 until arr.length()) warnings.add(arr.getString(i))
                }

                _uiState.value = PayslipUiState.Success(
                    PayslipData(
                        inHandSalary = json.getDouble("inHandSalary"),
                        grossSalary = json.optDouble("grossSalary", 0.0),
                        warnings = warnings
                    )
                )
            } catch (e: Exception) {
                _uiState.value = PayslipUiState.Error(e.message ?: "Failed to parse payslip")
            }
        }
    }

    fun reset() {
        _uiState.value = PayslipUiState.Idle
    }
}
