# social-service

People and how they relate: profiles, settings, follows, partners, posts and notifications. New service, built in milestone 5. Schema: [social-db](../db/social-db.md).

User settings such as currency and language are needed from milestone 2. Until this service exists, the web app keeps them in the browser *(proposed)*.

## Who can see what

| | Stranger | Follower | Partner | You |
|---|---|---|---|---|
| Name, handle and picture | Yes | Yes | Yes | Yes |
| Trade posts and comments | No | Yes | Yes | Yes |
| Savings rate, performance and growth, in percent | No | If you allow it | Yes | Yes |
| Portfolio split in percent | No | If you allow it | If you allow it | Yes |
| Net worth and amount saved | No | If you allow it, off at the start | If you allow it | Yes |
| Amounts of single holdings | No | **Never** | If the account is household | Yes |
| Bank transactions | No | **Never** | Only those marked household | Yes |

Two rules keep this safe:

- **Social never stores amounts.** It asks for percentages only. Net worth and amount saved are fetched from Analytics on request, and only while the user shares them.
- **Refuse when unsure.** If permission can't be confirmed, the answer is no.

## Follows

```mermaid
stateDiagram-v2
    [*] --> Requested: ask to follow
    Requested --> Following: accept
    Requested --> [*]: decline or withdraw
    Following --> [*]: unfollow, remove or block
```

Two people who follow each other are shown as friends. Blocking removes both follows and hides each from the other.

## Partner

- One person invites, the other accepts. One partner at a time.
- Either can end it at any moment, effective on the next request.
- The partner sees only what is marked household. Each bank transaction is marked Personal or Household when it comes in, and nothing is assumed: an unsorted one counts as personal.
- The invitation lists exactly what will be shared before it's accepted.

## Trade posts

1. An import finishes, or a trade is added by hand.
2. If there are trades from the last 14 days without a post, one window lists them.
3. The user picks any, writes about the decision and publishes, or dismisses all. Dismissed trades aren't offered again.
4. A post stores the instrument, buy or sell, and share of portfolio **at that moment**. Later changes in the portfolio don't alter it. If the user shares their portfolio in posts, it also stores the split in percent before and after the trade.
5. The text can be edited later and is then marked as edited.

Text is stored as Markdown and edited in a visual editor. HTML in it is never trusted, because other people will see it.

If the underlying trade is cancelled, the author is asked whether to delete the post.

## Comments and notifications

Comments are visible to whoever can see the post. The post's author can remove any comment, and comment authors can remove their own.

In-app notifications cover follow requests, accepted requests, comments and partner invitations.

## Trip groups (after 1.0)

A temporary group for shared costs, such as a holiday.

- Members are TrackIt users or guests who are just a name.
- An expense is typed in or picked from your own bank transactions. The group sees only its name, date and amount.
- Expenses can be split equally, by share or by exact amount, in different currencies.
- At the end, TrackIt works out who pays whom with as few payments as possible. It doesn't move the money.
- A settled group is closed and becomes read-only.

This is the one place where users see amounts from people who aren't their partner, so it keeps its own tables and permission checks. It can become its own service if it grows.
