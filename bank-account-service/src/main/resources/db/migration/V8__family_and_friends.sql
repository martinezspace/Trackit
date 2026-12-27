-- Money sent to people and received from them. It counts as spending or income by its direction.
update categories set sort_order = 145 where code = 'OTHER_SPENDING';

insert into categories (id, name, type, is_system, sort_order, created_at, code) values
    (gen_random_uuid(), 'Family and friends', 'BOTH', true, 140, now(), 'FAMILY_FRIENDS');
