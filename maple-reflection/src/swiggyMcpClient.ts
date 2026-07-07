import * as admin from "firebase-admin";
import * as https from "https";

export interface SwiggyAddress {
  addressId: string;
  addressLine: string;
  area: string;
  city: string;
}

export interface SwiggyCartItem {
  name: string;
  quantity: number;
  price: number;
  itemId: string;
}

export interface SwiggyCart {
  items: SwiggyCartItem[];
  total: number;
  restaurantName?: string;
  restaurantId?: string;
  platform: "food" | "instamart";
}

export interface SwiggyOrderSummary {
  orderId: string;
  total: number;
  status: string;
  items: SwiggyCartItem[];
  placedAt: string; // ISO date string
  restaurantName?: string;
}

const SWIGGY_HOST = "mcp.swiggy.com";

async function callMcpTool(
  server: "food" | "im",
  toolName: string,
  args: Record<string, unknown>,
  accessToken: string
): Promise<unknown> {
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
        try {
          const parsed = JSON.parse(data) as Record<string, unknown>;
          if (parsed.error) {
            const err = parsed.error as Record<string, unknown>;
            reject(new Error(`Swiggy MCP error: ${err.message ?? JSON.stringify(err)}`));
            return;
          }
          resolve(parsed.result);
        } catch {
          reject(new Error("Failed to parse Swiggy MCP response"));
        }
      });
    });

    req.on("error", reject);
    req.write(payload);
    req.end();
  });
}

export async function getAddresses(accessToken: string): Promise<SwiggyAddress[]> {
  const result = await callMcpTool("food", "get_addresses", {}, accessToken);
  return (result as SwiggyAddress[]) ?? [];
}

export async function getFoodCart(accessToken: string): Promise<SwiggyCart | null> {
  try {
    const result = await callMcpTool("food", "get_cart", {}, accessToken);
    if (!result) return null;
    const cart = result as Record<string, unknown>;
    const items = (cart.items as SwiggyCartItem[]) ?? [];
    if (items.length === 0) return null;
    return {
      items,
      total: (cart.total as number) ?? 0,
      restaurantName: cart.restaurantName as string | undefined,
      restaurantId: cart.restaurantId as string | undefined,
      platform: "food",
    };
  } catch {
    return null;
  }
}

export async function getInstamartCart(accessToken: string): Promise<SwiggyCart | null> {
  try {
    const result = await callMcpTool("im", "get_cart", {}, accessToken);
    if (!result) return null;
    const cart = result as Record<string, unknown>;
    const items = (cart.items as SwiggyCartItem[]) ?? [];
    if (items.length === 0) return null;
    return {
      items,
      total: (cart.total as number) ?? 0,
      platform: "instamart",
    };
  } catch {
    return null;
  }
}

export async function placeFoodOrder(
  accessToken: string,
  cartSnapshot: Record<string, unknown>
): Promise<{ orderId: string; status: string }> {
  const result = await callMcpTool("food", "place_food_order", { cart: cartSnapshot }, accessToken);
  const r = result as Record<string, unknown>;
  return {
    orderId: r.orderId as string,
    status: r.status as string,
  };
}

export async function checkoutInstamart(
  accessToken: string
): Promise<{ orderId: string; status: string }> {
  const result = await callMcpTool("im", "checkout", {}, accessToken);
  const r = result as Record<string, unknown>;
  return {
    orderId: r.orderId as string,
    status: r.status as string,
  };
}

export async function getFoodOrders(
  accessToken: string,
  limit?: number
): Promise<SwiggyOrderSummary[]> {
  const result = await callMcpTool("food", "get_food_orders", { limit: limit ?? 30 }, accessToken);
  return (result as SwiggyOrderSummary[]) ?? [];
}

export async function getInstamartOrders(
  accessToken: string,
  limit?: number
): Promise<SwiggyOrderSummary[]> {
  const result = await callMcpTool("im", "get_orders", { limit: limit ?? 30 }, accessToken);
  return (result as SwiggyOrderSummary[]) ?? [];
}

export function isSwiggyTokenValid(expiresAt: number): boolean {
  return Date.now() < expiresAt - 5 * 60 * 1000; // 5min buffer
}

export async function getSwiggyToken(
  db: admin.firestore.Firestore,
  uid: string
): Promise<string> {
  const doc = await db.doc(`users/${uid}/privateTokens/swiggy`).get();
  if (!doc.exists) throw new Error("Swiggy not connected");
  const data = doc.data()!;
  const expiresAt = data.expiresAt as number;
  if (!isSwiggyTokenValid(expiresAt)) {
    throw new Error("Swiggy token expired — user must reconnect");
  }
  return data.accessToken as string;
}
