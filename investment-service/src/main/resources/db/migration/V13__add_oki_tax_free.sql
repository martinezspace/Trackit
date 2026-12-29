-- Whether an instrument counts towards the tax-free 100,000 zł on an OKI. Empty until the user says, and then it's
-- guessed, because the law goes by the currency of the company's share capital, which no file or price provider gives.
alter table user_instruments add column oki_tax_free boolean;
