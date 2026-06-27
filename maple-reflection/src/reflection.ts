import * as admin from "firebase-admin";
import { LlmClient } from "./llmClient";
import { validateReflectionOutput, MindFact, ReflectionOperation } from "./mindFactSchema";

const EPISODE_WINDOW_DAYS = 30;

interface Episode {
  id: string;
  kind: "transaction" | "verdict" | "context";
  data: Record<string, unknown>;
}

async function readEpisodes(db: admin.firestore.Firestore, uid: string): Promise<Episode[]> {
  const cutoff = new Date();
  cutoff.setDate(cutoff.getDate() - EPISODE_WINDOW_DAYS);
  const cutoffTs = admin.firestore.Timestamp.fromDate(cutoff);

  const [txnSnap, verdictSnap, contextSnap] = await Promise.all([
    db.collection(`users/${uid}/transactions`)
      .where("timestamp", ">=", cutoffTs)
      .orderBy("timestamp", "desc")
      .limit(100)
      .get(),
    db.collection(`users/${uid}/guardVerdicts`)
      .where("createdAt", ">=", cutoffTs)
      .orderBy("createdAt", "desc")
      .limit(50)
      .get(),
    db.collection(`users/${uid}/context`)
      .where("startsAt", ">=", cutoffTs)
      .orderBy("startsAt", "desc")
      .limit(50)
      .get(),
  ]);

  const episodes: Episode[] = [];
  txnSnap.forEach((doc) => episodes.push({ id: doc.id, kind: "transaction", data: doc.data() }));
  verdictSnap.forEach((doc) => episodes.push({ id: doc.id, kind: "verdict", data: doc.data() }));
  contextSnap.forEach((doc) => episodes.push({ id: doc.id, kind: "context", data: doc.data() }));
  return episodes;
}

async function readCurrentFacts(db: admin.firestore.Firestore, uid: string): Promise<MindFact[]> {
  const snap = await db.collection(`users/${uid}/mind`).get();
  return snap.docs.map((d) => d.data() as MindFact);
}

function buildPrompt(episodes: Episode[], currentFacts: MindFact[]): string {
  const episodeSummary = JSON.stringify(
    episodes.map((e) => ({ id: e.id, kind: e.kind, ...e.data })),
    null,
    2
  );
  const factSummary = JSON.stringify(currentFacts, null, 2);

  return `You are the reflection brain for Maple, a financial guardian app. Analyse the user's last 30 days of episodes (transactions, guard session verdicts with outcomes, and calendar context) and update the user's model-of-self (MindFacts).

## Current MindFacts
${factSummary}

## Episode window (last 30 days)
${episodeSummary}

## Your task
Return ONLY a JSON object matching this schema — no prose, no markdown fences:
{
  "operations": [
    {
      "op": "upsert",
      "fact": {
        "id": "fact_<short_slug>",
        "type": "PATTERN|TRIGGER|GOAL|PREFERENCE|BELIEF",
        "statement": "<one concise sentence describing what you observed>",
        "confidence": <float 0-1>,
        "source": "REFLECTION",
        "evidenceRefs": ["<episode id from the window above>"],
        "relatedFactIds": ["<existing fact id if related>"],
        "editableByUser": true,
        "updatedAt": "<current ISO datetime>"
      }
    },
    {
      "op": "retire",
      "factId": "<existing fact id>",
      "reason": "<one sentence why this fact is no longer supported>"
    }
  ]
}

## Rules
- confidence must be in [0.0, 1.0]
- type must be one of PATTERN, TRIGGER, GOAL, PREFERENCE, BELIEF
- every evidenceRef id must be an id from the episode window provided above
- facts with source "USER" must NOT appear as upsert targets — only reference them in relatedFactIds
- retire a fact only when it is clearly contradicted or unsupported by recent evidence
- do not invent facts not grounded in the episode data`;
}

async function applyOperations(
  db: admin.firestore.Firestore,
  uid: string,
  operations: ReflectionOperation[],
  userFactIds: Set<string>
): Promise<{ updated: number; retired: number }> {
  const batch = db.batch();
  let updated = 0;
  let retired = 0;

  for (const op of operations) {
    if (op.op === "upsert") {
      if (userFactIds.has(op.fact.id)) {
        console.log(`Skipping upsert of USER-authored fact ${op.fact.id}`);
        continue;
      }
      const ref = db.doc(`users/${uid}/mind/${op.fact.id}`);
      batch.set(ref, { ...op.fact }, { merge: true });
      updated++;
    } else if (op.op === "retire") {
      if (userFactIds.has(op.factId)) {
        console.log(`Skipping retire of USER-authored fact ${op.factId}`);
        continue;
      }
      const ref = db.doc(`users/${uid}/mind/${op.factId}`);
      batch.update(ref, { retired: true, retiredReason: op.reason });
      retired++;
    }
  }

  await batch.commit();
  return { updated, retired };
}

export async function runReflectionForUser(
  db: admin.firestore.Firestore,
  llmClient: LlmClient,
  uid: string
): Promise<{ factsUpdated: number; factsRetired: number }> {
  const [episodes, currentFacts] = await Promise.all([
    readEpisodes(db, uid),
    readCurrentFacts(db, uid),
  ]);

  if (episodes.length === 0) {
    console.log(`uid=${uid}: no episodes in window, skipping reflection`);
    return { factsUpdated: 0, factsRetired: 0 };
  }

  const validEvidenceIds = new Set(episodes.map((e) => e.id));
  const userFactIds = new Set(
    currentFacts.filter((f) => f.source === "USER").map((f) => f.id)
  );

  const prompt = buildPrompt(episodes, currentFacts);

  const response = await llmClient.complete(
    [{ role: "user", content: prompt }],
    4096
  );

  let parsed: unknown;
  try {
    const cleaned = response.text
      .replace(/^```(?:json)?\s*/i, "")
      .replace(/\s*```\s*$/, "")
      .trim();
    parsed = JSON.parse(cleaned);
  } catch {
    console.error(`uid=${uid}: LLM returned non-JSON output. Batch rejected.`, response.text.slice(0, 200));
    return { factsUpdated: 0, factsRetired: 0 };
  }

  let output;
  try {
    output = validateReflectionOutput(parsed, validEvidenceIds);
  } catch (e) {
    console.error(`uid=${uid}: Validation failed — batch rejected. Reason:`, (e as Error).message);
    return { factsUpdated: 0, factsRetired: 0 };
  }

  const counts = await applyOperations(db, uid, output.operations, userFactIds);
  console.log(`uid=${uid}: reflection applied — updated=${counts.updated} retired=${counts.retired}`);
  return { factsUpdated: counts.updated, factsRetired: counts.retired };
}
