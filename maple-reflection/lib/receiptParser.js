"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.parseReceiptEmail = parseReceiptEmail;
exports.receiptToTransaction = receiptToTransaction;
exports.isDuplicate = isDuplicate;
// Amount patterns: ₹1,234.00  or  Rs. 1234  or  INR 1,234
const AMOUNT_RE = /(?:₹|Rs\.?|INR)\s*([\d,]+(?:\.\d{2})?)/gi;
function parseAmounts(text) {
    const amounts = [];
    let m;
    AMOUNT_RE.lastIndex = 0;
    while ((m = AMOUNT_RE.exec(text)) !== null) {
        const v = parseFloat(m[1].replace(/,/g, ""));
        if (!isNaN(v) && v > 0)
            amounts.push(v);
    }
    return amounts;
}
function largestAmount(text) {
    const amounts = parseAmounts(text);
    return amounts.length > 0 ? Math.max(...amounts) : null;
}
function detectMerchant(sender, subject) {
    const combined = (sender + " " + subject).toLowerCase();
    if (combined.includes("swiggy"))
        return "swiggy";
    if (combined.includes("zomato"))
        return "zomato";
    if (combined.includes("amazon"))
        return "amazon";
    if (combined.includes("instamart") || combined.includes("swiggy instamart"))
        return "instamart";
    return "unknown";
}
function extractItems(text, merchant) {
    const items = [];
    if (merchant === "swiggy" || merchant === "zomato" || merchant === "instamart") {
        const lines = text.split("\n");
        for (const line of lines) {
            const trimmed = line.trim();
            // Lines like "2x Butter Chicken   ₹340" or "1 x Paneer Tikka  Rs. 220"
            const itemMatch = trimmed.match(/^(\d+)\s*x?\s+(.+?)\s+(?:₹|Rs\.?|INR)/i);
            if (itemMatch && trimmed.length < 80) {
                items.push(`${itemMatch[1]}x ${itemMatch[2].trim()}`);
            }
        }
    }
    if (merchant === "amazon") {
        const lines = text.split("\n");
        for (const line of lines) {
            const trimmed = line.trim();
            if (trimmed.startsWith("- ") && trimmed.length < 100) {
                items.push(trimmed.slice(2).trim());
            }
        }
    }
    return items.slice(0, 10);
}
function extractOrderId(text) {
    var _a;
    const patterns = [
        /Order\s*(?:ID|#|No\.?)\s*[:\s]?\s*([A-Z0-9\-]+)/i,
        /(?:OD|ORD|AMZ)[A-Z0-9\-]{8,}/,
    ];
    for (const re of patterns) {
        const m = text.match(re);
        if (m)
            return (_a = m[1]) !== null && _a !== void 0 ? _a : m[0];
    }
    return null;
}
function merchantToCategory(merchant) {
    switch (merchant) {
        case "swiggy":
        case "zomato":
            return "foodDelivery";
        case "amazon":
            return "personal";
        case "instamart":
            return "groceries";
        default:
            return "personal";
    }
}
function parseReceiptEmail(email) {
    const merchant = detectMerchant(email.sender, email.subject);
    if (merchant === "unknown")
        return null;
    const amount = largestAmount(email.body);
    if (amount === null || amount < 1)
        return null;
    return {
        merchant,
        amount,
        currency: "INR",
        items: extractItems(email.body, merchant),
        orderId: extractOrderId(email.body),
        category: merchantToCategory(merchant),
        emailId: email.id,
        receivedAt: email.receivedAt,
        raw: email.body.slice(0, 2000),
    };
}
function receiptToTransaction(receipt) {
    return {
        id: `gmail_${receipt.emailId}`,
        amount: receipt.amount,
        merchant: receipt.merchant,
        category: receipt.category,
        bank: "gmail_receipt",
        type: "debit",
        source: "gmail",
        timestamp: receipt.receivedAt,
        raw: receipt.raw,
        orderId: receipt.orderId,
        items: receipt.items,
    };
}
// De-dup: true if the receipt matches an existing SMS/AA transaction within ±24h and ±5% amount.
function isDuplicate(receipt, existingTransactions) {
    const WINDOW_MS = 24 * 60 * 60 * 1000;
    const AMOUNT_TOLERANCE = 0.05;
    for (const txn of existingTransactions) {
        const amountClose = Math.abs(txn.amount - receipt.amount) / Math.max(receipt.amount, 1) <= AMOUNT_TOLERANCE;
        const timeClose = Math.abs(txn.timestamp - receipt.timestamp) <= WINDOW_MS;
        const merchantMatch = txn.merchant.toLowerCase().includes(receipt.merchant) ||
            receipt.merchant.includes(txn.merchant.toLowerCase());
        if (amountClose && timeClose && merchantMatch)
            return true;
    }
    return false;
}
//# sourceMappingURL=receiptParser.js.map