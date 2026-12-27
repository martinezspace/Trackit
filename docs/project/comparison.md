# Other apps

What established apps do well, what they don't, and what TrackIt should take from them. Looked at in December 2026.

Read directly: the help pages of Lunch Money, Emma, Copilot, Simplifi, Rocket Money, Actual and YNAB on money paid back, and Freenance's home page. The rest comes from search summaries of help pages, shops and reviews, so check it before relying on it. Nobody's app was tried out.

## Money friends send back

Someone pays for a holiday house and friends send their shares. The case that started this: a house for about 15,600 PLN in June, with 10,000 PLN sent back by friends in seven payments, some of them in May.

| App | What it does |
|---|---|
| Emma, Simplifi, Copilot, Actual, Monarch | Money back goes into the same category as the expense and lowers it, instead of counting as income |
| Rocket Money | The same for shared bills, and a "Reimbursements" category that counts as neither, for work expenses |
| Lunch Money | Groups the expense and the payments into one entry that shows what you really paid. Or splits off the friends' part into a category that isn't counted |
| YNAB | A category for money you're waiting for. Exact, but a lot of work |
| Revolut, Monzo | Split a payment among people and settle up. Works best when everyone has the same bank |

**TrackIt today does none of this.** Money coming in always counts as income, even when it's filed under Travel (`CategoryKind.of`). June shows income and spending both too high, and a savings rate of about -13%. With the money back taken off the house it would be about -2%, and the year about 64% instead of 59%.

**Proposed:**
1. Money received in a spending category lowers that category instead of counting as income, as in most of these apps. It covers small things such as a shared pizza by itself.
2. "Others paid part of this" on an expense: TrackIt lists money from people around that time, and the user ticks who paid. It counts in the expense's month, which the simple way gets wrong when friends pay earlier or later. The expense then shows "Your part". Lunch Money's grouping is the closest.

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

All proposed.

1. **Money paid back** (above). It makes numbers wrong today.
2. **When a bank stops updating:** the day of the last update and a reminder before consent ends. It's the biggest complaint about the biggest app.
3. **Recurring payments:** subscriptions and bills found in the transactions, what they cost a year, and when a price goes up.
4. **How long it would last:** net worth divided by a usual year's spending. One number, once spending is right.
5. **Treasury bonds**, with the other things added by hand.

## What not to take

- Stock scores, hedge fund filings and price alerts: that's another product.
- Sending everyone's transactions to an AI to sort them. Rules and good guesses sort most of them without it.
- Seeing nothing until something is paid for, after the user has already connected a bank.
- Budgets that need care every day.

## Sources

[Lunch Money](https://support.lunchmoney.app/finances/transactions/transactions), [Emma](https://help.emma-app.com/en/article/handling-shared-bills-reimbursements-18gqbvi/), [Simplifi](https://support.simplifi.quicken.com/en/articles/8229807-tracking-shared-expenses), [Copilot on refunds](https://intercom.help/copilotmoney/en/articles/5325170-refund-transactions) and [recurring payments](https://help.copilot.money/en/articles/9778259-recurrings-tab-overview), [Rocket Money](https://help.rocketmoney.com/en/articles/3584529-working-with-reimbursements-shared-bills), [Actual](https://actualbudget.org/docs/budgeting/returns-and-reimbursements), [YNAB](https://support.ynab.com/en_us/reimbursements-in-ynab-H1W7ilhC5), [Monarch on budgets](https://help.monarchmoney.com/hc/en-us/articles/360048883631-Understanding-Your-Budget-in-Monarch) and [couples](https://help.monarch.com/hc/en-us/articles/20926382202004-Monarch-for-Couples), [Revolut](https://help.revolut.com/en-AU/help/app-features/splitting-expenses-with-group-bills/), [Monzo](https://monzo.com/features/monzo-split), [Freenance](https://freenance.io/), [Finary reviews](https://www.producthunt.com/products/finary?page=10), [getquin review](https://benzinga.com/money/getquin-review), [Blossom review](https://thecollegeinvestor.com/67038/blossom-social-review/), [myfund.pl](https://www.sii.org.pl/14814/znizki/narzedzia-dla-inwestorow/myfundpl.html)
