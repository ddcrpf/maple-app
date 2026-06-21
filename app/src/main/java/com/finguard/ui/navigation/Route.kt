package com.finguard.ui.navigation

object Route {
    // Maple main nav
    const val HOME = "home"
    const val MONEY = "money"
    const val MAPLE_VOICE = "maple_voice"
    const val GROW = "grow"
    const val YOU = "you"

    // Onboarding flow
    const val ONBOARDING = "onboarding"
    const val PAYSLIP_UPLOAD = "payslip_upload"
    const val BUDGET_SETUP = "budget_setup?inHandSalary={inHandSalary}"

    // Transactions
    const val ADD_TRANSACTION = "add_transaction"

    // Intelligence layer
    const val WHAT_MAPLE_KNOWS = "what_maple_knows"

    // Legacy routes (kept for existing deep links / back-compat)
    const val DASHBOARD = "home"  // alias — DASHBOARD now maps to Home
    const val GUARD = "guard"
    const val GOALS = "goals"
    const val HABITS = "habits"

    fun budgetSetup(inHandSalary: Double) = "budget_setup?inHandSalary=$inHandSalary"
}
