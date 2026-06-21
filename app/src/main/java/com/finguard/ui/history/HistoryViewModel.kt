package com.finguard.ui.history

import android.content.Context
import android.net.Uri
import com.finguard.data.sms.SmsParser
import com.finguard.data.sms.SmsTransactionRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class TransactionItem(
    val id: String,
    val amount: Double,
    val merchant: String,
    val category: String,
    val source: String,
    val timestamp: Long,
    val bank: String
)

data class SyncResult(
    val scanned: Int,
    val added: Int,
    val skipped: Int,
    // raw bodies that were scanned, for debugging
    val debugMessages: List<String>
)

data class HistoryState(
    val isLoading: Boolean = true,
    val transactions: List<TransactionItem> = emptyList(),
    val error: String? = null,
    val isSyncing: Boolean = false,
    val syncResult: SyncResult? = null
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val smsRepo: SmsTransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryState())
    val state: StateFlow<HistoryState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                val docs = firestore
                    .collection("users").document(uid)
                    .collection("transactions")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(100)
                    .get().await()

                val items = docs.documents.mapNotNull { doc ->
                    val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@mapNotNull null
                    TransactionItem(
                        id = doc.id,
                        amount = doc.getDouble("amount") ?: 0.0,
                        merchant = doc.getString("merchant") ?: "Unknown",
                        category = doc.getString("category") ?: "other",
                        source = doc.getString("source") ?: "sms",
                        timestamp = ts,
                        bank = doc.getString("bank") ?: ""
                    )
                }

                _state.value = _state.value.copy(isLoading = false, transactions = items)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun syncRecentSms(windowMs: Long = 60 * 60 * 1000L) {
        _state.value = _state.value.copy(isSyncing = true, syncResult = null)
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeout(20_000L) {
                        readAndSaveRecentSms(windowMs)
                    }
                }
                _state.value = _state.value.copy(isSyncing = false, syncResult = result)
                if (result.added > 0) load()
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                _state.value = _state.value.copy(
                    isSyncing = false,
                    syncResult = SyncResult(0, 0, 0, listOf("Timed out after 20s. Too many messages or slow network."))
                )
            } catch (e: Exception) {
                android.util.Log.e("HistoryVM", "Sync failed: ${e.javaClass.simpleName}: ${e.message}")
                _state.value = _state.value.copy(
                    isSyncing = false,
                    syncResult = SyncResult(0, 0, 0, listOf("Sync error: ${e.javaClass.simpleName}: ${e.message}"))
                )
            }
        }
    }

    fun clearSyncResult() {
        _state.value = _state.value.copy(syncResult = null)
    }

    private suspend fun readAndSaveRecentSms(windowMs: Long): SyncResult {
        val since = System.currentTimeMillis() - windowMs
        val smsUri = Uri.parse("content://sms/inbox")
        val projection = arrayOf("_id", "address", "body", "date")
        val selection = "date > ?"
        val selectionArgs = arrayOf(since.toString())

        val cursor = try {
            // LIMIT 200 to prevent scanning thousands of messages
            context.contentResolver.query(smsUri, projection, selection, selectionArgs, "date DESC LIMIT 200")
        } catch (e: SecurityException) {
            return SyncResult(0, 0, 0, listOf("Permission denied: ${e.message}. Please grant SMS permission and try again."))
        } ?: return SyncResult(0, 0, 0, listOf("ContentResolver returned null — SMS permission may be denied"))

        val debugMessages = mutableListOf<String>()
        var scanned = 0
        var added = 0
        var skipped = 0

        cursor.use {
            val idCol = it.getColumnIndex("_id")
            val addrCol = it.getColumnIndex("address")
            val bodyCol = it.getColumnIndex("body")
            val dateCol = it.getColumnIndex("date")

            while (it.moveToNext()) {
                val smsId = it.getLong(idCol)
                val address = it.getString(addrCol) ?: ""
                val body = it.getString(bodyCol) ?: ""
                val date = it.getLong(dateCol)
                scanned++

                val parsed = SmsParser.parse(body, address, date)
                debugMessages.add(
                    "[${if (parsed != null) "MATCH" else "skip"}] $address: ${body.take(80)}"
                )

                if (parsed != null) {
                    val docId = "sms_$smsId"
                    val isNew = smsRepo.save(parsed, docId)
                    if (isNew) added++ else skipped++
                }
            }
        }

        return SyncResult(scanned, added, skipped, debugMessages)
    }
}
