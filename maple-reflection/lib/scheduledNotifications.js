"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.buildSalaryDayPayload = buildSalaryDayPayload;
exports.buildWeeklyPulsePayload = buildWeeklyPulsePayload;
exports.buildBudgetWarningPayload = buildBudgetWarningPayload;
exports.selectSalaryDayUsers = selectSalaryDayUsers;
exports.selectBudgetWarningUsers = selectBudgetWarningUsers;
exports.sendFcmPayload = sendFcmPayload;
function buildSalaryDayPayload(user) {
    return {
        token: user.fcmToken,
        type: "SALARY_DAY",
        title: "Fresh start",
        body: "Budget reset for the new cycle. You're back to full.",
    };
}
function buildWeeklyPulsePayload(user) {
    return {
        token: user.fcmToken,
        type: "WEEKLY_PULSE",
        title: "Weekly check-in",
        body: "Take a look at how the week went.",
    };
}
function buildBudgetWarningPayload(user, spendFraction) {
    const pct = Math.round(spendFraction * 100);
    return {
        token: user.fcmToken,
        type: "BUDGET_WARNING",
        title: "Heads up",
        body: `You've used ${pct}% of your budget this month.`,
    };
}
function selectSalaryDayUsers(users, todayDayOfMonth) {
    return users.filter((u) => u.fcmToken && u.salaryDay === todayDayOfMonth);
}
function selectBudgetWarningUsers(users, warningThreshold = 0.8) {
    return users.filter((u) => {
        var _a;
        if (!u.fcmToken || !u.totalBudget || u.totalBudget === 0)
            return false;
        const fraction = ((_a = u.totalSpent) !== null && _a !== void 0 ? _a : 0) / u.totalBudget;
        return fraction >= warningThreshold;
    });
}
async function sendFcmPayload(payload, messaging) {
    await messaging.send({
        token: payload.token,
        data: {
            type: payload.type,
            title: payload.title,
            body: payload.body,
        },
        android: {
            priority: "high",
        },
    });
}
//# sourceMappingURL=scheduledNotifications.js.map