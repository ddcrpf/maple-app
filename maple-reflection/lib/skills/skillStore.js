"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.FirestoreSkillStore = void 0;
class FirestoreSkillStore {
    constructor(db, collectionPath = "skills") {
        this.db = db;
        this.collectionPath = collectionPath;
    }
    async getSkill(skillId) {
        const doc = await this.db.collection(this.collectionPath).doc(skillId).get();
        if (!doc.exists)
            return null;
        return doc.data();
    }
    async saveSkill(skill) {
        await this.db.collection(this.collectionPath).doc(skill.id).set(skill);
    }
    async listSkills() {
        const snap = await this.db.collection(this.collectionPath).get();
        return snap.docs.map((d) => d.data());
    }
}
exports.FirestoreSkillStore = FirestoreSkillStore;
//# sourceMappingURL=skillStore.js.map