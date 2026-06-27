package com.finguard.data.ladder

enum class ActionRung { NOTICE, SUGGEST, ACT_WITH_CONFIRM, ACT_AND_REPORT }

enum class LadderAction(val rung: ActionRung, val reversible: Boolean) {
    OBSERVE_SPENDING_PATTERN(ActionRung.NOTICE, true),
    SEND_NUDGE(ActionRung.SUGGEST, true),
    TRIGGER_GUARD_PROMPT(ActionRung.SUGGEST, true),
    DEFER_PURCHASE(ActionRung.SUGGEST, true),
    CORRECT_FACT(ActionRung.ACT_WITH_CONFIRM, true),
    DELETE_FACT(ActionRung.ACT_WITH_CONFIRM, false),
    LOG_VERDICT(ActionRung.ACT_AND_REPORT, true),
    RECORD_TRANSACTION(ActionRung.ACT_AND_REPORT, true)
}
