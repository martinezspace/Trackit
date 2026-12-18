-- The browser now loads logos straight from their provider
drop table instrument_logos;

-- Prices now cover at least a year, so ask for all of them again
update provider_symbols set checked_at = '2000-01-01';
