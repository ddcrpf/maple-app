import * as admin from "firebase-admin";

export interface CalendarEvent {
  id: string;
  title: string;
  startsAt: number;
  endsAt: number | null;
  isAllDay: boolean;
  description: string;
  source: "calendar";
}

export interface CalendarClient {
  getUpcomingEvents(maxResults?: number): Promise<CalendarEvent[]>;
}

export interface ContextDocument {
  id: string;
  kind: "calendar";
  title: string;
  startsAt: admin.firestore.Timestamp;
  endsAt: admin.firestore.Timestamp | null;
  source: "calendar";
  raw: string;
}

function eventToContext(event: CalendarEvent): ContextDocument {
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

export async function syncCalendarContextForUser(
  db: admin.firestore.Firestore,
  calendar: CalendarClient,
  uid: string
): Promise<number> {
  const events = await calendar.getUpcomingEvents(50);
  if (events.length === 0) return 0;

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
export async function getRecentContextSlice(
  db: admin.firestore.Firestore,
  uid: string
): Promise<ContextDocument[]> {
  const now = Date.now();
  const sevenDaysAgo = admin.firestore.Timestamp.fromMillis(now - 7 * 24 * 60 * 60 * 1000);
  const sevenDaysAhead = admin.firestore.Timestamp.fromMillis(now + 7 * 24 * 60 * 60 * 1000);

  const snap = await db.collection(`users/${uid}/context`)
    .where("startsAt", ">=", sevenDaysAgo)
    .where("startsAt", "<=", sevenDaysAhead)
    .orderBy("startsAt")
    .limit(10)
    .get();

  return snap.docs.map((d) => d.data() as ContextDocument);
}
