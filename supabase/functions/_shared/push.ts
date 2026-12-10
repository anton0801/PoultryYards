import { SupabaseClient } from "npm:@supabase/supabase-js@2";
import { isDeadToken, sendPush } from "./fcm.ts";

export interface AppUser {
  id: string;
  fcm_token: string | null;
  stage: string;
  push_count: number;
}

/**
 * Sends the next due push for a user's current stage: picks a template (rotating by push_count),
 * sends it, logs it, and advances the user. Honours the stage's enabled flag and max_pushes.
 * Returns true when a push actually went out.
 */
export async function sendStagePush(db: SupabaseClient, user: AppUser): Promise<boolean> {
  if (!user.fcm_token) return false; // no push target yet (postback arrived before the app event)
  const { data: cfg } = await db
    .from("push_config")
    .select("*")
    .eq("stage", user.stage)
    .maybeSingle();
  if (!cfg || !cfg.enabled) return false;
  if (cfg.max_pushes != null && user.push_count >= cfg.max_pushes) return false;

  const { data: templates } = await db
    .from("push_templates")
    .select("*")
    .eq("stage", user.stage)
    .eq("enabled", true)
    .order("position", { ascending: true });
  if (!templates || templates.length === 0) return false;

  const tpl = templates[user.push_count % templates.length];
  const result = await sendPush(user.fcm_token, tpl.title, tpl.body, { stage: user.stage }, tpl.image_url || undefined);

  await db.from("push_log").insert({
    user_id: user.id,
    fcm_token: user.fcm_token,
    stage: user.stage,
    template_id: tpl.id,
    title: tpl.title,
    body: tpl.body,
    status: result.ok ? "sent" : "failed",
    response: result.body?.slice(0, 1000),
  });

  if (result.ok) {
    await db
      .from("app_users")
      .update({ last_push_at: new Date().toISOString(), push_count: user.push_count + 1 })
      .eq("id", user.id);
    return true;
  }

  if (isDeadToken(result)) {
    await db.from("app_users").update({ active: false }).eq("id", user.id);
  }
  return false;
}
