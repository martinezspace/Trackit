# Other apps

What established apps do well, what they don't, and what TrackIt should take from them. Looked at in December 2026.

Read directly: the help pages of Lunch Money, Emma, Copilot, Simplifi, Rocket Money, Actual and YNAB on money paid back, and Freenance's home page. The rest comes from search summaries of help pages, shops and reviews, so check it before relying on it. Nobody's app was tried out.

## Money friends send back

Someone pays for a holiday house and friends send their shares, some before it's paid and some after.

| App | What it does |
|---|---|
| Emma, Simplifi, Copilot, Actual, Monarch | Money back goes into the same category as the expense and lowers it, instead of counting as income |
| Rocket Money | The same for shared bills, and a "Reimbursements" category that counts as neither, for work expenses |
| Lunch Money | Groups the expense and the payments into one entry that shows what you really paid. Or splits off the friends' part into a category that isn't counted |
| YNAB | A category for money you're waiting for. Exact, but a lot of work |
| Revolut, Monzo | Split a payment among people and settle up. Works best when everyone has the same bank |

**What TrackIt does** (since 27 December 2026):
1. Money received in a spending category, or from family and friends, lowers that category instead of counting as income, as in most of these apps. It covers small things such as a shared pizza by itself.
2. "Others paid part of this" on an expense: TrackIt lists money received around that time, and the user ticks who paid. It counts in the expense's month, which the simple way gets wrong when friends pay earlier or later. The expense then shows "Your part". Lunch Money's grouping is the closest. TrackIt also asks by itself when several people sent money around a larger expense, with the likely payments ticked.

For example, with 5,000 of salary and a house for 4,000, of which friends sent 3,000: counted as income, the month saves 50% (4,000 of 8,000). Taken off the house, it saves 80% (4,000 of 5,000).

