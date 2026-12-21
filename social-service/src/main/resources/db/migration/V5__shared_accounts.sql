-- The investment accounts a user shows their followers, each on its own. An account that isn't here isn't shared,
-- so a new one never is until they say so. The public name is what followers call it, instead of its kind and broker.
create table shared_accounts (
    user_id     uuid         not null references profiles on delete cascade,
    account_id  uuid         not null,
    public_name varchar(40),
    shared_at   timestamp(6) not null,
    primary key (user_id, account_id)
);

-- Each shared account shows its own split, so the switch for the whole portfolio's goes
alter table settings drop column share_portfolio_split;

-- The account a post is about, named as it was when posted. Null on posts from before accounts were shared one by one.
alter table posts
    add column account_type varchar(20),
    add column broker       varchar(60),
    add column account_name varchar(40);
