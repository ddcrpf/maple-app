import { Skill } from "./types";

export interface SkillStore {
  getSkill(skillId: string): Promise<Skill | null>;
  saveSkill(skill: Skill): Promise<void>;
  listSkills(): Promise<Skill[]>;
}

export class FirestoreSkillStore implements SkillStore {
  private db: FirebaseFirestore.Firestore;
  private collectionPath: string;

  constructor(db: FirebaseFirestore.Firestore, collectionPath = "skills") {
    this.db = db;
    this.collectionPath = collectionPath;
  }

  async getSkill(skillId: string): Promise<Skill | null> {
    const doc = await this.db.collection(this.collectionPath).doc(skillId).get();
    if (!doc.exists) return null;
    return doc.data() as Skill;
  }

  async saveSkill(skill: Skill): Promise<void> {
    await this.db.collection(this.collectionPath).doc(skill.id).set(skill);
  }

  async listSkills(): Promise<Skill[]> {
    const snap = await this.db.collection(this.collectionPath).get();
    return snap.docs.map((d) => d.data() as Skill);
  }
}
