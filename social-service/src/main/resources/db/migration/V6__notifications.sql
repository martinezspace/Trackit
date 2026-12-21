-- Notifications are worked out from follows and comments, so they can't outlive what they're about. Only the newest
-- one the user has seen is kept. Null means they never looked.
alter table profiles add column notifications_seen_at timestamp;

-- New ones are asked for every minute by every open page
create index comments_written on comments (written_at);
