-- The user has said who paid back a part of this expense, or that nobody did, so TrackIt doesn't suggest it again
alter table transactions add column repayments_answered boolean not null default false;
update transactions set repayments_answered = true
where id in (select repays_id from transactions where repays_id is not null);