Splitting costs and reminding people who owe stays with [trip groups](roadmap.md#after-10).

## The apps

| App | Good at | Not good at | For TrackIt |
|---|---|---|---|
| [Monarch](https://www.monarch.com) | Budget, net worth and investments in one place. Partner included | Connections that break, sometimes unnoticed, are the usual complaint. A partner sees every account and transaction | Show clearly when a bank stopped updating. Our choice of what a partner sees is better |
| [Copilot](https://copilot.money) | A short list of new transactions to look through. Subscriptions and bills with what's left to pay this month | Apple first | Take recurring payments. Sorting by groups already does what the list does |
| [Freenance](https://freenance.io) | The closest one: Polish banks, XTB, treasury bonds from PDF, net worth, and how many years you could live without working | $100-300 a year, XTB only from the middle plan. Also stock scores, hedge fund filings and an AI assistant, which pull it in many directions | Take the "how long would it last" number and, later, treasury bonds |
| [Finary](https://finary.com) | Net worth of everything owned, fee scanner | Reviews mention bugs and the price | Fees of funds, maybe later |
| [getquin](https://www.getquin.com), [Blossom](https://apps.apple.com/us/app/blossom-social-investing/id1592237485) | Sharing a portfolio without amounts, and holdings confirmed by the broker | getquin: details behind a paywall after connecting. Blossom: updates take days | We already share percentages only, from imported trades |
| [Portfolio Performance](https://www.portfolio-performance.info) | Exact returns, free | Desktop only, hard to set up | Compare our returns with it as a test |
| [myfund.pl](https://myfund.pl) | Polish assets, many brokers, comparing with an index | Only investments | Comparing with an index |
| [YNAB](https://www.ynab.com) | Budgets people stick to | Needs daily attention | Not our way: TrackIt should be right by itself |

## What to take, in order

The first four are built, the last is proposed.

1. **Money paid back** (above).
2. **When a bank stops updating:** the day of the last update and a reminder before consent ends. It's the biggest complaint about the biggest app.
3. **Recurring payments:** subscriptions and bills found in the transactions, what they cost a year, and when a price goes up.
4. **How long it would last:** net worth divided by a usual year's spending. One number, once spending is right.
5. **Treasury bonds** and **property** (built on 29 December 2026), then loans and cars.

## Their websites

The home pages of eight apps, opened in a browser on 28 December 2026: Monarch, Copilot, Freenance, Finary, getquin, Sharesight, Kubera and myfund.pl. Snowball Analytics didn't load, and Lunch Money showed almost nothing.

| What they do | Who | For TrackIt |
|---|---|---|
| One short sentence on top, one button, the app right below | All | Have it, with the ridge instead of a phone |
| Whose accounts work, by name or number | Copilot, Sharesight, Monarch, Finary, getquin, myfund.pl | **Added:** the banks and brokers whose files work |
| How to start, in three steps | Freenance, Finary | **Added** |
| One feature at a time, a drawing beside a sentence | Monarch, Copilot, getquin, Finary | Have it, and ours move |
| A part about privacy and only being able to read | Finary, getquin, myfund.pl | Have it |
| One number as the promise: "how many years you could live without working" | Freenance | "How long it would last" is built. Next, show it here |
| Ready for OKI from January 2027 | myfund.pl | Say it once it's true |
| Ratings, number of users, press | Finary, getquin, Sharesight, Kubera, Copilot | Not until they're real |
| A demo without an account | myfund.pl links one | Have it, with a tour |
| Cookie banner over the page | Six of the eight | Don't need one, and it shows |
| An AI assistant as the main thing | Copilot, Freenance, getquin | No |

## What people say about their design

Read on 30 December 2026, before the redesign: three pages of [Finary's thread](https://community.finary.com/t/la-vue-patrimoine-fait-peau-neuve/37858) about its new net worth page (about 60 posts), two pages of [Monzo's](https://community.monzo.com/t/app-evolution-new-look-monzo-app-feedback-megathread/141702) about its new Home, and reviews in the App Store and on Product Hunt. Revolut's and YNAB's come only from search summaries, because their pages no longer open. People who write are mostly those who are annoyed, so this shows what goes wrong, not how often.

| App | What people like | What annoys them |
|---|---|---|
| Finary (June 2026) | The new look: clearer, modern | The split by kind of asset disappeared (about 20 people), and changing the period no longer changes each asset's result (about 10). Accounts of different kinds thrown together. One more click to the positions |
| Monzo (2022-23) | "A big improvement", nicer | One feed mixes own and joint payments and can't be filtered. Totals that can't be split. The lower half of Home is "a bit of a mess". Two taps where one was enough |
| Revolut | Quick access to everything | One user counted 23 buttons on Home. Invitations and rewards take the place of payments. Basic things are hard to find |
| YNAB | The method | The look changes every few months without getting better. More taps to enter a payment. Pop-ups |
| Copilot | "A genuine joy to use", graphs that make people want to check their money | A summary where you can't choose the category. No total for a category since January. The website can do less than the phone |
| Monarch | "Very simple, very clean", little to do by hand | Some learning at the start |
| Blossom | Easy to understand | Nothing about the design in the reviews read |

Nothing was found about the design of myfund.pl or Freenance that wasn't written by a competitor, and nothing at all about Zecca.

**Rules for every direction**, from the above:
1. One main thing on a page. Home fits on one screen of a computer.
2. A period changes every number on the page, down to a single share.
3. What someone owns by kind and by account is at most one tap away, and never only one of the two.
4. Whose money it is, mine or ours, is visible without reading.
5. Nothing on Home advertises anything.
6. What's used every day never takes more taps than today.
7. The website and the phone can do the same.
8. After this, the look changes rarely, and something people use isn't taken away without another place for it.

## Open source parsers

Read on GitHub on 28 December 2026, to compare what ours read with what others found in real files. Only the layouts were used. What we had missed is fixed: ING's unescaped quotes, its unbooked payments and account names without the currency, PKO's places in another order and files with tabs, and another Polish header at Revolut.

| Project | Licence | Reads |
|---|---|---|
| [ike-terminal](https://github.com/pulos-lab/ike-terminal) (Polish) | MIT | BOSSA, mBank, PKO, ING, DEGIRO, Interactive Brokers, XTB, Trading 212. The closest to ours. Our BOSSA, PKO and ING brokerage files are built from its description of real ones |
| [pitownik](https://github.com/karolkieglerski/pitownik) (Polish, PIT-38) | MIT | XTB, Interactive Brokers, Trading 212, Revolut, eToro, E*TRADE |
| [Pitly](https://github.com/volodymyr-kovtun/Pitly) (PIT-38) | MIT | Interactive Brokers, Trading 212 |
| [pit38-calculator](https://github.com/dedefelrodrigues/pit38-calculator) (PIT-38) | MIT | Interactive Brokers, DEGIRO |
| [vestly](https://github.com/oesuosom/vestly) | MIT | XTB, eMakler, Revolut, treasury bonds |
| [portfolio-manager](https://github.com/Zacco1248/portfolio-manager) | MIT | XTB, treasury bonds |
| [stoic-budget](https://github.com/stoic-budget/stoic-budget) | MIT | Over 120 banks, mostly from PDFs |
| [Export to Ghostfolio](https://github.com/dickwolff/Export-To-Ghostfolio) | Apache 2.0 | About 30 brokers, with sample files |

Several Polish home budget projects have no licence or the AGPL, so nothing but the look of the banks' files was taken from them.

## What not to take

- Stock scores, hedge fund filings and price alerts: that's another product.
- Sending everyone's transactions to an AI to sort them. Rules and good guesses sort most of them without it.
- Seeing nothing until something is paid for, after the user has already connected a bank.
- Budgets that need care every day.

## Sources

[Lunch Money](https://support.lunchmoney.app/finances/transactions/transactions), [Emma](https://help.emma-app.com/en/article/handling-shared-bills-reimbursements-18gqbvi/), [Simplifi](https://support.simplifi.quicken.com/en/articles/8229807-tracking-shared-expenses), [Copilot on refunds](https://intercom.help/copilotmoney/en/articles/5325170-refund-transactions) and [recurring payments](https://help.copilot.money/en/articles/9778259-recurrings-tab-overview), [Rocket Money](https://help.rocketmoney.com/en/articles/3584529-working-with-reimbursements-shared-bills), [Actual](https://actualbudget.org/docs/budgeting/returns-and-reimbursements), [YNAB](https://support.ynab.com/en_us/reimbursements-in-ynab-H1W7ilhC5), [Monarch on budgets](https://help.monarchmoney.com/hc/en-us/articles/360048883631-Understanding-Your-Budget-in-Monarch) and [couples](https://help.monarch.com/hc/en-us/articles/20926382202004-Monarch-for-Couples), [Revolut](https://help.revolut.com/en-AU/help/app-features/splitting-expenses-with-group-bills/), [Monzo](https://monzo.com/features/monzo-split), [Freenance](https://freenance.io/), [Finary reviews](https://www.producthunt.com/products/finary?page=10), [getquin review](https://benzinga.com/money/getquin-review), [Blossom review](https://thecollegeinvestor.com/67038/blossom-social-review/), [myfund.pl](https://www.sii.org.pl/14814/znizki/narzedzia-dla-inwestorow/myfundpl.html)
