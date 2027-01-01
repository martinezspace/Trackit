# social-service

People and how they relate: profiles, settings, follows, partners, posts and notifications. New service, built in milestone 5. Schema: [social-db](../db/social-db.md).

Currency, language, colours, hidden amounts and how returns are shown stay in the browser. Only what other people's view depends on is kept here.

## Built so far

Port 8083, database `socialdb` on 5435. Like the others, it takes the user from `X-User-Id`, which the login filter fills in, and returns `ProblemDetail` errors, with 400 for both `IllegalArgumentException` and `IllegalStateException`.

| Endpoint | What it does |
|---|---|
| `GET /api/profile` | The user's own profile with what followers see. 404 until it's made |
| `PUT /api/profile` | Makes the profile the first time, changes name, handle and bio after |
| `PATCH /api/profile/sharing` | Turns switches on or off. A missing one is left as it is |
| `GET /api/people?query=` | Handles that start with the text and names that contain it, at most 20, from 2 letters |
| `GET /api/people/{handle}` | Someone's page: who they are, how the user is connected to them, and their counts |
| `GET /api/people/{handle}/numbers?from=&to=&currency=` | What someone shares for a period, for them, the followers they accepted and a partner they show it to |
| `GET /api/followers`, `/following`, `/follow-requests`, `/blocks` | The user's lists. Following includes requests not yet answered |
| `POST`/`DELETE /api/follows/{id}` | Ask to follow, or unfollow and withdraw |
| `POST /api/follow-requests/{id}/accept`, `DELETE /api/follow-requests/{id}` | Answer a request |
| `DELETE /api/followers/{id}` | Remove a follower |
| `PUT`/`DELETE /api/blocks/{id}` | Block and unblock |
| `GET /api/household`, `DELETE /api/household` | The user's partner and since when, whom they invited, who invited them, and what the user shares. Deleting ends it for both |
| `POST`/`DELETE /api/partner-invitations/{id}`, `POST /api/partner-invitations/{id}/accept` | Invite a partner, withdraw or decline, accept. Inviting and accepting carry what the user shares, nothing without it |
| `PUT /api/household/{id}/sharing` | Changes what the user shares with the partner or the one they invited, all of it at once |
| `GET /api/household/money?from=&to=&currency=` | The shared accounts of both: worth per day, holdings, and whose they are |
| `GET /api/household/costs?from=&to=&currency=`, `GET /api/household/payments?from=&to=&category=&page=` | What both spent from accounts shared with their payments: who paid and on what, and the payments, 20 at a time |
| `GET /api/household/costs/days?from=&to=&currency=` | How much both had spent up to each day of a period |
| `GET /api/household/budget?on=&currency=`, `PUT /api/household/budget` | The limits both partners keep for shared costs, how much of each is spent, and replacing them |
| `GET /api/people/suggestions` | People followed by those the user follows, at most 5 |
| `GET /api/offered-trades`, `POST /api/offered-trades/dismiss` | Trades of the last 14 days without a post, and stop offering them |
| `POST /api/posts`, `GET`/`PATCH`/`DELETE /api/posts/{id}` | Write about an offered trade, read one post, change its text, delete it |
| `GET /api/feed?before=`, `GET /api/people/{handle}/posts?before=` | Posts of the user, those they follow and a partner who shows them, or of one person, 20 at a time |
| `GET /api/notifications?before=`, `GET /api/notifications/new`, `PUT /api/notifications/seen` | What others did that concerns the user, 20 at a time, how many are new, and marking them seen up to a moment |
| `GET`/`POST /api/posts/{id}/comments`, `PATCH`/`DELETE /api/comments/{id}` | A post's comments, the oldest first, write one, change your own, delete your own or any on your post |
| `GET /api/my-data`, `DELETE /api/my-data` | Everything about the user from every service as one ZIP file, and deleting all of it with the login. See [privacy](security-and-privacy.md#privacy-rights) |

- `MyDataService` asks the other services for their part (`MyDataClient`) and adds this one's (`ProfileData`). The download is all or nothing. Deleting goes investments, banking, profile, login, and can be repeated.
- `CognitoLogins` deletes the login, only where `app.delete-logins` is on, which is the live server. Its role may do nothing else in the pool. Elsewhere the login stays and starts empty.
- `ProfileService` checks the handle: an `@` in front is dropped and capitals become small, then it must be 3 to 30 letters without accents, digits, dots or underscores, starting with a letter or digit. A taken handle is refused, also when two people save it at the same moment (the unique index).
- Making a profile also makes its switches: percentages on, amounts and portfolio circles in posts off. A profile without the row shares nothing (refuse when unsure).
- `PeopleService` shows other people with how the user is connected to them (`PersonResponseDTO`: `following` is `NONE`, `REQUESTED` or `FOLLOWING`, plus `followsYou`, `requestedYou` and `partner`: `NONE`, `INVITED`, `INVITED_YOU` or `PARTNER`, always with the user, never with somebody else). `FollowService` changes follows. Each action is safe to repeat, and the profile counts followers, following and requests waiting.
- Following and blocking need the user's own profile ("Make your profile first"). Someone blocked either way is answered as missing everywhere: search, their page and following. Blocking back is allowed, so that one side unblocking doesn't undo both.
- `Audience` is the one place that says who sees what someone shows their followers: they, the followers they accepted, and their partner if they switched that on (`household_sharing.follower_view`). Only `CommentRepository.toldTo` repeats it, inside its query, so change both.
- `PartnerService` connects partners. It locks both profiles first, as blocking does, so two things done at once can't give anyone two partners or connect people one of whom just blocked the other, and the key of the `partners` table refuses a second partner in any case.
- `HouseholdChoices` keeps what each of the two shares. It takes only the user's own open accounts, investment ones as `HOLDINGS` and bank ones as `BALANCE` or `PAYMENTS`, and asks the other services only about accounts being added, so sharing can always be taken back, even when they're down.
- `HouseholdAccounts` is the one place that says which accounts the two share right now, in full or with payments. An invitation that isn't accepted shares nothing. A bank account both have connected and share, with the same IBAN, is one joint account, read once.
- `HouseholdService` works out the household's money, costs and payments, asking the other services as each owner and only for the shared accounts. The other services take an empty list of accounts as all of them, so `OwnerDataClient` refuses to send one. Payments are only spending: money coming in isn't listed, neither are Personal ones, and the bank's own description and account numbers are never sent.
- `HouseholdBudgetService` keeps one budget for the two (`household_budgets`), which either can change and which ends with the partnership. Categories are kept by their code, or by name for ones people made (`HouseholdCategories`), because each has their own IDs. It asks bank-account-service what each spent, only from accounts shared with their payments and without Personal ones.
- `NumbersService` answers someone's numbers only to those `Audience` names (404 for anyone else and when blocked). It asks only for what's shared: nothing at all when nothing is, no bank data when only investment numbers are. `OwnerDataClient` calls investment-service's `/api/portfolio` and bank-account-service's `/api/bank-summary` and `/api/bank-balances` as the owner, with their `X-User-Id`, as analytics-service does. So, like those, these services must never be reachable from outside except through the gateway.
- `ProfileNumbers` works the numbers out exactly as the web app's Profile does (`features/profile/numbers.ts`, `lib/savings.ts`, `lib/netWorth.ts`), so that followers see what the owner sees. Change them together. Returns are sent as their four percentages, so each viewer sees the kind they chose. Rates and shares are rounded to a tenth of a percent, amounts to whole units, and a service that can't be reached makes its numbers unknown.
- The web app's "View as follower" is worked out in the browser from the switches.
- `PostService` asks investment-service's `/api/portfolio/trades` as the user for the trades it offers, and again when one is posted, so what a post says about the portfolio never comes from the browser. A post is seen by those `Audience` names (404 for anyone else), and only the author changes or deletes it. Pages go by `published_at`: `older` is what to send as `before` for the next one.
- What someone owns (`holdings`) is each instrument, with its ticker, and the cash (without an instrument), as a share of all of it, the same way the web app's Profile works it out.
- Suggestions are never based on what anyone owns, only on who follows whom, and leave out people the user follows, asked to follow or blocked either way.
- Investment accounts are shared one by one (`shared_accounts`, `PUT`/`DELETE /api/profile/accounts/{accountId}`), and only an open account investment-service says is the user's can be. `AccountSharing` says which shared ones are still open, asking investment-service, and none when it can't answer. `NumbersService` gives each one's holdings and, when returns are shared, its return, under its public name, else its kind and broker, and the return of the shared accounts together. Net worth and savings stay of everything.
- `CommentService` keeps comments. Whoever sees a post sees its comments and can write one, and a comment by someone blocked either way with the reader is missing for them, in the count on the post too. Deleting removes it for good.
- `NotificationService` stores no notifications. It reads them from `follows`, `partnerships` and `comments` each time: requests to follow the user, requests of theirs that were accepted, invitations to share a household and those of theirs that were accepted, comments on their posts, and comments written after theirs on a post they still see. So a withdrawn request, a deleted comment, or anyone blocked disappears by itself. Only the time of the newest one seen is kept (`profiles.notifications_seen_at`), and it never goes back. A request already answered isn't counted as new. A new kind of notification needs a query between two moments, and a `NotificationType`.
- `src/main/resources/db/dev` adds three made-up people (Ola, Adam, Kasia, IDs ending 2 to 4) under the `local` profile only. Ola and Adam are friends, Adam follows Kasia, and Kasia waits for Ola to accept her. Once you have a profile, you follow Kasia and Adam asks to follow you. Ola and Kasia show their portfolio in posts, Adam doesn't. Each shares all their accounts, and Kasia calls her Trading 212 one "Dividends". investment-service's `MadeUpPortfolios` gives them accounts and trades at real prices, and `MadeUpPosts` then publishes their posts about those trades the way the app does, and a few comments. Both run only under `local`, for someone who has none yet, so deleting their data and restarting makes them again. Settings, "Test user" switches the dev server to one of them (a cookie that `vite.config.ts` turns into `X-User-Id`), so that social features can be tried from both sides.

## Who can see what

| | Stranger | Follower | Partner | You |
|---|---|---|---|---|
| Name, handle and picture | Yes | Yes | Yes | Yes |
| Trade posts and comments | No | Yes | If you switch on "What your followers see" | Yes |
| Savings rate, performance and growth, in percent | No | If you allow it | As a follower, if you switch that on | Yes |
| Each shared investment account: holdings in percent and its return | No | Only the accounts you share | As a follower, if you switch that on, and in full if you share the account with them | Yes |
| Net worth and amount saved | No | If you allow it, off at the start | As a follower, if you switch that on | Yes |
| Amounts of single holdings | No | **Never** | If you share the account with them | Yes |
| Bank balances | No | **Never** | If you share the account with them | Yes |
| Bank payments | No | **Never** | If you share the account with its payments, except Personal ones | Yes |
| Money coming in | No | **Never** | Not listed, but it shows in a shared balance | Yes |

Two rules keep this safe:

- **Social never stores amounts.** Someone's numbers are worked out on request from Investments and Banking, and only what they share leaves the service.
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

Built, except for marking single payments (below).

- One person invites, the other accepts. One partner at a time, and one invitation of the user's own at a time.
- **Each chooses what the other sees, before inviting or accepting, and everything is off at the start.** Being partners without sharing anything is fine. It's changed any time in Settings, for the next request on.

| What | Choices |
|---|---|
| What the user's followers see (numbers in percent and posts) | Off or on |
| Each investment account | Off or on: what's in it and its return, with amounts |
| Each bank account | Off, balance, or balance and payments |

- Nothing is seen until the invitation is accepted. Either can end it at any moment, effective on the next request. Blocking ends it too.
- Only open accounts can be shared, and one closed later stops being shown. New accounts are never shared by themselves.
- An account shared with its payments shares earlier ones too, and new ones by themselves. One payment can be marked Personal (`transactions.is_household` false in bank-account-service), which leaves it out everywhere for the partner. Nothing tells the partner that something was left out. A balance still includes it.
- The Household view adds up what both share, on Home, Investments and Banking. Banking shows spending only: the total, how it added up day by day (`GET /api/household/costs/days`), who paid, and categories. Money sent to the partner counts as spending, unless it's marked Personal.
- Accounts are shown under the name their owner gave them.
- Inviting someone who has a partner isn't refused, because that would tell the user they have one. The invitation waits, and they can't accept it until they end theirs.
- Nothing is kept of a partnership that ended or an invitation that was declined. What was shared belongs to that partnership (`partnership_id`), so another one with the same person starts from nothing.

Next: marking a single payment **Household** from an account that isn't shared. It can be remembered for its shop, off by default and for new ones only, with the choice to mark earlier ones too.

## Trade posts

1. An import finishes, or a trade is added by hand.
2. If there are trades from the last 14 days without a post, the finished import and the Social page offer them, and "Write a post" lists them in a window.
3. The user picks any, writes about the decision and publishes, or dismisses all. Dismissed trades aren't offered again.
4. Only trades in accounts the user shares are offered. A post stores the instrument, buy or sell, its share of that account **at that moment**, and the account's name as followers see it. Later changes don't alter it. If the user shares their portfolio in posts, it also stores the account's split in percent before and after the trade. Posts from before accounts were shared one by one have no account, and their percentages are of everything.
5. The text can be edited later and is then marked as edited.

Text is stored as Markdown, at most 5,000 characters, and written with buttons for bold, italic, lists and links, and a preview. The web app shows only those (`components/Markdown.tsx`), never HTML, because other people will see it, and a link opens only http or https.

Not built yet: if the underlying trade is cancelled, the author is asked whether to delete the post.

## Comments and notifications

Comments are visible to whoever can see the post. The post's author can remove any comment, and comment authors can remove their own. Built.

In-app notifications cover follow requests, accepted requests and comments, on the user's posts and after theirs on someone else's. Partner invitations and their acceptance too. Built.

## Trip groups (after 1.0)

A temporary group for shared costs, such as a holiday.

- Members are TrackIt users or guests who are just a name.
- An expense is typed in or picked from your own bank transactions. The group sees only its name, date and amount.
- Expenses can be split equally, by share or by exact amount, in different currencies.
- At the end, TrackIt works out who pays whom with as few payments as possible. It doesn't move the money.
- A settled group is closed and becomes read-only.

This is the one place where users see amounts from people who aren't their partner, so it keeps its own tables and permission checks. It can become its own service if it grows.
