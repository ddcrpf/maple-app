package com.finguard.data.ladder

object ActionLadder {

    val DEFAULT_RUNG: ActionRung = ActionRung.SUGGEST

    fun rungFor(action: LadderAction): ActionRung = action.rung

    fun requiresUserConfirm(action: LadderAction): Boolean =
        action.rung == ActionRung.ACT_WITH_CONFIRM

    fun isAutonomous(action: LadderAction): Boolean =
        action.rung == ActionRung.ACT_AND_REPORT

    fun canActAutonomously(action: LadderAction): Boolean =
        action.rung == ActionRung.ACT_AND_REPORT && action.reversible

    fun allActAndReportActionsAreReversible(): Boolean =
        LadderAction.entries.filter { it.rung == ActionRung.ACT_AND_REPORT }.all { it.reversible }
}
