"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.syncGmailReceiptsForUser = syncGmailReceiptsForUser;
const admin = __importStar(require("firebase-admin"));
const receiptParser_1 = require("./receiptParser");
// Receipt email search queries for each merchant.
const RECEIPT_QUERIES = [
    "from:noreply@swiggy.in subject:order",
    "from:noreply@zomato.com subject:order",
    "from:order-update@amazon.in",
    "from:noreply@instamartapp.com",
];
async function fetchExistingTransactions(db, uid) {
    const cutoff = admin.firestore.Timestamp.fromDate(new Date(Date.now() - 30 * 24 * 60 * 60 * 1000));
    const snap = await db.collection(`users/${uid}/transactions`)
        .where("timestamp", ">=", cutoff)
        .limit(200)
        .get();
    return snap.docs.map((d) => {
        var _a, _b, _c;
        const data = d.data();
        return {
            amount: data.amount,
            merchant: (_a = data.merchant) !== null && _a !== void 0 ? _a : "",
            timestamp: (_c = (_b = data.timestamp) === null || _b === void 0 ? void 0 : _b.toMillis()) !== null && _c !== void 0 ? _c : 0,
        };
    });
}
async function writeTransactions(db, uid, transactions) {
    if (transactions.length === 0)
        return 0;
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
async function syncGmailReceiptsForUser(db, gmail, uid) {
    const existing = await fetchExistingTransactions(db, uid);
    const seenEmailIds = new Set();
    const toWrite = [];
    let fetched = 0;
    let deduped = 0;
    for (const query of RECEIPT_QUERIES) {
        const messages = await gmail.searchMessages(query, 20);
        for (const { id } of messages) {
            if (seenEmailIds.has(id))
                continue;
            seenEmailIds.add(id);
            try {
                const email = await gmail.getMessage(id);
                const receipt = (0, receiptParser_1.parseReceiptEmail)(email);
                if (!receipt)
                    continue;
                fetched++;
                const txn = (0, receiptParser_1.receiptToTransaction)(receipt);
                if ((0, receiptParser_1.isDuplicate)(txn, existing)) {
                    deduped++;
                    continue;
                }
                toWrite.push(txn);
            }
            catch (e) {
                console.warn(`uid=${uid}: failed to process email ${id}:`, e);
            }
        }
    }
    const written = await writeTransactions(db, uid, toWrite);
    console.log(`uid=${uid}: Gmail sync — fetched=${fetched}, written=${written}, deduped=${deduped}`);
    return { fetched, written, deduped };
}
//# sourceMappingURL=gmailConnector.js.map