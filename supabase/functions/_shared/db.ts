import { createClient, SupabaseClient } from "npm:@supabase/supabase-js@2";

/**
 * A Supabase client with the service-role key. SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are
 * injected into every edge function automatically. The service role bypasses RLS, which is why the
 * tables need no public policies.
 */
export function serviceClient(): SupabaseClient {
  return createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    { auth: { persistSession: false, autoRefreshToken: false } },
  );
}
