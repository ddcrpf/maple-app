import * as admin from "firebase-admin";
import { isDuplicate, NormalizedTransaction } from "./receiptParser";

// Account Aggregator connector — integrates Setu or Finvu sandbox.
// Normalizes AA financial data into the same transactions schema as SMS/Gmail.

export interface AaTransaction {
  id: string;
  amount: number;
  currency: string;
  merchant: string;
  category: string | null;
  type: "DEBIT" | "CREDIT";
  timestamp: number;
  mode: string;
  narration: string;
}

export interface AaClient {
  // Fetch linked account transactions. In sandbox: returns fixture data.
  getTransactions(fromDate: Date, toDate: Date): Promise<AaTransaction[]>;
}

function aaToNormalizedTransaction(txn: AaTransaction): NormalizedTransaction {
  const category = (txn.category ?? inferCategory(txn.narration, txn.merchant)).toLowerCase();
  return {
    id: `aa_${txn.id}`,
    amount: txn.amount,
    merchant: (txn.merchant || txn.narration.slice(0, 30)).toLowerCase(),
    category,
    bank: "account_aggregator",
    type: "debit",
    source: "aa",
    timestamp: txn.timestamp,
    raw: txn.narration,
    orderId: null,
    items: [],
  };
}

function inferCategory(narration: string, merchant: string): string {
  const combined = (narration + " " + merchant).toLowerCase();
  if (combined.includes("swiggy") || combined.includes("zomato") || combined.includes("food")) return "foodDelivery";
  if (combined.includes("amazon") || combined.includes("flipkart") || combined.includes("myntra")) return "personal";
  if (combined.includes("ola") || combined.includes("uber") || combined.includes("metro")) return "transport";
  if (combined.includes("grocery") || combined.includes("blinkit") || combined.includes("dmart")) return "groceries";
  if (combined.includes("electricity") || combined.includes("bill")) return "electricity";
  if (combined.includes("netflix") || combined.includes("spotify") || combined.includes("prime")) return "subscriptions";
  return "personal";
}

async function fetchExistingTransactions(
  db: admin.firestore.Firestore,
  uid: string
): Promise<Array<{ amount: number; merchant: string; timestamp: number }>> {
  const cutoff = admin.firestore.Timestamp.fromDate(new Date(Date.now() - 30 * 24 * 60 * 60 * 1000));
  const snap = await db.collection(`users/${uid}/transactions`)
    .where("timestamp", ">=", cutoff)
    .limit(300)
    .get();
  return snap.docs.map((d) => {
    const data = d.data();
    return {
      amount: data.amount as number,
      merchant: (data.merchant as string) ?? "",
      timestamp: (data.timestamp as admin.firestore.Timestamp)?.toMillis() ?? 0,
    };
  });
}

export async function syncAaTransactionsForUser(
  db: admin.firestore.Firestore,
  aaClient: AaClient,
  uid: string
): Promise<{ fetched: number; written: number; deduped: number }> {
  const toDate = new Date();
  const fromDate = new Date(Date.now() - 30 * 24 * 60 * 60 * 1000);

  const [aaTxns, existing] = await Promise.all([
    aaClient.getTransactions(fromDate, toDate),
    fetchExistingTransactions(db, uid),
  ]);

  const debits = aaTxns.filter((t) => t.type === "DEBIT");
  let deduped = 0;
  const toWrite: NormalizedTransaction[] = [];

  for (const txn of debits) {
    const normalized = aaToNormalizedTransaction(txn);
    if (isDuplicate(normalized, existing)) {
      deduped++;
    } else {
      toWrite.push(normalized);
      existing.push({ amount: normalized.amount, merchant: normalized.merchant, timestamp: normalized.timestamp });
    }
  }

  if (toWrite.length > 0) {
    const batch = db.batch();
    for (const txn of toWrite) {
      const ref = db.doc(`users/${uid}/transactions/${txn.id}`);
      batch.set(ref, {
        ...txn,
        timestamp: admin.firestore.Timestamp.fromMillis(txn.timestamp),
      }, { merge: true });
    }
    await batch.commit();
  }

  console.log(`uid=${uid}: AA sync — fetched=${debits.length}, written=${toWrite.length}, deduped=${deduped}`);
  return { fetched: debits.length, written: toWrite.length, deduped };
}
