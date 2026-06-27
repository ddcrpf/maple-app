import * as admin from "firebase-admin";

export type NotificationType = "SALARY_DAY" | "WEEKLY_PULSE" | "BUDGET_WARNING";

export interface FcmPayload {
  token: string;
  type: NotificationType;
  title: string;
  body: string;
}

export interface UserRecord {
  uid: string;
  fcmToken: string;
  salaryDay: number;
  salary: number;
  totalSpent?: number;
  totalBudget?: number;
}

export function buildSalaryDayPayload(user: UserRecord): FcmPayload {
  return {
    token: user.fcmToken,
    type: "SALARY_DAY",
    title: "Fresh start",
    body: "Budget reset for the new cycle. You're back to full.",
  };
}

export function buildWeeklyPulsePayload(user: UserRecord): FcmPayload {
  return {
    token: user.fcmToken,
    type: "WEEKLY_PULSE",
    title: "Weekly check-in",
    body: "Take a look at how the week went.",
  };
}

export function buildBudgetWarningPayload(
  user: UserRecord,
  spendFraction: number
): FcmPayload {
  const pct = Math.round(spendFraction * 100);
  return {
    token: user.fcmToken,
    type: "BUDGET_WARNING",
    title: "Heads up",
    body: `You've used ${pct}% of your budget this month.`,
  };
}

export function selectSalaryDayUsers(
  users: UserRecord[],
  todayDayOfMonth: number
): UserRecord[] {
  return users.filter(
    (u) => u.fcmToken && u.salaryDay === todayDayOfMonth
  );
}

export function selectBudgetWarningUsers(
  users: UserRecord[],
  warningThreshold = 0.8
): UserRecord[] {
  return users.filter((u) => {
    if (!u.fcmToken || !u.totalBudget || u.totalBudget === 0) return false;
    const fraction = (u.totalSpent ?? 0) / u.totalBudget;
    return fraction >= warningThreshold;
  });
}

export async function sendFcmPayload(
  payload: FcmPayload,
  messaging: admin.messaging.Messaging
): Promise<void> {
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
