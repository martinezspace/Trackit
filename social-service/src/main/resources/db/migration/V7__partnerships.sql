-- Two people sharing a household: one invites, the other accepts. Only what still holds is kept, so declining,
-- withdrawing and ending delete the row. A later partnership of the same two has another id, so nothing marked for
-- the earlier one comes back with it.
create table partnerships (
    id          uuid      primary key,
    inviter_id  uuid      not null references profiles (user_id) on delete cascade,
    invitee_id  uuid      not null references profiles (user_id) on delete cascade,
    invited_at  timestamp not null,
    -- None while the invitation waits
    accepted_at timestamp,
    check (inviter_id <> invitee_id)
);

-- Two people have one partnership or invitation between them, whoever invited
create unique index partnerships_pair on partnerships (least(inviter_id, invitee_id), greatest(inviter_id, invitee_id));
-- One invitation at a time, since one partner is all there can be
create unique index partnerships_one_invitation on partnerships (inviter_id) where accepted_at is null;
create index partnerships_invitee on partnerships (invitee_id);

-- Both people of each accepted partnership. The key is what keeps anyone from having two partners.
create table partners (
    user_id        uuid primary key references profiles (user_id) on delete cascade,
    partnership_id uuid not null references partnerships (id) on delete cascade
);

create index partners_partnership on partners (partnership_id);
