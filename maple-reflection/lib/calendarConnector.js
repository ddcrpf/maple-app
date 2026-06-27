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
exports.syncCalendarContextForUser = syncCalendarContextForUser;
exports.getRecentContextSlice = getRecentContextSlice;
const admin = __importStar(require("firebase-admin"));
function eventToContext(event) {
    return {
        id: `cal_${event.id}`,
        kind: "calendar",
        title: event.title,
        startsAt: admin.firestore.Timestamp.fromMillis(event.startsAt),
        endsAt: event.endsAt != null ? admin.firestore.Timestamp.fromMillis(event.endsAt) : null,
        source: "calendar",
        raw: event.description.slice(0, 500),
    };
}
async function syncCalendarContextForUser(db, calendar, uid) {
    const events = await calendar.getUpcomingEvents(50);
    if (events.length === 0)
        return 0;
    const batch = db.batch();
    for (const event of events) {
        const ctx = eventToContext(event);
        const ref = db.doc(`users/${uid}/context/${ctx.id}`);
        batch.set(ref, ctx, { merge: true });
    }
    await batch.commit();
    console.log(`uid=${uid}: Calendar sync wrote ${events.length} context documents`);
    return events.length;
}
// Returns a slice of recent (past 7 days) + upcoming (next 7 days) context for Guard.
async function getRecentContextSlice(db, uid) {
    const now = Date.now();
    const sevenDaysAgo = admin.firestore.Timestamp.fromMillis(now - 7 * 24 * 60 * 60 * 1000);
    const sevenDaysAhead = admin.firestore.Timestamp.fromMillis(now + 7 * 24 * 60 * 60 * 1000);
    const snap = await db.collection(`users/${uid}/context`)
        .where("startsAt", ">=", sevenDaysAgo)
        .where("startsAt", "<=", sevenDaysAhead)
        .orderBy("startsAt")
        .limit(10)
        .get();
    return snap.docs.map((d) => d.data());
}
//# sourceMappingURL=calendarConnector.js.map