import * as fs from "fs";
import * as path from "path";
import { parseReceiptEmail, receiptToTransaction, isDuplicate, RawEmail } from "../src/receiptParser";

function loadFixture(name: string): string {
  return fs.readFileSync(path.join(__dirname, "fixtures", name), "utf-8");
}

function makeEmail(fixtureName: string, overrides: Partial<RawEmail> = {}): RawEmail {
  const raw = loadFixture(fixtureName);
  const senderMatch = raw.match(/^From:\s*(.+)$/m);
  const subjectMatch = raw.match(/^Subject:\s*(.+)$/m);
  return {
    id: `email_${fixtureName}`,
    sender: senderMatch?.[1]?.trim() ?? "",
    subject: subjectMatch?.[1]?.trim() ?? "",
    body: raw,
    receivedAt: Date.now(),
    ...overrides,
  };
}

// --- parse: Swiggy ---

describe("parseReceiptEmail — Swiggy", () => {
  const email = makeEmail("swiggy_receipt.txt");
  const receipt = parseReceiptEmail(email);

  test("identifies merchant as swiggy", () => {
    expect(receipt?.merchant).toBe("swiggy");
  });

  test("extracts total amount (largest amount = 512)", () => {
    expect(receipt?.amount).toBe(512);
  });

  test("category is foodDelivery", () => {
    expect(receipt?.category).toBe("foodDelivery");
  });

  test("extracts order ID", () => {
    expect(receipt?.orderId).toBeTruthy();
    expect(receipt?.orderId).toContain("OD-2026062300123");
  });

  test("extracts items list", () => {
    expect((receipt?.items.length ?? 0)).toBeGreaterThan(0);
  });
});

// --- parse: Zomato ---

describe("parseReceiptEmail — Zomato", () => {
  const email = makeEmail("zomato_receipt.txt");
  const receipt = parseReceiptEmail(email);

  test("identifies merchant as zomato", () => {
    expect(receipt?.merchant).toBe("zomato");
  });

  test("extracts grand total of 470", () => {
    expect(receipt?.amount).toBe(470);
  });

  test("category is foodDelivery", () => {
    expect(receipt?.category).toBe("foodDelivery");
  });

  test("extracts order ID containing ZMT", () => {
    expect(receipt?.orderId).toBeTruthy();
    expect(receipt?.orderId).toContain("ZMT");
  });
});

// --- parse: Amazon ---

describe("parseReceiptEmail — Amazon", () => {
  const email = makeEmail("amazon_receipt.txt");
  const receipt = parseReceiptEmail(email);

  test("identifies merchant as amazon", () => {
    expect(receipt?.merchant).toBe("amazon");
  });

  test("extracts total of 1599", () => {
    expect(receipt?.amount).toBe(1599);
  });

  test("category is personal", () => {
    expect(receipt?.category).toBe("personal");
  });

  test("extracts items starting with dash", () => {
    expect((receipt?.items.length ?? 0)).toBeGreaterThan(0);
    expect(receipt?.items[0]).toContain("boAt");
  });
});

// --- parse: Instamart ---

describe("parseReceiptEmail — Instamart", () => {
  const email = makeEmail("instamart_receipt.txt");
  const receipt = parseReceiptEmail(email);

  test("identifies merchant as instamart", () => {
    expect(receipt?.merchant).toBe("instamart");
  });

  test("extracts subtotal (largest amount = 282; discount not subtracted)", () => {
    expect(receipt?.amount).toBe(282);
  });

  test("category is groceries", () => {
    expect(receipt?.category).toBe("groceries");
  });
});

// --- receiptToTransaction ---

describe("receiptToTransaction", () => {
  const email = makeEmail("swiggy_receipt.txt");
  const receipt = parseReceiptEmail(email)!;
  const txn = receiptToTransaction(receipt);

  test("id is prefixed gmail_", () => {
    expect(txn.id).toMatch(/^gmail_/);
  });

  test("source is gmail", () => {
    expect(txn.source).toBe("gmail");
  });

  test("type is debit", () => {
    expect(txn.type).toBe("debit");
  });

  test("amount and merchant match receipt", () => {
    expect(txn.amount).toBe(receipt.amount);
    expect(txn.merchant).toBe(receipt.merchant);
  });
});

// --- isDuplicate ---

describe("isDuplicate", () => {
  const email = makeEmail("swiggy_receipt.txt");
  const receipt = parseReceiptEmail(email)!;
  const txn = receiptToTransaction(receipt);
  const now = txn.timestamp;

  test("detects duplicate when SMS has same merchant + amount within 24h", () => {
    const existing = [{ amount: 512, merchant: "swiggy", timestamp: now - 3600_000 }];
    expect(isDuplicate(txn, existing)).toBe(true);
  });

  test("not duplicate when amount differs by more than 5%", () => {
    const existing = [{ amount: 400, merchant: "swiggy", timestamp: now }];
    expect(isDuplicate(txn, existing)).toBe(false);
  });

  test("not duplicate when timestamp differs by more than 24h", () => {
    const existing = [{ amount: 512, merchant: "swiggy", timestamp: now - 25 * 3600_000 }];
    expect(isDuplicate(txn, existing)).toBe(false);
  });

  test("not duplicate when merchant does not match", () => {
    const existing = [{ amount: 512, merchant: "zomato", timestamp: now }];
    expect(isDuplicate(txn, existing)).toBe(false);
  });

  test("returns false when existing list is empty", () => {
    expect(isDuplicate(txn, [])).toBe(false);
  });
});

// --- unknown sender rejected ---

describe("parseReceiptEmail — unknown sender", () => {
  test("returns null for non-receipt email", () => {
    const email: RawEmail = {
      id: "unknown",
      sender: "newsletter@somesite.com",
      subject: "Weekly newsletter",
      body: "Here are this week's top articles...",
      receivedAt: Date.now(),
    };
    expect(parseReceiptEmail(email)).toBeNull();
  });
});
