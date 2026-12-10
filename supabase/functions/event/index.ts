// Called by the app on install (and on later launches) to register/refresh the device, keyed by
// its AppsFlyer id (external_id). On the first sighting the user starts at stage "install" and gets
// the first install push right away; later calls just refresh the FCM token and ids (so a rotated
// token self-heals) and never reset the stage.
//
// Deployed with verify_jwt = true: the app sends the project's anon key as the bearer token.

import { json } from "../_shared/http.ts";
import { corsHeaders } from "../_shared/cors.ts";
import { serviceClient } from "../_shared/db.ts";
import { sendStagePush } from "../_shared/push.ts";

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "POST only" }, 405);

  try {
    const payload = await req.json().catch(() => ({}));
    // The AppsFlyer ID is the identity; the FCM token is just the current push target.
    const external_id: string | undefined = payload.external_id;
    if (!external_id) return json({ error: "external_id required" }, 400);

    const db = serviceClient();

    const { data: existing } = await db
      .from("app_users")
      .select("id")
      .eq("external_id", external_id)
      .maybeSingle();

    // Refresh the token and ids; stage and counters are left to the postback / cron.
    const row = {
      external_id,
      fcm_token: payload.fcm_token ?? null,
      google_adid: payload.google_adid ?? null,
      bundle: payload.bundle ?? null,
      sub2: payload.sub2 ?? null,
    };
    const { data: user, error } = await db
      .from("app_users")
      .upsert(row, { onConflict: "external_id" })
      .select("id, fcm_token, stage, push_count")
      .single();
    if (error) throw error;

    // New install with a token → send the first install-stage push immediately.
    let pushed = false;
    if (!existing && user.fcm_token) pushed = await sendStagePush(db, user);

    return json({ ok: true, id: user.id, is_new: !existing, pushed });
  } catch (e) {
    return json({ error: String(e) }, 500);
  }
});
