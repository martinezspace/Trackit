# social-db

Schema for the new [social-service](../architecture/social-service.md). Logins and passwords are in Cognito, not here. The [shared conventions](investment-db.md) apply.

**No money in this database**, apart from the trip groups planned for later.

```mermaid
erDiagram
    profiles ||--|| settings : has
    profiles ||--o{ follows : "follows / followed by"
    profiles ||--o{ partnerships : in
    profiles ||--o{ posts : writes
    posts ||--o{ comments : has
    profiles ||--o{ notifications : receives
```

## Version 1.0

Built so far: `profiles` without `avatar_key` and `deletion_requested_at`, and `settings` (`V1__profiles.sql`); `follows`, with `requested_at` and `accepted_at`, and `blocks`, with `blocked_at` (`V2__follows.sql`); `posts`, `post_split` and `dismissed_trades` (`V3__posts.sql`). Currency, language and theme stay in the browser.

```
profiles
  user_id                   the Cognito ID, also the key
  handle (unique, lowercase), display_name, bio?, avatar_key?
  deletion_requested_at?

settings                    what followers see, made with the profile
  user_id                   references profiles, deleted with it
  share_savings_rate, share_performance, share_net_worth_growth    on by default
  share_portfolio_split     on by default, in percent only
  share_portfolio_in_posts  off by default
  share_amount_saved, share_net_worth                             off by default

follows
  follower_id, followee_id
  status           REQUESTED | ACCEPTED
  key (follower_id, followee_id)

blocks
  blocker_id, blocked_id
  key (blocker_id, blocked_id)

partnerships
  inviter_id, invitee_id
  status           INVITED | ACTIVE | ENDED
  accepted_at?, ended_at?, ended_by?
  at most one ACTIVE per person

posts
  author_id, trade_id, side (BUY | SELL), traded_on
  instrument_id, instrument_name, ticker?
  percent_before?, percent_after?   share of the portfolio the day before and on the day, when posted
  body                      Markdown, at most 5,000 characters
  published_at, edited_at?
  unique (author_id, trade_id)

post_split                  the whole portfolio, only when shared in posts at the time
  post_id, position
  instrument_id?            none for the cash
  name, ticker?, percent_before?, percent_after?

dismissed_trades            so a trade isn't offered twice
  user_id, trade_id, dismissed_at

comments
  post_id, author_id, body, edited_at?, deleted_at?, deleted_by?

notifications
  user_id, type, actor_id?, subject_id?, read_at?

access_log
  viewer_id, owner_id, what, at

deletion_progress           GDPR deletion across services
  user_id, service, completed_at?
```

- **One active partner** needs care: a person can be either the inviter or the invitee, so a simple unique index isn't enough. Store one row per person in a helper table, with the person as the key.
- **The percentages can still hint at amounts** if someone knows how many shares a person bought. They're rounded to one decimal place, and the number of shares is never stored.

## After 1.0: trip groups

```
groups
  name, currency, created_by, settled_at?

group_members
  group_id, user_id?, guest_name?      exactly one of the two

expenses
  group_id, paid_by, name, spent_on
  amount, currency, rate               rate to the group's currency
  bank_transaction_id?                 visible only to the person who added it

expense_shares
  expense_id, member_id, amount

settlements
  group_id, from_member, to_member, amount, paid_at?
```

Shares must add up to the exact total. When splitting leaves a remainder, such as 10.00 between three people, the extra cent goes to a set person instead of vanishing.
