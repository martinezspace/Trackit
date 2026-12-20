-- Closing an account hides it, and its history still counts until this day
alter table bank_accounts add column closed_on date;

-- Categories every user has. The web app names them in the user's language by their code.
alter table categories add column code varchar(30);
create unique index categories_code on categories (code) where code is not null;

insert into categories (id, name, type, is_system, sort_order, created_at, code) values
    (gen_random_uuid(), 'Groceries', 'DEBIT', true, 10, now(), 'GROCERIES'),
    (gen_random_uuid(), 'Eating out', 'DEBIT', true, 20, now(), 'EATING_OUT'),
    (gen_random_uuid(), 'Transport', 'DEBIT', true, 30, now(), 'TRANSPORT'),
    (gen_random_uuid(), 'Housing', 'DEBIT', true, 40, now(), 'HOUSING'),
    (gen_random_uuid(), 'Bills', 'DEBIT', true, 50, now(), 'BILLS'),
    (gen_random_uuid(), 'Shopping', 'DEBIT', true, 60, now(), 'SHOPPING'),
    (gen_random_uuid(), 'Health', 'DEBIT', true, 70, now(), 'HEALTH'),
    (gen_random_uuid(), 'Entertainment', 'DEBIT', true, 80, now(), 'ENTERTAINMENT'),
    (gen_random_uuid(), 'Subscriptions', 'DEBIT', true, 90, now(), 'SUBSCRIPTIONS'),
    (gen_random_uuid(), 'Travel', 'DEBIT', true, 100, now(), 'TRAVEL'),
    (gen_random_uuid(), 'Cash', 'DEBIT', true, 110, now(), 'CASH'),
    (gen_random_uuid(), 'Bank fees', 'DEBIT', true, 120, now(), 'FEES'),
    (gen_random_uuid(), 'Taxes and ZUS', 'DEBIT', true, 130, now(), 'TAXES'),
    (gen_random_uuid(), 'Other', 'DEBIT', true, 140, now(), 'OTHER_SPENDING'),
    (gen_random_uuid(), 'Salary', 'CREDIT', true, 150, now(), 'SALARY'),
    (gen_random_uuid(), 'Refunds', 'CREDIT', true, 160, now(), 'REFUNDS'),
    (gen_random_uuid(), 'Interest', 'CREDIT', true, 170, now(), 'INTEREST'),
    (gen_random_uuid(), 'Other income', 'CREDIT', true, 180, now(), 'OTHER_INCOME'),
    (gen_random_uuid(), 'Investing', 'BOTH', true, 190, now(), 'INVESTING'),
    (gen_random_uuid(), 'Own transfer', 'BOTH', true, 200, now(), 'OWN_TRANSFER');
