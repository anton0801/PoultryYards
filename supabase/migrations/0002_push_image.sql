-- Adds an optional image to push templates. When image_url is set, the push is shown as a
-- "big picture" notification (the system downloads it in the background, the app in the
-- foreground); when it's null, the push stays a plain text one. Safe to run more than once.
alter table push_templates add column if not exists image_url text;
