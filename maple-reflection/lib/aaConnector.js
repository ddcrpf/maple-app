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
exports.syncAaTransactionsForUser = syncAaTransactionsForUser;
const admin = __importStar(require("firebase-admin"));
const receiptParser_1 = require("./receiptParser");
function aaToNormalizedTransaction(txn) {
    var _a;
    const category = ((_a = txn.category) !== null && _a !== void 0 ? _a : inferCategory(txn.narration, txn.merchant)).toLowerCase();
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
function inferCategory(narration, merchant) {
    const combined = (narration + " " + merchant).toLowerCase();
    if (combined.includes("swiggy") || combined.includes("zomato") || combined.includes("food"))
        return "foodDelivery";
    if (combined.includes("amazon") || combined.includes("flipkart") || combined.includes("myntra"))
        return "personal";
    if (combined.includes("ola") || combined.includes("uber") || combined.includes("metro"))
        return "transport";
    if (combined.includes("grocery") || combined.includes("blinkit") || combined.includes("dmart"))
        return "groceries";
    if (combined.includes("electricity") || combined.includes("bill"))
        return "electricity";
    if (combined.includes("netflix") || combined.includes("spotify") || combined.includes("prime"))
        return "subscriptions";
    return "personal";
}
async function fetchExistingTransactions(db, uid) {
    const cutoff = admin.firestore.Timestamp.fromDate(new Date(Date.now() - 30 * 24 * 60 * 60 * 1000));
    const snap = await db.collection(`users/${uid}/transactions`)
        .where("timestamp", ">=", cutoff)
        .limit(300)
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
async function syncAaTransactionsForUser(db, aaClient, uid) {
    const toDate = new Date();
    const fromDate = new Date(Date.now() - 30 * 24 * 60 * 60 * 1000);
    const [aaTxns, existing] = await Promise.all([
        aaClient.getTransactions(fromDate, toDate),
        fetchExistingTransactions(db, uid),
    ]);
    const debits = aaTxns.filter((t) => t.type === "DEBIT");
    let deduped = 0;
    const toWrite = [];
    for (const txn of debits) {
        const normalized = aaToNormalizedTransaction(txn);
        if ((0, receiptParser_1.isDuplicate)(normalized, existing)) {
            deduped++;
        }
        else {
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
//# sourceMappingURL=aaConnector.js.map