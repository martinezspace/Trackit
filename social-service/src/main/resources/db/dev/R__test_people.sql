-- Made-up people for trying social features on your own machine. Never loaded anywhere else.
-- The web app's dev server can act as any of them (Settings, "Test user"). The first user, ...0001, is you:
-- you make your own profile in the app.
insert into profiles (user_id, handle, display_name, bio, created_at, updated_at) values
    ('00000000-0000-0000-0000-000000000002', 'ola', 'Ola', 'Index funds and a bit of CD Projekt.', '2026-01-10', '2026-01-10'),
    ('00000000-0000-0000-0000-000000000003', 'adam', 'Adam', null, '2026-02-03', '2026-02-03'),
    ('00000000-0000-0000-0000-000000000004', 'kasia', 'Kasia', 'Dividends first.', '2026-03-21', '2026-03-21')
on conflict do nothing;

insert into settings (user_id, share_net_worth, updated_at) values
    ('00000000-0000-0000-0000-000000000002', false, '2026-01-10'),
    ('00000000-0000-0000-0000-000000000003', false, '2026-02-03'),
    ('00000000-0000-0000-0000-000000000004', true, '2026-03-21')
on conflict do nothing;

-- Ola and Adam are friends, Adam follows Kasia, and Kasia is waiting for Ola to accept her
insert into follows (follower_id, followee_id, status, requested_at, accepted_at) values
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000003', 'ACCEPTED', '2026-02-04', '2026-02-04'),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000002', 'ACCEPTED', '2026-02-04', '2026-02-05'),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000004', 'ACCEPTED', '2026-03-22', '2026-03-22'),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000002', 'REQUESTED', '2026-03-22', null)
on conflict do nothing;
