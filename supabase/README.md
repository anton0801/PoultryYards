# Push backend (Supabase + Keitaro S2S + FCM) + AppsFlyer S2S

> **This is PoultryYards' OWN backend — create a NEW, separate Supabase project for it** (do not
> reuse the reference app's). After creating it, replace the placeholders everywhere they appear:
> - `YOUR_POULTRYYARDS_PROJECT_REF` → the new project ref — in `config.toml` and `cron.sql`
>   (and run `supabase link --project-ref <ref>`).
> - In the Android app, set `attribution/SupabaseConfig.kt` → `URL` (the new project URL) and
>   `ANON_KEY` (its public anon key). Until these are set the app skips the install report and
>   still runs.
> - FCM uses the **same Firebase project** as `google-services.json`; set its service-account key
>   as the `FCM_SERVICE_ACCOUNT` secret (below). The AppsFlyer S2S forward defaults to the shared
>   dev key and the `com.yardspoul.poultryyards` bundle; set `AF_S2S_KEY` / `AF_APP_ID` only to
>   override.

Lifecycle of one device, keyed by its **AppsFlyer id** (`external_id`):

```
install  ──Keitaro reg postback──▶  registered  ──Keitaro dep postback──▶  deposited
  │                                     │                                     │
  └ push: "register"                    └ push: "deposit"                     └ push: "re-deposit"
    (every 2h, ≤10)                       (daily, ≤14)                          (every 3d, ≤30)
```

- The device's **AppsFlyer id** is the identity. It rides the tracker link as `external_id`,
  Keitaro stores it natively and sends it back in the postbacks, so we always know which device a
  conversion belongs to. The FCM token is just the current push target — a nullable column that the
  app refreshes on every web open, so a rotated token self-heals.
- The **app** reports the install (`event` function). **Keitaro** reports registration and deposit
  (`postback` function). A **cron** (`send-pushes`) sends the due reminders.
- The `postback` function does two things on each conversion: (1) advances the push stage, and
  (2) **forwards the event to AppsFlyer** as an S2S in-app event (`af_complete_registration` /
  `af_purchase`) — this replaces the old standalone PHP bridge. No click_id↔af_id mapping is needed
  because `external_id` already *is* the AppsFlyer id.
- All texts (`push_templates`) and all timings (`push_config`) live in the DB — edit them in the
  dashboard any time, no redeploy needed.

Project ref: `YOUR_POULTRYYARDS_PROJECT_REF` · functions base URL:
`https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/`

---

## 1. Prerequisites

