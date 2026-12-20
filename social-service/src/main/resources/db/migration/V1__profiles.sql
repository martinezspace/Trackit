-- Who someone is to others. The user's ID is the one every service uses, later the login's.
create table profiles (
    user_id      uuid primary key,
    -- Written in lower case, so that one handle can't be taken twice in different letters
    handle       varchar(30)  not null unique check (handle = lower(handle)),
    display_name varchar(60)  not null,
    bio          varchar(300),
    created_at   timestamp(6) not null,
    updated_at   timestamp(6) not null
);

-- What followers see. Percentages are shared at the start, amounts only once the user allows them.
create table settings (
    user_id                  uuid primary key references profiles on delete cascade,
    share_savings_rate       boolean      not null default true,
    share_performance        boolean      not null default true,
    share_net_worth_growth   boolean      not null default true,
    share_portfolio_split    boolean      not null default true,
    share_portfolio_in_posts boolean      not null default false,
    share_amount_saved       boolean      not null default false,
    share_net_worth          boolean      not null default false,
    updated_at               timestamp(6) not null
);
