# PoultryYards — attribution / WebView / push setup

The whole non-game infrastructure from the reference app is ported in: AppsFlyer attribution, the
organic/campaign split, the in-app WebView for web installs, FCM pushes, and the Supabase backend.
This file lists only the **by-hand** steps. The code already builds without them (the install
report and the push token are skipped until configured), so you can add them in any order.

Package / identity: `com.yardspoul.poultryyards` · tracker domain: `policyapp.art` · naming prefix:
`xm` (same as the reference app — kept on purpose).

---

## 1. Firebase (push token + FCM)

1. In the Firebase console, add an **Android app** with package `com.yardspoul.poultryyards` to a
   Firebase project (a new one, or the shared one).
2. Download its **`google-services.json`** and drop it at **`app/google-services.json`**.
   - The Gradle wiring is already in place: the `google-services` plugin applies itself **only when
     this file exists** (`app/build.gradle.kts`), so the project builds before you add it and wires
     FCM up once you do.
3. The push **backend** signs FCM requests with a **service-account key** from the *same* Firebase
   project (console → Project settings → Service accounts → *Generate new private key*). That JSON
   is **not** `google-services.json`; it goes into the Supabase `FCM_SERVICE_ACCOUNT` secret
   (see `supabase/README.md`).

## 2. AppsFlyer (new app)

1. Create the **new AppsFlyer app** for `com.yardspoul.poultryyards`.
2. **Dev key:** the dev key is per **account**. If the new app is in the *same* AppsFlyer account as
   the reference app, the key in `attribution/AttributionConfig.kt` (`APPSFLYER_DEV_KEY`) is already
   correct. If it is a **different account**, replace it with that account's dev key.
3. The backend also forwards registration/deposit postbacks to AppsFlyer as S2S in-app events
   (`af_complete_registration` / `af_purchase`). It defaults to the shared dev key (api2) and the
   `com.yardspoul.poultryyards` bundle. To use an **S2S API token** (api3) instead, set the Supabase
   secret `AF_S2S_KEY` (and `AF_APP_ID` if the bundle ever differs).

## 3. Supabase (new, separate project)

Create a **brand-new Supabase project** for PoultryYards — do not reuse the reference app's.
Full steps are in **`supabase/README.md`**; the short version:

1. Replace `YOUR_POULTRYYARDS_PROJECT_REF` in `supabase/config.toml` and `supabase/cron.sql` with the
   new project ref, then `supabase link --project-ref <ref>`.
2. Apply `supabase/migrations/*` (push tables, config, templates, RLS).
3. Deploy the three functions — `event` (JWT on), `postback` and `send-pushes` (JWT off, they are
   public by design; nothing secret is exposed, only the server acts on them).
4. Set secrets: `FCM_SERVICE_ACCOUNT` (step 1.3), optionally `AF_S2S_KEY` / `AF_APP_ID` (step 2.3).
5. Run `supabase/cron.sql` once to schedule the 15-minute reminder worker.
6. (Optional) run `supabase/seed.sql` / edit `push_config` + `push_templates` for the texts, timings
   and push images.

## 4. App config (`attribution/SupabaseConfig.kt` + `AttributionConfig.kt`)

- **`SupabaseConfig.kt`** → set `URL` (new project URL, `https://<ref>.supabase.co`) and `ANON_KEY`
  (the project's public anon key). Until both are set the app **skips** the install report and runs
  normally.
- **`AttributionConfig.kt`** → `ORGANIC_WEB_URL` is blank; set it only if organic installs should
  open a page instead of the app. `TRACKER_URL` (`policyapp.art`) and `NAMING_PREFIX` (`xm`) already
  match the reference app — change only if the customer changes them.

## 5. Keitaro

Same shape as the reference app, pointed at the new app:

- Campaign links use the tracker domain with the agreed naming `xm_sub2_sub3_…` (the app only
  reads subs when the campaign name starts with `xm`).
- Set S2S **postbacks** for registration and deposit to the new project's `postback` function URL
  (`https://<ref>.supabase.co/functions/v1/postback`), passing Keitaro's `{external_id}` (which is
  the AppsFlyer id the link carried) plus status/revenue/currency. Registration advances the stage
  once per device; deposits repeat (redeposits each forward their own `af_purchase`).

---

### What runs without any of this
The farm app itself is untouched. With no `google-services.json` and an unconfigured
`SupabaseConfig`, the app still launches, shows the splash, and (offline) the "no internet" screen;
organic / no-campaign installs go straight to the farm. Web installs and pushes start working once
steps 1–4 are done.
