"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.resolveCapability = resolveCapability;
const shelf_1 = require("./shelf");
function resolveCapability(capability, taskId) {
    const entry = (0, shelf_1.findForCapability)(capability);
    if (entry === null) {
        return { resolved: false };
    }
    const hapRequest = {
        type: "AUTHORIZATION_REQUIRED",
        shelfEntry: entry,
        reason: `Capability "${capability}" requires human authorization before use.`,
        taskId,
    };
    return {
        resolved: true,
        shelfEntry: entry,
        hapRequest,
    };
}
//# sourceMappingURL=mcpRuntime.js.map