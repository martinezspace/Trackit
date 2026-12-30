# social-db

Schema for the new [social-service](../architecture/social-service.md). Logins and passwords are in Cognito, not here. The [shared conventions](investment-db.md) apply.

**No money in this database**, apart from the limits of a household's budget, and the trip groups planned for later.

```mermaid
erDiagram
    profiles ||--|| settings : has
    profiles ||--o{ follows : "follows / followed by"
    profiles ||--o{ partnerships : in
    profiles ||--o{ posts : writes
    posts ||--o{ comments : has
```

## Version 1.0

Built so far: `profiles` without `avatar_key` and `deletion_requested_at`, and `settings` (`V1__profiles.sql`); `follows`, with `requested_at` and `accepted_at`, and `blocks`, with `blocked_at` (`V2__follows.sql`); `posts`, `post_split` and `dismissed_trades` (`V3__posts.sql`); `comments`, deleted for real rather than hidden (`V4__comments.sql`); `shared_accounts`, and the account on `posts`, without `settings.share_portfolio_split`, since each shared account shows its own split (`V5__shared_accounts.sql`); `profiles.notifications_seen_at` (`V6__notifications.sql`); `partnerships` and `partners` (`V7__partnerships.sql`); `household_sharing` and `household_accounts` (`V8__household_sharing.sql`); `household_budgets` and `household_budget_limits` (`V9__household_budgets.sql`). Currency, language and theme stay in the browser.

```
profiles
  user_id                   the Cognito ID, also the key
  handle (unique, lowercase), display_name, bio?, avatar_key?
  notifications_seen_at?    the newest notification seen, none before the first look (V6)
  deletion_requested_at?

settings                    what followers see, made with the profile
  user_id                   references profiles, deleted with it
  share_savings_rate, share_performance, share_net_worth_growth    on by default
  share_portfolio_in_posts  off by default
  share_amount_saved, share_net_worth                             off by default

shared_accounts             investment accounts followers see, none at the start (V5)
  user_id                   references profiles, deleted with it
  account_id                investment-service's, no foreign key
  public_name?              what followers call it, else its kind and broker
  shared_at
  key (user_id, account_id)

follows
  follower_id, followee_id
  status           REQUESTED | ACCEPTED
  key (follower_id, followee_id)

blocks
  blocker_id, blocked_id
  key (blocker_id, blocked_id)

partnerships                an invitation until accepted, deleted when declined, withdrawn or ended (V7)
  id                        what's shared carries it, so a later partnership doesn't bring it back
  inviter_id, invitee_id    reference profiles, deleted with them
  invited_at, accepted_at?
  unique pair, whoever invited, and one waiting invitation per inviter

partners                    both people of each accepted partnership (V7)
  user_id                   the key, so nobody has two partners
  partnership_id            deleted with it

household_sharing           what each of the two shares, chosen when inviting or accepting (V8)
  partnership_id, user_id   the key, deleted with the partnership
  follower_view             whether the partner sees what followers see

household_accounts          accounts shared with the partner, none at the start (V8)
  partnership_id, user_id   deleted with the partnership
  account_id                investment-service's or bank-account-service's, no foreign key
  level                     HOLDINGS for an investment account, BALANCE or PAYMENTS for a bank one
  key (partnership_id, user_id, account_id)

household_budgets           the budget two partners keep together (V9)
  partnership_id            the key, deleted with it
  kind (MONTH | WEEK), start_day, currency

household_budget_limits
  partnership_id, category  the key. A system category's code, or "own:" and the name of one that people made
  name?, amount

posts
  author_id, trade_id, side (BUY | SELL), traded_on
  instrument_id, instrument_name, ticker?
  account_type?, broker?, account_name?   the account as followers saw it named, none on posts before V5
  percent_before?, percent_after?   share of the account the day before and on the day, when posted
  body                      Markdown, at most 5,000 characters
  published_at, edited_at?
  unique (author_id, trade_id)

post_split                  the account's whole split, only when shared in posts at the time
  post_id, position
  instrument_id?            none for the cash
  name, ticker?, percent_before?, percent_after?

dismissed_trades            so a trade isn't offered twice
  user_id, trade_id, dismissed_at

comments
  post_id, author_id
  body                      Markdown, at most 2,000 characters
  written_at, edited_at?

access_log
  viewer_id, owner_id, what, at

deletion_progress           GDPR deletion across services
  user_id, service, completed_at?
```

- **One active partner** needs care: a person can be either the inviter or the invitee, so a simple unique index isn't enough. That's what `partners` is for, with one row per person.
- **Notifications have no table.** They're read from `follows`, `partnerships` and `comments`, so they can't outlive what they're about.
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
