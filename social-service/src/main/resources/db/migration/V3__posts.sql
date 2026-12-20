-- A post about one trade. It keeps the instrument and its share of the author's portfolio as they were when it was
-- posted, in percent, so later changes don't alter it. Never amounts or numbers of shares.
create table posts (
    id              uuid         primary key,
    author_id       uuid         not null references profiles (user_id) on delete cascade,
    trade_id        uuid         not null,
    side            varchar(4)   not null check (side in ('BUY', 'SELL')),
    traded_on       date         not null,
    instrument_id   uuid         not null,
    instrument_name varchar(200) not null,
    ticker          varchar(30),
    -- Null when it wasn't known
    percent_before  numeric(4, 1),
    percent_after   numeric(4, 1),
    -- Markdown, which the web app shows without any HTML in it
    body            text         not null check (length(body) <= 5000),
    published_at    timestamp    not null,
    edited_at       timestamp,
    unique (author_id, trade_id)
);

create index posts_author on posts (author_id, published_at desc);

-- The whole portfolio before and after the trade, kept only when the author shares it in posts. Cash has no instrument.
create table post_split (
    post_id        uuid         not null references posts (id) on delete cascade,
    position       int          not null,
    instrument_id  uuid,
    name           varchar(200) not null,
    ticker         varchar(30),
    percent_before numeric(4, 1),
    percent_after  numeric(4, 1),
    primary key (post_id, position)
);

-- Trades the user chose not to write about, so they aren't offered again
create table dismissed_trades (
    user_id      uuid      not null references profiles (user_id) on delete cascade,
    trade_id     uuid      not null,
    dismissed_at timestamp not null,
    primary key (user_id, trade_id)
);
