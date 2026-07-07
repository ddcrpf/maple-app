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
exports.getAddresses = getAddresses;
exports.getFoodCart = getFoodCart;
exports.getInstamartCart = getInstamartCart;
exports.placeFoodOrder = placeFoodOrder;
exports.checkoutInstamart = checkoutInstamart;
exports.getFoodOrders = getFoodOrders;
exports.getInstamartOrders = getInstamartOrders;
exports.isSwiggyTokenValid = isSwiggyTokenValid;
exports.getSwiggyToken = getSwiggyToken;
const https = __importStar(require("https"));
const SWIGGY_HOST = "mcp.swiggy.com";
async function callMcpTool(server, toolName, args, accessToken) {
    return new Promise((resolve, reject) => {
        const payload = JSON.stringify({
            jsonrpc: "2.0",
            method: "tools/call",
            params: {
                name: toolName,
                arguments: args,
            },
            id: 1,
        });
        const options = {
            hostname: SWIGGY_HOST,
            path: `/${server}`,
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Content-Length": Buffer.byteLength(payload),
                "Authorization": `Bearer ${accessToken}`,
            },
        };
        const req = https.request(options, (res) => {
            let data = "";
            res.on("data", (chunk) => { data += chunk; });
            res.on("end", () => {
                var _a;
                try {
                    const parsed = JSON.parse(data);
                    if (parsed.error) {
                        const err = parsed.error;
                        reject(new Error(`Swiggy MCP error: ${(_a = err.message) !== null && _a !== void 0 ? _a : JSON.stringify(err)}`));
                        return;
                    }
                    resolve(parsed.result);
                }
                catch {
                    reject(new Error("Failed to parse Swiggy MCP response"));
                }
            });
        });
        req.on("error", reject);
        req.write(payload);
        req.end();
    });
}
async function getAddresses(accessToken) {
    var _a;
    const result = await callMcpTool("food", "get_addresses", {}, accessToken);
    return (_a = result) !== null && _a !== void 0 ? _a : [];
}
async function getFoodCart(accessToken) {
    var _a, _b;
    try {
        const result = await callMcpTool("food", "get_cart", {}, accessToken);
        if (!result)
            return null;
        const cart = result;
        const items = (_a = cart.items) !== null && _a !== void 0 ? _a : [];
        if (items.length === 0)
            return null;
        return {
            items,
            total: (_b = cart.total) !== null && _b !== void 0 ? _b : 0,
            restaurantName: cart.restaurantName,
            restaurantId: cart.restaurantId,
            platform: "food",
        };
    }
    catch {
        return null;
    }
}
async function getInstamartCart(accessToken) {
    var _a, _b;
    try {
        const result = await callMcpTool("im", "get_cart", {}, accessToken);
        if (!result)
            return null;
        const cart = result;
        const items = (_a = cart.items) !== null && _a !== void 0 ? _a : [];
        if (items.length === 0)
            return null;
        return {
            items,
            total: (_b = cart.total) !== null && _b !== void 0 ? _b : 0,
            platform: "instamart",
        };
    }
    catch {
        return null;
    }
}
async function placeFoodOrder(accessToken, cartSnapshot) {
    const result = await callMcpTool("food", "place_food_order", { cart: cartSnapshot }, accessToken);
    const r = result;
    return {
        orderId: r.orderId,
        status: r.status,
    };
}
async function checkoutInstamart(accessToken) {
    const result = await callMcpTool("im", "checkout", {}, accessToken);
    const r = result;
    return {
        orderId: r.orderId,
        status: r.status,
    };
}
async function getFoodOrders(accessToken, limit) {
    var _a;
    const result = await callMcpTool("food", "get_food_orders", { limit: limit !== null && limit !== void 0 ? limit : 30 }, accessToken);
    return (_a = result) !== null && _a !== void 0 ? _a : [];
}
async function getInstamartOrders(accessToken, limit) {
    var _a;
    const result = await callMcpTool("im", "get_orders", { limit: limit !== null && limit !== void 0 ? limit : 30 }, accessToken);
    return (_a = result) !== null && _a !== void 0 ? _a : [];
}
function isSwiggyTokenValid(expiresAt) {
    return Date.now() < expiresAt - 5 * 60 * 1000; // 5min buffer
}
async function getSwiggyToken(db, uid) {
    const doc = await db.doc(`users/${uid}/privateTokens/swiggy`).get();
    if (!doc.exists)
        throw new Error("Swiggy not connected");
    const data = doc.data();
    const expiresAt = data.expiresAt;
    if (!isSwiggyTokenValid(expiresAt)) {
        throw new Error("Swiggy token expired — user must reconnect");
    }
    return data.accessToken;
}
//# sourceMappingURL=swiggyMcpClient.js.map