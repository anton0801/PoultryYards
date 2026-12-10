// The reminder worker, called by pg_cron (see cron.sql) every 15 minutes. For each enabled stage
// it finds active users whose next push is due (never pushed, or last push older than the stage's
// interval) and under the stage cap, and sends them the next template.
//
// Deployed with verify_jwt = false. No auth check: the worker only does what the DB already allows
// (it respects each stage's interval, cap and the per-user last_push_at), so an extra call can at
// most make a due push go out a little sooner — it can't exceed the caps or push off-schedule.

import { json } from "../_shared/http.ts";
import { corsHeaders } from "../_shared/cors.ts";
import { serviceClient } from "../_shared/db.ts";
import { sendStagePush } from "../_shared/push.ts";

const BATCH_PER_STAGE = 300;

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });

  const db = serviceClient();
  const { data: configs } = await db.from("push_config").select("*").eq("enabled", true);

  let considered = 0, sent = 0, failed = 0;
  for (const cfg of configs ?? []) {
    const cutoff = new Date(Date.now() - cfg.interval_minutes * 60_000).toISOString();
    let query = db
      .from("app_users")
      .select("id, fcm_token, stage, push_count")
      .eq("stage", cfg.stage)
      .eq("active", true)
      .not("fcm_token", "is", null)
      .or(`last_push_at.is.null,last_push_at.lt.${cutoff}`)
      .order("last_push_at", { ascending: true, nullsFirst: true })
      .limit(BATCH_PER_STAGE);
    if (cfg.max_pushes != null) query = query.lt("push_count", cfg.max_pushes);

    const { data: users, error } = await query;
    if (error) continue;

    for (const user of users ?? []) {
      considered++;
      try {
        if (await sendStagePush(db, user)) sent++;
        else failed++;
      } catch (_e) {
        failed++;
      }
    }
  }

  return json({ ok: true, considered, sent, failed });
});
