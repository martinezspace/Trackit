-- Savings bonds of the treasury (EDO, COI and others). What each series pays comes from the Ministry of Finance's file.
create table bond_series (
    series         varchar(7) primary key,      -- EDO1236: ten years, due in December 2036
    isin           varchar(12),
    margin         numeric(8, 6),               -- added to inflation or the NBP rate after the first period
    interest       numeric(10, 2),              -- in zł for one bond, only for three-month bonds
    exchange_price numeric(10, 2),              -- paid by someone who exchanges bonds that are due
    source         varchar(500) not null        -- the file's address, to know when there's a newer one
);

create table bond_rates (
    series varchar(7)    not null references bond_series,
    period int           not null,              -- from 1
    rate   numeric(8, 6) not null,              -- for a whole year, 0.0535 is 5.35%
    primary key (series, period)
);

-- Bonds of one series are worth different amounts, depending on the day they were bought, so each day is an instrument
-- of its own. The series can be missing from bond_series for the first days of its month.
create table treasury_bonds (
    instrument_id uuid primary key references instruments,
    series        varchar(7) not null,
    bought_on     date       not null,
    unique (series, bought_on)
);
