import { createClient } from "npm:@supabase/supabase-js@2";
import bcrypt from "npm:bcryptjs@2.4.3";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function response(status: number, data: unknown) {
  return new Response(JSON.stringify(data), { status, headers: cors });
}
function b64url(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
}
function decodeB64url(value: string): Uint8Array {
  const padded = value.replaceAll("-", "+").replaceAll("_", "/") + "=".repeat((4 - value.length % 4) % 4);
  return Uint8Array.from(atob(padded), c => c.charCodeAt(0));
}
function encodeText(value: string): string {
  return b64url(new TextEncoder().encode(value));
}
async function hmacKey(secret: string) {
  return await crypto.subtle.importKey("raw", new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" }, false, ["sign", "verify"]);
}
async function issueToken(userId: string, secret: string) {
  const head = encodeText(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = encodeText(JSON.stringify({ sub: userId, exp: Math.floor(Date.now() / 1000) + 60 * 60 * 24 * 7 }));
  const input = head + "." + payload;
  const signature = new Uint8Array(await crypto.subtle.sign("HMAC", await hmacKey(secret), new TextEncoder().encode(input)));
  return input + "." + b64url(signature);
}
async function authenticate(req: Request, secret: string): Promise<string | null> {
  const token = (req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "");
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  try {
    const input = parts[0] + "." + parts[1];
    const valid = await crypto.subtle.verify("HMAC", await hmacKey(secret),
      decodeB64url(parts[2]), new TextEncoder().encode(input));
    if (!valid) return null;
    const payload = JSON.parse(new TextDecoder().decode(decodeB64url(parts[1])));
    if (typeof payload.sub !== "string" || payload.exp <= Math.floor(Date.now() / 1000)) return null;
    return payload.sub;
  } catch { return null; }
}
function normalizeUsername(value: unknown): string {
  if (typeof value !== "string") throw new Error("Введите логин.");
  const username = value.trim().normalize("NFKC");
  if (!/^[\p{L}\p{N}_.-]{3,24}$/u.test(username)) {
    throw new Error("Логин: 3–24 символа, буквы, цифры, точка, дефис или подчёркивание.");
  }
  return username.toLocaleLowerCase("en-US");
}
function getSupabase() {
  const url = Deno.env.get("SUPABASE_URL");
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !key) throw new Error("Server configuration is incomplete.");
  return createClient(url, key, { auth: { persistSession: false, autoRefreshToken: false } });
}
async function readJson(req: Request) {
  const length = Number(req.headers.get("content-length") || "0");
  if (length > 16_384) throw new Error("Request is too large.");
  return await req.json();
}
function cursorEncode(createdAt: string, id: string) {
  return b64url(new TextEncoder().encode(JSON.stringify({ createdAt, id })));
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const secret = Deno.env.get("MIGS_TOKEN_SECRET");
    if (!secret || secret.length < 32) return response(500, { error: "Server token secret is not configured." });
    const supabase = getSupabase();
    const url = new URL(req.url);
    const path = url.pathname.replace(/^\/functions\/v1\/migs-api/, "").replace(/\/$/, "") || "/";
    const method = req.method;

    if (method === "POST" && (path === "/auth/register" || path === "/auth/login")) {
      const body = await readJson(req);
      const normalized = normalizeUsername(body.username);
      if (typeof body.password !== "string" || body.password.length < 8 || body.password.length > 128) {
        return response(400, { error: "Пароль должен содержать от 8 до 128 символов." });
      }
      let user;
      if (path.endsWith("register")) {
        const passwordHash = await bcrypt.hash(body.password, 12);
        const displayName = String(body.username).trim().normalize("NFKC");
        const { data, error } = await supabase.from("profiles")
          .insert({ username: displayName, username_normalized: normalized, password_hash: passwordHash })
          .select("id, username").single();
        if (error) {
          if (error.code === "23505") return response(409, { error: "Этот логин уже занят." });
          throw error;
        }
        user = data;
      } else {
        const { data, error } = await supabase.from("profiles")
          .select("id, username, password_hash").eq("username_normalized", normalized).maybeSingle();
        if (error) throw error;
        if (!data || !(await bcrypt.compare(body.password, data.password_hash))) {
          return response(401, { error: "Неверный логин или пароль." });
        }
        user = { id: data.id, username: data.username };
      }
      return response(path.endsWith("register") ? 201 : 200, {
        user, accessToken: await issueToken(user.id, secret),
        expiresIn: 604800
      });
    }

    const userId = await authenticate(req, secret);
    if (!userId) return response(401, { error: "Сессия недействительна или истекла." });

    if (method === "GET" && path === "/me") {
      const { data, error } = await supabase.from("profiles").select("id, username").eq("id", userId).single();
      if (error) throw error;
      return response(200, { user: data });
    }

    if (method === "GET" && path === "/conversations") {
      const { data: memberships, error: membershipError } = await supabase.from("conversation_members")
        .select("conversation_id").eq("user_id", userId);
      if (membershipError) throw membershipError;
      const items = [];
      for (const membership of memberships || []) {
        const { data: members, error: membersError } = await supabase.from("conversation_members")
          .select("user_id").eq("conversation_id", membership.conversation_id);
        if (membersError) throw membersError;
        const peerId = (members || []).find(member => member.user_id !== userId)?.user_id;
        if (!peerId) continue;
        const { data: peer, error: peerError } = await supabase.from("profiles")
          .select("username").eq("id", peerId).single();
        if (peerError) throw peerError;
        const { data: last, error: lastError } = await supabase.from("messages")
          .select("body, created_at").eq("conversation_id", membership.conversation_id)
          .order("created_at", { ascending: false }).limit(1).maybeSingle();
        if (lastError) throw lastError;
        const { data: conversation, error: conversationError } = await supabase.from("conversations")
          .select("created_at").eq("id", membership.conversation_id).single();
        if (conversationError) throw conversationError;
        items.push({
          id: membership.conversation_id,
          peerUsername: peer.username,
          lastMessage: last?.body || "",
          lastMessageAt: last?.created_at || conversation.created_at
        });
      }
      items.sort((a, b) => String(b.lastMessageAt).localeCompare(String(a.lastMessageAt)));
      return response(200, { items });
    }

    if (method === "POST" && path === "/conversations/direct") {
      const body = await readJson(req);
      const targetName = normalizeUsername(body.username);
      const { data: target, error: targetError } = await supabase.from("profiles")
        .select("id, username").eq("username_normalized", targetName).maybeSingle();
      if (targetError) throw targetError;
      if (!target) return response(404, { error: "Пользователь не найден." });
      if (target.id === userId) return response(400, { error: "Нельзя создать диалог с самим собой." });

      const { data: mine, error: mineError } = await supabase.from("conversation_members")
        .select("conversation_id").eq("user_id", userId);
      if (mineError) throw mineError;
      const ids = (mine || []).map(x => x.conversation_id);
      if (ids.length) {
        const { data: members, error: membersError } = await supabase.from("conversation_members")
          .select("conversation_id, user_id").in("conversation_id", ids).eq("user_id", target.id);
        if (membersError) throw membersError;
        if (members?.length) return response(200, { conversationId: members[0].conversation_id });
      }
      const { data: conversation, error: createError } = await supabase.from("conversations")
        .insert({ kind: "direct" }).select("id").single();
      if (createError) throw createError;
      const { error: memberError } = await supabase.from("conversation_members").insert([
        { conversation_id: conversation.id, user_id: userId },
        { conversation_id: conversation.id, user_id: target.id },
      ]);
      if (memberError) throw memberError;
      return response(201, { conversationId: conversation.id, peer: target });
    }

    const messagePath = path.match(/^\/conversations\/([0-9a-f-]+)\/messages$/i);
    if (messagePath) {
      const conversationId = messagePath[1];
      const { data: membership, error: membershipError } = await supabase.from("conversation_members")
        .select("conversation_id").eq("conversation_id", conversationId).eq("user_id", userId).maybeSingle();
      if (membershipError) throw membershipError;
      if (!membership) return response(404, { error: "Диалог не найден." });

      if (method === "POST") {
        const body = await readJson(req);
        if (typeof body.text !== "string" || !body.text.trim() || body.text.trim().length > 4000) {
          return response(400, { error: "Сообщение должно содержать от 1 до 4000 символов." });
        }
        if (typeof body.clientMessageId !== "string" ||
            !/^[0-9a-f]{8}-[0-9a-f-]{27}$/i.test(body.clientMessageId)) {
          return response(400, { error: "Некорректный идентификатор сообщения." });
        }
        const { data, error } = await supabase.from("messages").upsert({
          conversation_id: conversationId, sender_id: userId,
          client_message_id: body.clientMessageId, body: body.text.trim()
        }, { onConflict: "conversation_id,sender_id,client_message_id", ignoreDuplicates: true })
          .select("id, conversation_id, sender_id, client_message_id, body, created_at").maybeSingle();
        if (error) throw error;
        if (data) return response(201, { message: data });
        const { data: existing, error: existingError } = await supabase.from("messages")
          .select("id, conversation_id, sender_id, client_message_id, body, created_at")
          .eq("conversation_id", conversationId).eq("sender_id", userId)
          .eq("client_message_id", body.clientMessageId).single();
        if (existingError) throw existingError;
        return response(200, { message: existing, duplicate: true });
      }

      if (method === "GET") {
        const limit = Math.min(100, Math.max(1, Number(url.searchParams.get("limit") || "50")));
        let query = supabase.from("messages")
          .select("id, conversation_id, sender_id, client_message_id, body, created_at")
          .eq("conversation_id", conversationId).order("created_at", { ascending: true })
          .order("id", { ascending: true }).limit(limit);
        const cursor = url.searchParams.get("after");
        if (cursor) {
          const decoded = JSON.parse(new TextDecoder().decode(decodeB64url(cursor)));
          if (typeof decoded.createdAt !== "string" || typeof decoded.id !== "string") {
            return response(400, { error: "Некорректный курсор." });
          }
          query = query.or(`created_at.gt.${decoded.createdAt},and(created_at.eq.${decoded.createdAt},id.gt.${decoded.id})`);
        }
        const { data, error } = await query;
        if (error) throw error;
        const items = data || [];
        const last = items.at(-1);
        return response(200, {
          items,
          nextCursor: items.length === limit && last ? cursorEncode(last.created_at, last.id) : null
        });
      }
    }
    return response(404, { error: "Маршрут не найден." });
  } catch (error) {
    console.error("Migs API request failed:", error instanceof Error ? error.message : "unknown error");
    return response(500, { error: "Внутренняя ошибка сервера." });
  }
});
