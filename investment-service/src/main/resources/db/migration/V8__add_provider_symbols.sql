-- What the price provider calls a listing, and when it was last asked about it.
-- Only one provider is used at a time. After switching, rows of the old one count as never asked.
create table provider_symbols (
    listing_id uuid primary key references listings,
    provider   varchar(50) not null,
    -- empty when the provider doesn't know it
    symbol     varchar(50),
    -- what the provider's prices are in, which can be pence (GBX)
    currency   varchar(3),
    checked_at timestamptz not null
);
