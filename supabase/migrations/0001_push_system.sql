-- Push lifecycle backend.
--
-- A device moves through three stages: install -> registered -> deposited. Each stage has its own
-- push texts (push_templates) and its own cadence / cap (push_config), both editable in the DB so
-- the app ships nothing hard-coded. The edge functions use the service role, which bypasses RLS;
-- RLS is on with no policies, so nothing else (anon / authenticated) can touch these tables.

create table if not exists public.app_users (
    id            uuid primary key default gen_random_uuid(),
    -- The AppsFlyer ID is the stable identity: it rides the tracker link as external_id, Keitaro
    -- keeps it, and its postbacks send it back. Matching is by this, never by the FCM token.
    external_id   text not null unique,
    -- The current push target. Refreshed by the app on each open, so a rotated token self-heals.
    fcm_token     text,
    google_adid   text,
    bundle        text,
    sub2          text,
    stage         text not null default 'install'
                    check (stage in ('install', 'registered', 'deposited')),
    installed_at  timestamptz not null default now(),
    registered_at timestamptz,
    deposited_at  timestamptz,
    -- When the last push went out and how many have gone out in the current stage (reset on change).
    last_push_at  timestamptz,
    push_count    integer not null default 0,
    -- Turned off when FCM reports the token is dead, so the cron stops trying it.
    active        boolean not null default true,
    created_at    timestamptz not null default now(),
    updated_at    timestamptz not null default now()
);

create index if not exists app_users_stage_idx
    on public.app_users (stage, active, last_push_at);

-- One row per stage: how often to push and how many times at most. Edit to tune the cadence.
create table if not exists public.push_config (
    stage            text primary key
                       check (stage in ('install', 'registered', 'deposited')),
    interval_minutes integer not null default 1440,
    max_pushes       integer,
    enabled          boolean not null default true,
    updated_at       timestamptz not null default now()
);

-- The push texts, several per stage; the cron rotates through them by push_count. Edit freely.
create table if not exists public.push_templates (
    id         bigint generated always as identity primary key,
    stage      text not null
                 check (stage in ('install', 'registered', 'deposited')),
    title      text not null,
    body       text not null,
    position   integer not null default 0,
    enabled    boolean not null default true,
    created_at timestamptz not null default now()
);

create index if not exists push_templates_stage_idx
    on public.push_templates (stage, enabled, position);

-- Every send, for auditing.
create table if not exists public.push_log (
    id          bigint generated always as identity primary key,
    user_id     uuid references public.app_users (id) on delete cascade,
    fcm_token   text,
    stage       text,
    template_id bigint,
    title       text,
    body        text,
    status      text not null,
    response    text,
    created_at  timestamptz not null default now()
);

create index if not exists push_log_user_idx
    on public.push_log (user_id, created_at desc);

create or replace function public.touch_updated_at()
returns trigger language plpgsql as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists app_users_touch on public.app_users;
create trigger app_users_touch before update on public.app_users
    for each row execute function public.touch_updated_at();

alter table public.app_users enable row level security;
alter table public.push_config enable row level security;
alter table public.push_templates enable row level security;
alter table public.push_log enable row level security;
