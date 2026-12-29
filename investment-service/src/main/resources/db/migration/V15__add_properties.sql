-- Flats, houses and land the user owns, always in zł. Found by the government's address lookup, and flats are valued
-- from the register of real sale prices.
create table properties (
    id         uuid primary key,
    user_id    uuid          not null,
    type       varchar(20)   not null,
    name       varchar(100)  not null,
    address    varchar(300),
    north      numeric(10, 2),                  -- where it is, in metres (EPSG:2180, used by Polish registers)
    east       numeric(10, 2),
    area       numeric(10, 2),                  -- m²
    share_pct  numeric(5, 2) not null,          -- how much of it is the user's
    sold_on    date,
    estimated  boolean       not null,          -- TrackIt keeps valuing it, instead of counting what the user typed
    checked_on date,                            -- when nearby sales were last looked up, also when there were too few
    created_at timestamptz   not null default now()
);
create index on properties (user_id);

-- What the whole of it was worth on a day, whatever the user's share is
create table property_values (
    property_id uuid          not null references properties,
    value_date  date          not null,
    value       numeric(19, 2) not null,
    source      varchar(10)   not null,         -- PAID, OWN (typed in) or ESTIMATE
    low         numeric(19, 2),                 -- of an estimate, with what it's based on
    high        numeric(19, 2),
    sales       int,
    distance    int,                            -- the furthest of those sales, in metres
    newest_sale date,
    primary key (property_id, value_date)
);
