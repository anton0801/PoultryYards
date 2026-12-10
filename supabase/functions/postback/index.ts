// Keitaro S2S postback target. Keitaro calls this on registration and on deposit, passing the
// AppsFlyer id (it rode the tracker link as external_id, which Keitaro stores) and the event type.
// Two things happen here:
//   1. Push lifecycle: the user is matched by external_id, moved to the matching stage, and the
//      per-stage counters reset, so the cron starts the next kind of reminder and stops the old one.
//   2. AppsFlyer S2S: the same conversion is forwarded to AppsFlyer as an in-app event, so the
//      network sees the registration / deposit against this device.
//
// Deployed with verify_jwt = false (Keitaro can't send a Supabase JWT). No shared secret: this is a
// public URL, so treat an unexpected call as noise, not a breach — the worst it can do is advance a
// stage / fire an AppsFlyer event for an external_id the caller already knows.

import { json } from "../_shared/http.ts";
import { corsHeaders } from "../_shared/cors.ts";
import { serviceClient } from "../_shared/db.ts";
import { AF_EVENT, sendAppsFlyerEvent } from "../_shared/appsflyer.ts";

const REGISTRATION = ["reg", "registration", "lead", "signup"];
const DEPOSIT = ["dep", "deposit", "sale", "ftd", "purchase"];

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });

  const url = new URL(req.url);
  let body: Record<string, string> = {};
  if (req.method === "POST") body = await req.json().catch(() => ({}));
  // An unsubstituted Keitaro macro arrives as the literal "{name}" — treat that as empty.
  const param = (k: string) => {
    const v = url.searchParams.get(k) ?? body[k] ?? "";
    return v.includes("{") ? "" : v;
  };

  const externalId = param("external_id") || param("sub1");
  const status = (param("status") || param("event")).toLowerCase();
  if (!externalId) return json({ error: "external_id required" }, 400);

  const isReg = REGISTRATION.includes(status);
  const isDep = DEPOSIT.includes(status);
  if (!isReg && !isDep) return json({ error: `unknown status: ${status}` }, 400);

  const db = serviceClient();
  // Look the device up (for its stage, and gaid / bundle to enrich the AppsFlyer event).
  const { data: user } = await db
    .from("app_users")
    .select("id, stage, google_adid, bundle")
    .eq("external_id", externalId)
    .maybeSingle();

  // Registration is once per device: a repeat — or one that lands after a deposit — is ignored, so
  // it can't demote a depositor back to register reminders and AppsFlyer gets the registration
  // once. Deposits always apply: re-deposits are real, repeated events.
  if (isReg && user && user.stage !== "install") {
    return json({ ok: true, external_id: externalId, stage: user.stage, skipped: "already past registration" });
  }

  const nowIso = new Date().toISOString();
  const update = isReg
    ? { stage: "registered", registered_at: nowIso, push_count: 0, last_push_at: null, active: true }
    : { stage: "deposited", deposited_at: nowIso, push_count: 0, last_push_at: null, active: true };

  // Upsert so the postback still lands even if the install event was missed.
  if (user) {
    await db.from("app_users").update(update).eq("id", user.id);
  } else {
    await db.from("app_users").insert({ external_id: externalId, ...update });
  }

  // Forward to AppsFlyer as an S2S in-app event. external_id IS the AppsFlyer id, so no mapping.
  // Registration was de-duplicated above, so af_complete_registration fires once; every deposit
  // (re-deposits included) forwards its own af_purchase.
  const eventName = param("event_name") || AF_EVENT[status] || "";
  let appsflyer: unknown = null;
  if (eventName) {
    appsflyer = await sendAppsFlyerEvent({
      appsFlyerId: externalId,
      eventName,
      revenue: param("revenue") || param("amount"),
      currency: param("currency"),
      transactionId: param("transaction_id") || param("tid"),
      advertisingId: user?.google_adid || param("gaid") || null,
      bundleId: user?.bundle || param("bundle") || null,
    });
  }

  return json({ ok: true, external_id: externalId, stage: update.stage, appsflyer });
});
