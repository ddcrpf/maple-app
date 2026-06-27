import * as admin from "firebase-admin";
import { parseReceiptEmail, receiptToTransaction, isDuplicate, RawEmail, NormalizedTransaction } from "./receiptParser";

// Receipt email search queries for each merchant.
const RECEIPT_QUERIES = [
  "from:noreply@swiggy.in subject:order",
  "from:noreply@zomato.com subject:order",
  "from:order-update@amazon.in",
  "from:noreply@instamartapp.com",
];

export interface GmailClient {
  searchMessages(query: string, maxResults?: number): Promise<Array<{ id: string }>>;
  getMessage(messageId: string): Promise<RawEmail>;
}

export interface OAuthTokenStore {
  getRefreshToken(uid: string): Promise<string | null>;
}

async function fetchExistingTransactions(
  db: admin.firestore.Firestore,
  uid: string
): Promise<Array<{ amount: number; merchant: string; timestamp: number }>> {
  const cutoff = admin.firestore.Timestamp.fromDate(new Date(Date.now() - 30 * 24 * 60 * 60 * 1000));
  const snap = await db.collection(`users/${uid}/transactions`)
    .where("timestamp", ">=", cutoff)
    .limit(200)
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

async function writeTransactions(
  db: admin.firestore.Firestore,
  uid: string,
  transactions: NormalizedTransaction[]
): Promise<number> {
  if (transactions.length === 0) return 0;
  const batch = db.batch();
  for (const txn of transactions) {
    const ref = db.doc(`users/${uid}/transactions/${txn.id}`);
    batch.set(ref, {
      ...txn,
      timestamp: admin.firestore.Timestamp.fromMillis(txn.timestamp),
    }, { merge: true });
  }
  await batch.commit();
  return transactions.length;
}

export async function syncGmailReceiptsForUser(
  db: admin.firestore.Firestore,
  gmail: GmailClient,
  uid: string
): Promise<{ fetched: number; written: number; deduped: number }> {
  const existing = await fetchExistingTransactions(db, uid);
  const seenEmailIds = new Set<string>();
  const toWrite: NormalizedTransaction[] = [];
  let fetched = 0;
  let deduped = 0;

  for (const query of RECEIPT_QUERIES) {
    const messages = await gmail.searchMessages(query, 20);
    for (const { id } of messages) {
      if (seenEmailIds.has(id)) continue;
      seenEmailIds.add(id);
      try {
        const email = await gmail.getMessage(id);
        const receipt = parseReceiptEmail(email);
        if (!receipt) continue;
        fetched++;
        const txn = receiptToTransaction(receipt);
        if (isDuplicate(txn, existing)) {
          deduped++;
          continue;
        }
        toWrite.push(txn);
      } catch (e) {
        console.warn(`uid=${uid}: failed to process email ${id}:`, e);
      }
    }
  }

  const written = await writeTransactions(db, uid, toWrite);
  console.log(`uid=${uid}: Gmail sync — fetched=${fetched}, written=${written}, deduped=${deduped}`);
  return { fetched, written, deduped };
}
