# How pages behave

What each page shows and what every click and hover does, since the [redesign](../project/decisions.md#redesign). Why it's like this is in [decisions](../project/decisions.md), and how it looks in the [brief](brief.md). The same rules apply in every palette and on a phone.

## Everywhere

**Hover, focus and press**
- Anything clickable gets a slightly lighter background and a pointer. Anything that doesn't react isn't clickable.
- Keyboard focus shows a ring in the main colour.
- Hover only ever adds detail. On a phone the same detail comes from a tap.
- A name that needs explaining has an "i" next to it. Pointing at it, or pressing it on a phone, shows what the name means.

**Menu**
- Home, Investments, Banking, Social and Profile. The user's picture opens Settings, and next to it are the eye that hides amounts and the palettes.
- On a computer the accounts are under Investments and Banking, each with a checkbox. The ticked ones are what the page shows, and the others are quieter. Clicking a name shows only that account, a checkbox adds one or takes it away, and "All accounts" brings them all back. At least one is always chosen. The arrow hides the list until it's pressed again, and nothing else opens or closes it.
- On a tablet the menu is a column of icons, and on a phone it's at the bottom.
- Social shows how many notifications are new, checked every minute.
- With a partner, one Me / Household switch is at the top of the menu ("Us" where there's little room). It works on Home, Investments and Banking, and the menu keeps the choice between them. In the household view no accounts can be chosen.

**Pages of a section**
- Investments, Banking and Social have their pages as tabs at the top. A tab shows only once there's something in it, as with Recurring.
- Before the tabs of Investments and Banking is what the page is about: "All accounts", one account's name, or "2 of 3 accounts". Pressing it opens the same list as in the menu. When it's not all of them it stands out, and a cross shows all again. On a phone it's in the bar at the top.
- A page inside a section, such as one share, has the way back in place of the tabs. It names the page the user came from and leads to the same place on it, with the same filters and as many rows shown. Someone who came straight there goes one step up.
- Closing a window leaves the page exactly where it was, and the browser's back button doesn't open it again.
- Nothing moves while numbers load: their place is kept free.

**Period**
- Home, Investments and Profile: 1D, 5D, 1M, 3M, This year, 1Y, All, and a calendar for any two dates. Prices come once a day, so 1D is the change since the previous close.
- Banking: a month, a year, or any two dates, with arrows to the one before and after.
- The choice is part of the page's address, so the back button and bookmarks work, and it's kept between pages of a section.
- The calendar for two dates has lists of months and years. It opens on the period chosen before, and the first click starts a new one.

**Charts and circles**
- A chart has round amounts on the right, a quiet grid and a legend. The main line has the main colour. A thinner one is what to compare with: money put in, or the month before.
- Pointing at a day shows its date and every number of it.
- The line of money put in starts at the value on the period's first day, so the gap is what was earned in that period.
- Pointing at a part of a circle shows its amount in the middle and highlights its row, and the other way round. Clicking it does the same as clicking the row.
- The five biggest parts have a colour each, the same in the table, and the others share a quiet one.

**Forms, windows and waiting**
- A window opens over the page, and on a phone it comes up from the bottom. Its main button is the last one. Esc, the cross and the page behind it close it.
- Details of a transaction are a panel beside the list, so the list stays in place. On a phone it comes up from the bottom. Shares and people have a page of their own.
- A day in a form is chosen in the same calendar everywhere, never the browser's own. What comes from a long known list, such as a town for a flat, is suggested while it's typed, without Polish letters too, and Enter takes the first.
- A question comes first only when something can't be undone, or when other people will notice.
- While loading, earlier numbers stay visible but faded. What failed says so, with "Try again". An unknown amount is "–", never 0.
- The eye hides all amounts. Percentages stay. Settings can hide them every time the app opens.
- A page that crashes says so in its own place, and the menu stays. So does an address that doesn't exist.

## Home

- The net worth, with everything in it: investments and bank accounts, always all of them.
- Under it, how much it changed in the chosen period. The change counts money put in, unlike on Investments. When more was put in than there was at the start there's only the amount, because a percentage of the start would say nothing.
- Under the chart, where the change came from: what was put in, what investments earned with their return, and how much the bank accounts changed.

**Needs you** is the only place that asks for attention. Every line says what's wrong and has one button that leads to the exact spot. In this order:
- A bank that hasn't updated for 2 days, whose access ends within 14 days, or has ended. "Renew" goes straight to the bank.
- An account whose amounts don't add up, because older transactions are missing.
- Transactions without a category, shares TrackIt only guessed, a fund it can't place on an OKI, accounts that aren't in TrackIt, and an expense that several people seem to have paid a part of.
- Limits that are used up, will be when the rest of the month goes as usual, or are close. Rent that takes all of its limit on the first isn't one.
- When there's nothing: "All done."

**Edit Home** switches the other panels on and off. Their order never changes, and the choice stays in this browser.

| Panel | At the start | What it shows |
|---|---|---|
| Left this month | On | Income, less what was spent and invested and the bills still to come. Early in the month, last month's income stands in until this one's arrives |
| Coming up | On | The next subscriptions and bills |
| Where it is | On | Every account in one circle with a list. An open fixed-term deposit has its own row |
| Where it went | On | This month's biggest categories, each against the same days of the month before |
| What you own | Off | Shares, funds and money in one circle. A kind opens Investments with only that kind |
| Goals | Off | The same as on Banking's Budget |
| How long it would last | Off | Net worth divided by usual spending, rounded down. Usual is the average of the last 12 full months, and it needs 3 |

Someone without accounts sees how to begin instead: add investments, or add a bank.

## Investments

**Overview**
- Under the value is what was earned in the period, as a percentage and an amount, not how much the value changed. Money added or taken out isn't earned, and buying or selling only moves money between shares and cash.
- Below the chart: money put in (never with a plus, because it isn't a gain), dividends and tax to pay for the year. With an IKE, IKZE, PPE or OKI, a panel shows how much of this year's limit is used.
- The circle shows accounts, or with its switch what all of them hold together, the same share on two accounts once. With one account chosen it shows what's in it, and beside it are its kind, broker and last import.
- The table lists accounts that open to what they hold, with a small line of each one's value. It can be narrowed to one kind, such as stocks. Then every number on the page is only about those.
- A return is what was earned as a share of what was in at the start plus what was put in since. So it always matches the amount next to it. It's never per year, and leaves dividends out unless they're counted in Settings. A single share is the exception: it shows what the ones still held gained since they were bought, as brokers do.
- Only what's held at the end of the period is listed. A closed account keeps its row while the period covers it.
- When a price is missing, the page says what's an estimate.

**Transactions** lists everything that happened in the period, the newest first, also with shares already sold. It can be searched and narrowed to one kind.

**Income and tax** is one year: dividends by month and by who paid them, profit from sales, costs, and how the tax to pay is worked out, with the day it's due. It says which accounts aren't taxed, and that a loss can lower the tax of the next 5 years. The limits of that year are below.

**One share**
- Its price in the period with the average paid and a mark for each purchase, sale and dividend. Pointing at a row of its history highlights its mark, and the other way round. With many marks they're small.
- Its position: worth, paid, profit if sold now, dividends, and everything it earned with the ones already sold, with the tax there would be.
- How big it is among everything, and in each account that holds it.
- Trades of one kind, day and account are one row, such as an order filled in parts. Each says how much the price changed since.
- The pencil changes its kind and country, and merges it with the same one at another broker. That changes only the user's own numbers. "Needs you" goes through new ones, one by one.
- It counts only the chosen accounts. If none of them hold it, the page says which do.

**An account**
- Its own page has its imports, or its bonds. "Edit account" renames it, closes it, reopens it or deletes it for good.
- A closed account leaves the menu and can't be imported into, but its past still counts up to that day. Deleting takes the past out too, so its name has to be typed.
- Adding one asks what kind it is first, with this year's limit, then where it is. Only brokers whose files fit that kind are offered, and "Another broker".
- An account with treasury bonds shows each purchase with its rate and what it's worth. Bonds are added by kind and number, and can be given back early.

**Importing**
- Account, then file. The file leads to the import's own page, which shows progress and can be left. It can be stopped, and a finished one undone.
- The result says what was added, what was there already, what was left out and what couldn't be read, with the reason for each row.
- A file TrackIt doesn't know is **matched by its columns**: each has examples and a guess of what it is, then the words for kinds of transactions, and how dates and amounts are written. Below is what would be added, before anything is saved. The next file like it shows only that result.

## Banking

**Overview**
- What was spent in the period, as a line that adds up day by day, with the period before beside it. Until the period is over, it's compared with the same days of the one before.
- Below: income, what was saved with the savings rate, and what was invested, which isn't spending.
- The circle shows categories of spending, or with its switch where income came from. The list under it has each category's limit, and opens its transactions.
- Then what's coming, what's left this month and the latest transactions. With one account chosen, its balance over time and its bank are here too.
- Moving money between one's own accounts is neither income nor spending. Money from family and friends lowers what was spent on them. When more came back in a category than was spent there, the rest is under Income with "More came back than you spent".

**Transactions**
- By day, with each day's total. They can be searched by shop, person or amount ("250" finds 250.00 to 250.99), and narrowed to spending, income, moved money or without a category.
- **One transaction:** its category, everything the bank said, and a note. Choosing a category offers to do the same from now on, which makes a rule. With a partner, a Personal switch keeps it from them.
- An expense has "Others paid part of this": tick who paid from the money received around that time, and your part is worked out. That money then lowers the expense, and links to it instead of having a category.

**Budget**
- A month that can start on any day, or a week that can start on any weekday. What's left doesn't carry over. It's named after the month that holds most of its days.
- The limits and how much of each is used, then the categories without one, each with what's usually spent and "Set". All limits are changed in one window, and an empty field is no limit.
- **Savings rate:** what share of income was left each month, for 6 or 12 months or by year. A bar leads to its month.
- **Goals:** something to save for (with an optional day, and what to put aside each month until then), savings every month, an emergency fund in months of usual spending, and net worth (around when it's reached at the pace so far). A named goal follows an account's balance, or an amount typed in.

**Recurring**
- Subscriptions and bills found in the transactions: what's next, what each costs, and what they all cost in a year. It says when a price went up, and by how much a year.
- "Not recurring" hides one, and it can be shown again.

**Windows**
- **Sort:** every transaction without a category, a group at a time, the largest first. One choice sorts the whole group and is remembered.
- **Accounts not in TrackIt:** the bank with the last four digits, whose it is, and what moved. Each can be added, or answered with "Mine, but don't add it" or "Not mine", and isn't asked about again.
- **Connect a bank:** choose it, go to the bank, and come back to what arrived: the accounts, how far back they go and what's left to sort. Those it isn't open to are told so, and led to importing.
- **Import:** a file from any bank TrackIt knows says itself whose it is. It's asked only when nothing fits. Any other file is matched by its columns, as for brokers.

**Household**
- What both spent from accounts shared with their payments, by category and day by day, and who paid how much. It says who paid more as a plain fact, without assuming how costs should be split.
- Its budget is seen and changed by both. There's no savings rate and no goals, because only spending is shared.
- When only one shares payments, or neither does, the page says so and leads to Settings.

## Social

- **Posts** are the user's own and those of people they follow. A post has the instrument, whether it was bought or sold, and its share of the account before and after, as two rings. Never amounts. The rings show everything in the account only when the author chose that.
- Beside the rings is the share's price, with a circle on the day of the trade and how much it changed since. Pressing it opens the whole chart in a window, for 1 month, 3 months, 1 year or everything there is, with the price at the end of that day. It's the market's price: what the author paid isn't shown. When the user has the share too, the window leads to their own page of it.
- Pointing at a share in someone's circle, on a post or a profile, shows its price over 3 months. Pressing it opens the same window, without a circle.
- New trades are offered above the posts and on a finished import: "Write a post", or "Not now", which stops offering them. The window says who will see the post. Only trades in accounts the user shares can be posted about.
- A post's own page has its comments, the oldest first. Your own comment can be changed and deleted, and on your own post anyone's can be deleted. So can the post, each in a window. A changed post says "edited".
- **People** are beside the posts on a wide screen and always have their own tab: who wants to follow you, whom you follow with their return this year, and people you may know, followed by those you already follow. Never based on what someone owns, and not sorted by return, so that it doesn't become a contest. Blocked people are there too.
- "Follow" turns into "Requested" until they accept.
- **Notifications** are requests, acceptances, invitations to a household and comments. Opening the page marks them as seen, and the new ones stay marked until you leave. A request is answered in its row, and a comment opens its post.

## Profile

- The user's page as others see it. Each number and each investment account says who sees it, "Followers" or "Only you", and pressing that changes it. Amounts (net worth, amount saved) and accounts start as "Only you". An account can have another name for followers.
- "As followers see it" leaves out everything that isn't shared.
- Savings rate, return, how much the net worth grew, net worth and the amount saved. Growth is named apart from the return, because money put in makes it grow too.
- Each account is its return and what it holds, as shares in a circle with a list, never as amounts.
- Dividends and milestones are only for the user.
- Followers, following and requests each open their list in a window. Without a profile, the page is a form for the name, handle and a few words.
- **Someone else's page** shows what they share once they accept. The button with "Following" also has "Share a household" and "Block". Blocking is asked first.
- **A household** is started, answered and ended in a window over the other's page. Before inviting or accepting, each chooses what the other will see, with everything off at the start.

## Settings

Six topics, each a page of its own. On a wide screen the others stay on the left, and on a phone each says what it's set to now.

| Topic | What's in it |
|---|---|
| Colours | The palettes, another one for the night or the day, and less movement |
| Language and currency | Both, whether dividends count in returns, and whether amounts are hidden when the app opens |
| Accounts and banks | Every account with when it was last updated, to rename, close, reopen or delete, and each bank's access |
| Categories and rules | The rules, with how many payments each decides, and one's own categories. A rule says what it would change before it's saved |
| Household | Who it's with, and what each sees |
| Your data | Downloading everything, logging out, the demo, and deleting everything after typing DELETE |

Only on one's own machine, "Your data" also has "Test user", to act as one of the made-up people or as Guest.

## Before logging in

- The landing page has the app itself in the middle, drawn with made-up numbers, and the bar at the top with "Try the demo" always in view. **Features** explains everything the app does, with a list on the left that marks the part being read. **Banks and brokers** and **Questions** are pages of their own. Every other address shows the login.
- The demo (`/demo`) is the whole app with made-up people and money. A bar at the top says so, starts the tour and leaves. Changes work until the page is loaded again. What needs a server, such as importing or connecting a bank, says that it works with an account.
- The tour starts by itself once in a browser tab. It darkens all but one part of a real page and explains it, in seven steps. Between them a pointer travels to what has to be pressed, and only then the page changes. Esc and "Stop" end it.
- Someone new, without accounts and a profile, is greeted after logging in and shown where to add investments and a bank, what Social is for and where it all comes together. Who finished the demo's tour in the same browser gets only the first two.
- With less movement, on the device or in Settings, nothing travels: everything is in its place at once.
- The privacy policy and the terms are linked from all of these and from Settings.