- [Supabase CLI](https://supabase.com/docs/guides/cli) installed and logged in (`supabase login`).
- A **Firebase service account** key (JSON): Firebase console → Project settings →
  Service accounts → *Generate new private key*. This is the server key for sending pushes — it is
  **not** `google-services.json`. Keep it secret; it only goes into Supabase secrets below.

Link the project once from the repo root:

```bash
supabase link --project-ref YOUR_POULTRYYARDS_PROJECT_REF
```

## 2. Database schema + seed

Apply the schema and the default content/timings. Simplest: open the dashboard **SQL Editor** and
run `migrations/0001_push_system.sql`, then `seed.sql`.

CLI alternative: `supabase db push` applies the migration; run `seed.sql` through `psql`:

```bash
supabase db push
psql "$(supabase db url)" -f supabase/seed.sql   # or paste seed.sql in the SQL Editor
```

## 3. Secrets

Only the Firebase key is required:

```bash
# The whole Firebase service account JSON, as one value:
supabase secrets set FCM_SERVICE_ACCOUNT="$(cat /path/to/service-account.json)"
```

Optional — AppsFlyer S2S forwarding works out of the box with the app's dev key (legacy `api2`).
If AppsFlyer rejects dev-key auth on your account, set an **S2S token** (AppsFlyer dashboard →
*Security / API tokens → S2S token*) and the function automatically switches to `api3`:

```bash
supabase secrets set AF_S2S_KEY=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx   # optional
supabase secrets set AF_APP_ID=com.yardspoul.poultryyards             # optional, defaults to this
```

There are **no** `POSTBACK_SECRET` / `CRON_SECRET` — the `postback` and `send-pushes` endpoints are
unauthenticated (see the note under "Keitaro postbacks"). `SUPABASE_URL` and
`SUPABASE_SERVICE_ROLE_KEY` are provided to functions automatically — don't set them.
(Dashboard alternative: Project settings → Edge Functions → Secrets.)

## 4. Deploy the functions

Mind the JWT flags:

```bash
supabase functions deploy event                        # app calls it with the anon key (verify_jwt on)
supabase functions deploy postback   --no-verify-jwt   # Keitaro calls it
supabase functions deploy send-pushes --no-verify-jwt  # cron calls it
```

## 5. Schedule the cron

Run `supabase/cron.sql` once in the dashboard **SQL Editor** (or
`psql "$(supabase db url)" -f supabase/cron.sql`). It enables `pg_cron` + `pg_net` and schedules
`send-pushes` every 15 minutes. No value to fill in.

---

## Keitaro postbacks

Users are matched by **`external_id`** (the AppsFlyer id) — it rides the tracker link as
`external_id`, which Keitaro stores natively, and comes back in the postback. In Keitaro add an S2S
postback for each event, pointing at the `postback` function, with the `{external_id}` macro:

- Registration:
  `https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/postback?status=registration&external_id={external_id}`
- Deposit (optionally carry the revenue so AppsFlyer records it):
  `https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/postback?status=deposit&external_id={external_id}&revenue={conversion_revenue:USD}&currency=USD&transaction_id={tid}`

Accepted `status` aliases: registration = `reg/registration/lead/signup`, deposit =
`dep/deposit/sale/ftd/purchase`. Each call both advances the push stage **and** forwards the event
to AppsFlyer.

**Registration is deduplicated — one per device.** A repeat registration postback (or one that
arrives after a deposit) is ignored: it won't demote a depositor back to register reminders and
`af_complete_registration` reaches AppsFlyer only once. **Deposits always apply** — re-deposits are
real, repeated events, so each one forwards its own `af_purchase` and restarts the re-deposit
reminder cycle. (AppsFlyer does not auto-dedupe in-app events; Keitaro normally fires each
conversion once. To identify retries of the *same* deposit, pass a stable `transaction_id`.)

**No secret.** This is a public URL. Without a shared secret, anyone who learns it can POST a fake
`registration`/`deposit` for an `external_id` they already know — which would advance that device's
push stage and fire an AppsFlyer event. If that ever matters, re-add a `?secret=...` check at the
top of `postback/index.ts` (and a matching `x-cron-secret` in `send-pushes` + `cron.sql`).

## The install event (from the app)

The Android app POSTs this when the web install opens (wired up on the app side). `external_id` is
required (it's the key); `fcm_token` is omitted when the device has no token yet, and a later open
fills it in.

```
POST https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/event
Authorization: Bearer <anon key>
apikey: <anon key>
Content-Type: application/json

{ "external_id": "...", "fcm_token": "...", "google_adid": "...", "bundle": "...", "sub2": "..." }
```

## Editing content & cadence

- **Texts:** `push_templates` — several rows per `stage`, rotated by order (`position`). Toggle
  `enabled`, add/remove rows freely.
- **Images:** `push_templates.image_url` — set a public image URL to turn that push into a
  big-picture notification; leave it null for a plain text push. Needs migration
  `0002_push_image.sql` applied once.
- **Timing & caps:** `push_config` — `interval_minutes`, `max_pushes` (null = unlimited),
  `enabled` per stage.

## Quick tests

```bash
# Simulate an install (external_id is the key):
curl -X POST "https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/event" \
  -H "Authorization: Bearer <anon key>" -H "apikey: <anon key>" \
  -H "Content-Type: application/json" \
  --data '{"external_id":"<appsflyer uid>","fcm_token":"<a real device token>","bundle":"com.yardspoul.poultryyards"}'

# Simulate a Keitaro registration postback (advances stage + forwards to AppsFlyer):
curl "https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/postback?status=registration&external_id=<appsflyer uid>"

# Run the worker by hand:
curl -X POST "https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/send-pushes"
```
