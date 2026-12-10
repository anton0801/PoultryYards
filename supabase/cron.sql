-- Schedules the reminder worker. Run this ONCE, AFTER the functions are deployed.
--
-- It calls the send-pushes function every 15 minutes; the function itself decides, per user,
-- whether a push is due (based on stage, interval_minutes, max_pushes and last_push_at).

create extension if not exists pg_cron;
create extension if not exists pg_net;

-- Remove a previous copy of the job if you re-run this (no-op when it isn't scheduled yet).
select cron.unschedule(jobid) from cron.job where jobname = 'send-pushes';

select cron.schedule(
    'send-pushes',
    '*/15 * * * *',
    $$
    select net.http_post(
        url     := 'https://YOUR_POULTRYYARDS_PROJECT_REF.supabase.co/functions/v1/send-pushes',
        headers := jsonb_build_object('Content-Type', 'application/json'),
        body    := '{}'::jsonb
    );
    $$
);
