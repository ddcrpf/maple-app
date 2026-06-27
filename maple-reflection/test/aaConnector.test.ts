import * as fs from "fs";
import * as path from "path";
import { AaTransaction, AaClient, syncAaTransactionsForUser } from "../src/aaConnector";

const fixtures: AaTransaction[] = JSON.parse(
  fs.readFileSync(path.join(__dirname, "fixtures", "aa_transactions.json"), "utf-8")
);

class FakeAaClient implements AaClient {
  constructor(private txns: AaTransaction[]) {}
  async getTransactions(): Promise<AaTransaction[]> {
    return this.txns;
  }
}

// Minimal Firestore stub (reuses pattern from calendarConnector test)
class FakeCollection {
  private docs = new Map<string, Record<string, unknown>>();

  doc(id: string) {
    const self = this;
    return {
      set(data: Record<string, unknown>, _opts?: unknown) {
        self.docs.set(id, data);
        return Promise.resolve();
      },
      get() { return Promise.resolve({ data: () => self.docs.get(id) }); },
    };
  }

  where() { return this; }
  orderBy() { return this; }
  limit() { return this; }
  get() {
    return Promise.resolve({
      docs: [...this.docs.entries()].map(([, data]) => ({ data: () => data })),
    });
  }
}

class FakeFirestore {
  private collections = new Map<string, FakeCollection>();

  collection(path: string): FakeCollection {
    if (!this.collections.has(path)) this.collections.set(path, new FakeCollection());
    return this.collections.get(path)!;
  }

  doc(path: string) {
    const parts = path.split("/");
    const collPath = parts.slice(0, -1).join("/");
    const docId = parts[parts.length - 1];
    return this.collection(collPath).doc(docId);
  }

  batch() {
    const ops: Array<() => Promise<void>> = [];
    return {
      set: (ref: ReturnType<FakeCollection["doc"]>, data: Record<string, unknown>, opts?: unknown) => {
        ops.push(() => ref.set(data, opts) as Promise<void>);
      },
      commit: () => Promise.all(ops.map((op) => op())),
    };
  }
}

describe("syncAaTransactionsForUser — fixture data", () => {
  test("filters out CREDIT transactions, writes only DEBIT", async () => {
    const db = new FakeFirestore() as unknown as import("firebase-admin").firestore.Firestore;
    const client = new FakeAaClient(fixtures);
    const result = await syncAaTransactionsForUser(db, client, "uid1");
    const debits = fixtures.filter((t) => t.type === "DEBIT");
    expect(result.fetched).toBe(debits.length);
    expect(result.written + result.deduped).toBe(debits.length);
  });

  test("de-duplicates transaction with same amount, merchant, and timestamp within 24h", async () => {
    const db = new FakeFirestore() as unknown as import("firebase-admin").firestore.Firestore;
    const client = new FakeAaClient(fixtures);
    const result = await syncAaTransactionsForUser(db, client, "uid1");
    // aa_txn_001 and aa_txn_005 are both Swiggy ₹499 within 24h — one should be deduped
    expect(result.deduped).toBeGreaterThanOrEqual(1);
  });

  test("written + deduped = total debit count", async () => {
    const db = new FakeFirestore() as unknown as import("firebase-admin").firestore.Firestore;
    const client = new FakeAaClient(fixtures);
    const result = await syncAaTransactionsForUser(db, client, "uid1");
    const debits = fixtures.filter((t) => t.type === "DEBIT");
    expect(result.written + result.deduped).toBe(debits.length);
  });

  test("de-dups against existing SMS transactions in Firestore", async () => {
    const db = new FakeFirestore() as unknown as import("firebase-admin").firestore.Firestore;
    // Pre-seed an existing SMS Swiggy 499 transaction at aa_txn_001 timestamp
    const col = db.collection("users/uid2/transactions") as unknown as FakeCollection;
    col.doc("sms_existing").set({
      amount: 499,
      merchant: "swiggy",
      timestamp: { toMillis: () => fixtures[0].timestamp },
    } as unknown as Record<string, unknown>);

    const client = new FakeAaClient([fixtures[0]]);
    const result = await syncAaTransactionsForUser(db, client, "uid2");
    expect(result.deduped).toBe(1);
    expect(result.written).toBe(0);
  });

  test("returns 0/0/0 when no transactions provided", async () => {
    const db = new FakeFirestore() as unknown as import("firebase-admin").firestore.Firestore;
    const client = new FakeAaClient([]);
    const result = await syncAaTransactionsForUser(db, client, "uid1");
    expect(result.fetched).toBe(0);
    expect(result.written).toBe(0);
    expect(result.deduped).toBe(0);
  });
});
