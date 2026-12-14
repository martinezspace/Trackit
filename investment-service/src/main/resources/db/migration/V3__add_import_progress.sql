-- Updated with every saved row. An import that stands still was interrupted, e.g. by a restart.
alter table import_batches add column last_progress_at timestamptz;
update import_batches set last_progress_at = created_at;
alter table import_batches alter column last_progress_at set not null;
