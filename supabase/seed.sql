-- Default cadence and texts. Placeholder copy — edit the rows in the dashboard any time; the app
-- and the cron read them live, so no redeploy is needed to change a push.

insert into public.push_config (stage, interval_minutes, max_pushes, enabled) values
    ('install',    120,  10, true),   -- not registered yet: nudge to register, every 2h, up to 10
    ('registered', 1440, 14, true),   -- registered, no deposit: nudge to deposit, daily, up to 14
    ('deposited',  4320, 30, true)    -- deposited: re-deposit, every 3 days, up to 30
on conflict (stage) do nothing;

insert into public.push_templates (stage, title, body, position) values
    ('install',    'Your bonus is waiting',   'Finish signing up and claim your welcome offer.',  0),
    ('install',    'Don''t miss out',          'A few taps to register — your reward is ready.',   1),
    ('registered', 'Almost there',             'Make your first deposit and unlock your bonus.',   0),
    ('registered', 'Your bonus is ready',      'Top up now and start playing.',                    1),
    ('deposited',  'Come back and win',        'A fresh reload bonus is waiting for you.',         0),
    ('deposited',  'Feeling lucky today?',     'Top up and spin for today''s rewards.',            1)
on conflict do nothing;
