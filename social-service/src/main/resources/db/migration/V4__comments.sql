-- Comments on posts. Seen by whoever sees the post. A deleted one is gone, not kept hidden.
create table comments (
    id         uuid      primary key,
    post_id    uuid      not null references posts (id) on delete cascade,
    author_id  uuid      not null references profiles (user_id) on delete cascade,
    body       text      not null check (length(body) <= 2000),
    written_at timestamp not null,
    edited_at  timestamp
);

create index comments_post on comments (post_id, written_at);
