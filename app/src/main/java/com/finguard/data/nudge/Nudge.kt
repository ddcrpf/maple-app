package com.finguard.data.nudge

import com.google.firebase.Timestamp

enum class NudgeType {
    BUDGET_THRESHOLD, APP_OPEN, SALARY_DAY, WEEKLY_PULSE, PRE_EMPTIVE
}

enum class NudgeOutcome {
    UNKNOWN, ACTED, IGNORED
}

data class Nudge(
    val id: String = "",
    val type: NudgeType = NudgeType.BUDGET_THRESHOLD,
    val payload: String = "",
    val sentAt: Timestamp = Timestamp.now(),
    val outcome: NudgeOutcome = NudgeOutcome.UNKNOWN
)
