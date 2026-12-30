# Screens

What to design and when it gets built. Milestones are from the [roadmap](../project/roadmap.md). **Phone** marks screens that also get a phone preview now.

Every screen also needs its empty, loading and error versions. For a new user, the empty version is the first thing they see.

## Main navigation

Dashboard, Investments, Banking, Social, Profile, Settings. The sidebar also lists the accounts, to switch between one, several or everything, and later between you, your partner and both.

What each page shows and how it reacts is in [interactions](interactions.md).

Banking and Social are in the menu from the start, and say that they aren't ready yet until their milestones are live.

## Start (milestone 2)

| Screen | Purpose | Phone |
|---|---|---|
| Sign in and sign up | Google or email | Yes |
| First steps | Choose currency and language, then add the first account | Yes |

## Dashboard (milestone 2)

| Screen | Purpose | Phone |
|---|---|---|
| Dashboard | Net worth, its change, chart over time, allocation, accounts, goals | Yes |
| Goal | Adding, changing and removing one | Yes |

## Investments (milestone 2)

| Screen | Purpose | Phone |
|---|---|---|
| Accounts | All accounts with value and last update | Yes |
| Account | Its holdings, history, cash and imports | Yes |
| Holdings | Everything owned, sorted and grouped | Yes |
| Instrument | Price chart with your trades marked, lots, profit, dividends | Yes |
| Transactions | Everything that happened, also with sold shares. Search and filter are built, cancelling and adding by hand aren't | Yes |
| Import: choose | Broker or "Other", then upload | |
| Import: match columns | Say what each column of an unknown file is, and check what would be added before saving. The same for banks | Yes |
| Import: result | New, duplicate, skipped and failed, with reasons | |
| Confirm instrument | "Is this the same share?" | |
| Bonds | The treasury bonds on an account, adding some, giving them back early | Yes |
| Assets (hidden for now) | Property and what it's worth, adding and changing it, estimating a flat. On a phone it opens from the Dashboard | Yes |
| Loans and cars | What's left to pay, refinancing, and a car's falling value | |

## Analysis (milestones 2 and 4)

| Screen | Purpose | Phone |
|---|---|---|
| Performance | Growth, return, money invested, yearly comparison | Yes |
| Allocation | By instrument, type, currency, country and account | |
| Profit and dividends | Realised profit, dividends and fees per year | |
| Cashflow | Income, spending and savings rate | Yes |

## Banking (milestone 4)

| Screen | Purpose | Phone |
|---|---|---|
| Connect a bank | Choose the bank, explain what's read, hand over to the bank | Yes |
| Budget | Limits per category and the month or week they're for, own and household | Yes |
| Connection status | Last sync, consent end date, renew or remove | |
| Transactions | Search, filter, categorise, mark Personal or Household | Yes |
| Categories and rules | Manage them, and test a rule before saving | |
| Transfers to confirm | Suggested matches between own accounts | |

## Social (milestone 5)

| Screen | Purpose | Phone |
|---|---|---|
| Feed | Posts from people you follow | Yes |
| Write a post | Pick recent trades, write, publish or dismiss | Yes |
| Post | Full text and comments | Yes |
| Profile | Posts and portfolio split, yours and others' | Yes |
| People | Search, requests, followers, blocked | |
| Partner | Invite, what gets shared, end the link | |
| Notifications | Requests, comments, invitations | Yes |

## Settings (milestones 2 to 5)

| Screen | Purpose | Phone |
|---|---|---|
| Preferences | Currency, language, theme | |
| Privacy | What followers see, with a preview | |
| Your data | Export and delete account (built), access log | |

## After 1.0

Trip groups: group list, group, add an expense, settle up. Not designed in detail yet.

## Order for Figma

1. Dashboard, in 2-3 directions
2. Tokens and components from the chosen one
3. Holdings, Instrument and the import screens, which test tables, charts and forms
4. The rest of milestone 2
5. Banking and Social
6. Phone previews
