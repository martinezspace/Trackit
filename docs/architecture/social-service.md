# social-service

People and how they relate: profiles, settings, follows, partners, posts and notifications. New service, built in milestone 5. Schema: [social-db](../db/social-db.md).

Currency, language, theme, hidden amounts and how returns are shown stay in the browser. Only what other people's view depends on is kept here.

## Built so far

Port 8083, database `socialdb` on 5435. Like the others, it takes the user from `X-User-Id` and returns `ProblemDetail` errors, with 400 for both `IllegalArgumentException` and `IllegalStateException`.

| Endpoint | What it does |
|---|---|
| `GET /api/profile` | The user's own profile with what followers see. 404 until it's made |
| `PUT /api/profile` | Makes the profile the first time, changes name, handle and bio after |
| `PATCH /api/profile/sharing` | Turns switches on or off. A missing one is left as it is |
| `GET /api/people?query=` | Handles that start with the text and names that contain it, at most 20, from 2 letters |
| `GET /api/people/{handle}` | Someone's page: who they are, how the user is connected to them, and their counts |
| `GET /api/followers`, `/following`, `/follow-requests`, `/blocks` | The user's lists. Following includes requests not yet answered |
| `POST`/`DELETE /api/follows/{id}` | Ask to follow, or unfollow and withdraw |
| `POST /api/follow-requests/{id}/accept`, `DELETE /api/follow-requests/{id}` | Answer a request |
| `DELETE /api/followers/{id}` | Remove a follower |
| `PUT`/`DELETE /api/blocks/{id}` | Block and unblock |

- `ProfileService` checks the handle: an `@` in front is dropped and capitals become small, then it must be 3 to 30 letters without accents, digits, dots or underscores, starting with a letter or digit. A taken handle is refused, also when two people save it at the same moment (the unique index).
- Making a profile also makes its switches: percentages on, amounts and portfolio circles in posts off. A profile without the row shares nothing (refuse when unsure).
- `PeopleService` shows other people with how the user is connected to them (`PersonResponseDTO`: `following` is `NONE`, `REQUESTED` or `FOLLOWING`, plus `followsYou` and `requestedYou`). `FollowService` changes follows. Each action is safe to repeat, and the profile counts followers, following and requests waiting.
- Following and blocking need the user's own profile ("Make your profile first"). Someone blocked either way is answered as missing everywhere: search, their page and following. Blocking back is allowed, so that one side unblocking doesn't undo both.
- Nothing reads the switches for other people yet: a person's page shows who they are and their counts, not their numbers. The web app's "View as follower" is worked out in the browser from them.
- `src/main/resources/db/dev` adds three made-up people (Ola, Adam, Kasia, IDs ending 2 to 4) under the `local` profile only. Ola and Adam are friends, Adam follows Kasia, and Kasia waits for Ola to accept her. Settings, "Test user" switches the dev server to one of them (a cookie that `vite.config.ts` turns into `X-User-Id`), so that social features can be tried from both sides.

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
