-- One-way follows that the other person approves. Two people who follow each other are friends.
create table follows (
    follower_id  uuid        not null references profiles (user_id) on delete cascade,
    followee_id  uuid        not null references profiles (user_id) on delete cascade,
    status       varchar(10) not null check (status in ('REQUESTED', 'ACCEPTED')),
    requested_at timestamp   not null,
    accepted_at  timestamp,
    primary key (follower_id, followee_id),
    check (follower_id <> followee_id)
);

create index follows_followee on follows (followee_id, status);

-- Blocking ends follows both ways and hides each person from the other
create table blocks (
    blocker_id uuid      not null references profiles (user_id) on delete cascade,
    blocked_id uuid      not null references profiles (user_id) on delete cascade,
    blocked_at timestamp not null,
    primary key (blocker_id, blocked_id),
    check (blocker_id <> blocked_id)
);

create index blocks_blocked on blocks (blocked_id);
