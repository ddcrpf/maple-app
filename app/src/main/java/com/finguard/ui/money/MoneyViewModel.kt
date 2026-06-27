package com.finguard.ui.money

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.mind.MindRepository
import com.finguard.data.persona.PersonaInsightGenerator
import com.finguard.data.sms.SmsParser
import com.finguard.data.sms.SmsTransactionRepository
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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class Transaction(
    val id: String,
    val amount: Double,
    val merchant: String,
    val category: String,
    val timestamp: Long,
    val type: String = "debit",  // "debit" | "credit"
    val bank: String = ""
)

sealed class ScanStatus {
    object Idle : ScanStatus()
    data class Scanning(val message: String = "Messages padh raha hoon...") : ScanStatus()
    data class Done(val summary: String) : ScanStatus()
    data class Error(val message: String) : ScanStatus()
}

data class MoneyState(
    val isLoading: Boolean = true,
    val transactions: List<Transaction> = emptyList(),
    val spendByCategory: Map<String, Double> = emptyMap(),
    val totalSpent: Double = 0.0,
    val monthlyBudget: Double = 0.0,
    val scanStatus: ScanStatus = ScanStatus.Idle
)

private data class RawSms(val body: String, val sender: String, val timestamp: Long)

@HiltViewModel
class MoneyViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val smsRepo: SmsTransactionRepository,
    private val mindRepository: MindRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(MoneyState())
    val state: StateFlow<MoneyState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val previousScanStatus = _state.value.scanStatus
            _state.value = _state.value.copy(isLoading = true)
            val uid = firebaseAuth.currentUser?.uid
            if (uid == null) {
                _state.value = buildState(emptyList(), 0.0, previousScanStatus)
                return@launch
            }
            val month = YearMonth.now().toString()
            val budget = loadBudget(uid, month)
            val transactions = loadTransactions(uid)
            _state.value = buildState(transactions, budget, previousScanStatus)
        }
    }

    fun startSmsScan() {
        viewModelScope.launch {
            _state.value = _state.value.copy(scanStatus = ScanStatus.Scanning())

            val rawMessages = withContext(Dispatchers.IO) { readInboxMessages() }

            if (rawMessages == null) {
                _state.value = _state.value.copy(scanStatus = ScanStatus.Error("Messages padh nahi paaya. Permission check karo."))
                return@launch
            }

            // Find salary credit to determine scan start date
            val salaryTimestamp = findSalaryCreditTimestamp(rawMessages)
            val fromTimestamp = salaryTimestamp ?: run {
                LocalDate.now()
                    .withDayOfMonth(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }

            val fromDate = Instant.ofEpochMilli(fromTimestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()

            _state.value = _state.value.copy(
                scanStatus = ScanStatus.Scanning("${fromDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))} se scan kar raha hoon...")
            )

            // Parse messages from salary date onward
            val relevant = rawMessages.filter { it.timestamp >= fromTimestamp }
            var savedCount = 0
            val newTransactions = mutableListOf<Transaction>()

            for (sms in relevant) {
                val parsed = SmsParser.parse(sms.body, sms.sender, sms.timestamp) ?: continue
                val docId = "sms_${sms.timestamp}_${parsed.amount.toLong()}_${parsed.type}"
                val isNew = smsRepo.save(parsed, docId)
                if (isNew) {
                    savedCount++
                    newTransactions.add(
                        Transaction(
                            id = docId,
                            amount = parsed.amount,
                            merchant = parsed.merchant,
                            category = parsed.category,
                            timestamp = parsed.timestamp,
                            type = parsed.type,
                            bank = parsed.bank
                        )
                    )
                }
            }

            // Merge new transactions with existing, deduplicate
            val existing = _state.value.transactions
            val combined = (existing + newTransactions)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }

            val fromDateStr = fromDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
            val summary = when {
                savedCount == 0 -> "Sab already up to date hai ($fromDateStr se)"
                else -> "$fromDateStr se aaj tak — $savedCount naye transactions mile"
            }

            _state.value = buildState(combined, _state.value.monthlyBudget, ScanStatus.Done(summary))

            val uid = firebaseAuth.currentUser?.uid
            if (uid != null && savedCount > 0) {
                viewModelScope.launch {
                    PersonaInsightGenerator.coldStartSeedIfEmpty(uid, combined, mindRepository)
                }
            }
        }
    }

    private fun readInboxMessages(): List<RawSms>? {
        return try {
            val uri = Uri.parse("content://sms/inbox")
            val cursor = context.contentResolver.query(
                uri,
                arrayOf("_id", "address", "body", "date"),
                null,
                null,
                "date ASC"
            ) ?: return null

            val list = mutableListOf<RawSms>()
            cursor.use {
                val bodyIdx = it.getColumnIndex("body")
                val addrIdx = it.getColumnIndex("address")
                val dateIdx = it.getColumnIndex("date")
                while (it.moveToNext()) {
                    val body = if (bodyIdx >= 0) it.getString(bodyIdx) ?: continue else continue
                    val sender = if (addrIdx >= 0) it.getString(addrIdx) ?: "" else ""
                    val date = if (dateIdx >= 0) it.getLong(dateIdx) else continue
                    list.add(RawSms(body, sender, date))
                }
            }
            list
        } catch (e: Exception) {
            null
        }
    }

    private fun findSalaryCreditTimestamp(messages: List<RawSms>): Long? {
        val zone = ZoneId.systemDefault()
        val threeMonthsAgo = LocalDate.now(zone).minusMonths(3)
            .atStartOfDay(zone).toInstant().toEpochMilli()

        return messages
            .asSequence()
            .filter { it.timestamp >= threeMonthsAgo }
            .filter { sms ->
                val b = sms.body.lowercase()
                (b.contains("credited") || b.contains("credit") || b.contains("received")) &&
                        !b.contains("otp") && !b.contains("credit card")
            }
            .mapNotNull { sms ->
                val amount = SmsParser.extractCreditAmount(sms.body) ?: return@mapNotNull null
                if (amount in SALARY_RANGE) sms.timestamp else null
            }
            .maxOrNull()
    }

    private suspend fun loadBudget(uid: String, month: String): Double {
        return try {
            val doc = firebaseFirestore
                .collection("users").document(uid)
                .collection("budgets").document(month)
                .get().await()
            doc.getDouble("monthlyBudget") ?: doc.getDouble("totalBudget") ?: 0.0
        } catch (e: Exception) {
            0.0
        }
    }

    private suspend fun loadTransactions(uid: String): List<Transaction> {
        return try {
            val docs = firebaseFirestore
                .collection("users").document(uid)
                .collection("transactions")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(120)
                .get().await()
            docs.documents.mapNotNull { doc ->
                val ts = doc.getTimestamp("timestamp")?.toDate()?.time
                    ?: doc.getLong("timestamp")
                    ?: return@mapNotNull null
                Transaction(
                    id = doc.id,
                    amount = doc.getDouble("amount") ?: 0.0,
                    merchant = doc.getString("merchant") ?: doc.getString("name") ?: "Unknown",
                    category = doc.getString("category") ?: "other",
                    timestamp = ts,
                    type = doc.getString("type") ?: "debit",
                    bank = doc.getString("bank") ?: ""
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun buildState(
        transactions: List<Transaction>,
        budget: Double,
        scanStatus: ScanStatus = ScanStatus.Idle
    ): MoneyState {
        val debits = transactions.filter { it.type == "debit" }
        val spendByCategory = debits
            .groupBy { it.category }
            .mapValues { (_, txns) -> txns.sumOf { it.amount } }
        val totalSpent = debits.sumOf { it.amount }
        return MoneyState(
            isLoading = false,
            transactions = transactions,
            spendByCategory = spendByCategory,
            totalSpent = totalSpent,
            monthlyBudget = budget,
            scanStatus = scanStatus
        )
    }

    companion object {
        private val SALARY_RANGE = 55_000.0..70_000.0
    }
}
