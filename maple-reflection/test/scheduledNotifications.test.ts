import {
  buildSalaryDayPayload,
  buildWeeklyPulsePayload,
  buildBudgetWarningPayload,
  selectSalaryDayUsers,
  selectBudgetWarningUsers,
  UserRecord,
} from "../src/scheduledNotifications";

const makeUser = (overrides: Partial<UserRecord> = {}): UserRecord => ({
  uid: "uid1",
  fcmToken: "token-abc",
  salaryDay: 1,
  salary: 50000,
  totalSpent: 0,
  totalBudget: 40000,
  ...overrides,
});

describe("selectSalaryDayUsers", () => {
  test("selects user whose salaryDay matches today", () => {
    const users = [makeUser({ salaryDay: 1 }), makeUser({ salaryDay: 15, uid: "uid2" })];
    const result = selectSalaryDayUsers(users, 1);
    expect(result).toHaveLength(1);
    expect(result[0].uid).toBe("uid1");
  });

  test("excludes users with no fcmToken", () => {
    const users = [makeUser({ salaryDay: 1, fcmToken: "" })];
    const result = selectSalaryDayUsers(users, 1);
    expect(result).toHaveLength(0);
  });

  test("returns empty when no salary day matches", () => {
    const users = [makeUser({ salaryDay: 15 })];
    const result = selectSalaryDayUsers(users, 1);
    expect(result).toHaveLength(0);
  });
});

describe("selectBudgetWarningUsers", () => {
  test("selects users at or above 80% threshold", () => {
    const users = [
      makeUser({ uid: "uid1", totalSpent: 32000, totalBudget: 40000 }), // 80%
      makeUser({ uid: "uid2", totalSpent: 30000, totalBudget: 40000 }), // 75%
    ];
    const result = selectBudgetWarningUsers(users);
    expect(result).toHaveLength(1);
    expect(result[0].uid).toBe("uid1");
  });

  test("excludes users with zero budget", () => {
    const users = [makeUser({ totalBudget: 0, totalSpent: 0 })];
    const result = selectBudgetWarningUsers(users);
    expect(result).toHaveLength(0);
  });

  test("respects custom threshold", () => {
    const users = [makeUser({ totalSpent: 70000, totalBudget: 100000 })]; // 70%
    expect(selectBudgetWarningUsers(users, 0.7)).toHaveLength(1);
    expect(selectBudgetWarningUsers(users, 0.8)).toHaveLength(0);
  });
});

describe("buildSalaryDayPayload", () => {
  test("type is SALARY_DAY", () => {
    const payload = buildSalaryDayPayload(makeUser());
    expect(payload.type).toBe("SALARY_DAY");
  });

  test("token matches user token", () => {
    const user = makeUser({ fcmToken: "tok-xyz" });
    expect(buildSalaryDayPayload(user).token).toBe("tok-xyz");
  });

  test("title and body are non-empty", () => {
    const payload = buildSalaryDayPayload(makeUser());
    expect(payload.title.length).toBeGreaterThan(0);
    expect(payload.body.length).toBeGreaterThan(0);
  });
});

describe("buildWeeklyPulsePayload", () => {
  test("type is WEEKLY_PULSE", () => {
    expect(buildWeeklyPulsePayload(makeUser()).type).toBe("WEEKLY_PULSE");
  });
});

describe("buildBudgetWarningPayload", () => {
  test("type is BUDGET_WARNING", () => {
    expect(buildBudgetWarningPayload(makeUser(), 0.85).type).toBe("BUDGET_WARNING");
  });

  test("body includes spend percentage", () => {
    const payload = buildBudgetWarningPayload(makeUser(), 0.85);
    expect(payload.body).toContain("85%");
  });
});
