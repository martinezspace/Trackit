# How pages behave

What each page shows and what every click and hover does, in the chosen look (Dusk with Map's sidebar). From Marcin's notes of 16 December 2026. The same rules apply to the light theme and phones.

Lines marked **(proposed)** fill gaps in those notes and aren't confirmed.

## Everywhere

**Hover, focus and press**
- Anything clickable gets a slightly lighter background and a pointer. Anything that doesn't react isn't clickable.
- Keyboard focus shows a ring in the accent colour.
- Hover only ever adds detail. On a phone the same detail comes from a tap. (see the [brief](brief.md))

**Sidebar**
- Menu, then accounts with their amounts. Clicking an account shows only that one, and a checkbox adds more. "All accounts" clears the choice. (proposed)
- With a partner, a Me / Household switch sits at the top of Dashboard, Investments and Banking, and the menu keeps the choice between them. The household view lists no accounts to choose, but can show only one person's.
- At least one account always stays chosen. "All accounts" brings them all back.
- Investments lists only investment accounts, Banking only bank accounts. Social, Profile and Settings list none. (proposed)

**Period**
- Dashboard and Investments: 1D, 5D, 1M, 3M, This year, 1Y, All, and a calendar button for any two dates.
- Prices come once a day, so 1D is the change since the previous close and has no line within the day.
- The choice is kept when moving between these two pages, and it's part of the page address, so the back button and bookmarks work. (proposed)
- Every number and table on the page follows the chosen period and accounts, and says which period it covers.

**Charts**
- There's a value axis with round numbers. The grey line is money put in, the solid one includes returns, without a text explaining it. The grey line starts at the value on the period's first day, so the gap is what was earned in that period. (start point proposed)
- When bank accounts are included and the period is longer than about 3 months, the chart uses one point per month. Otherwise every salary and rent payment makes it jagged. (proposed)
- Hovering shows a vertical line on the nearest day, with the date, value, money put in and the difference.
- Dragging from one day to another shows the change between them, and "Zoom in" makes that the period. (proposed)
- Circle charts: hovering a slice highlights it and its row in the list, and shows its name, amount and share in the middle. Clicking does the same as clicking the row.
- Hovering a row highlights only that row. For a stock inside an account, the account's slice lights up too, or its own while the circle shows holdings.

**Details, messages and waiting** (proposed)
- A transaction opens in a panel on the right, so the list stays in place. On a phone it slides up from the bottom. Instruments and people get their own page.
- Edits save immediately and offer "Undo". A confirmation question appears only for things that can't be undone or that other people will see.
- While loading, earlier numbers stay visible but faded. If a source fails, its last values stay, with their date.
- The eye button hides all amounts. Percentages stay.

## Dashboard

Built for the investment accounts. Bank accounts and things entered by hand join it when they exist.

- The main number is net worth, with everything combined.
- **One** change under it, for the chosen period, as a percentage and an amount. It replaces the fixed three (this month, 3 months, this year). The change counts money put in, unlike on Investments. When more was put in during the period than there was at its start, there's only the amount, because the change is mostly new money and a percentage of the start says nothing.
- Under the change, how long the net worth would last with usual spending: "Enough for 2.6 years of usual spending", rounded down, with an "i" that says how it's worked out. Usual is the average of the last 12 full months, or fewer when there's less history. It isn't shown with fewer than 3 full months, when something is unknown, or for a period that ended before today.
- No Import button. Imports are on Investments and Banking.
- The three tables follow the period and the accounts:
  - **Change:** titled after the period. The change, then money put in and earned by investments, which add up to it, and the return, the same as on Investments.
  - **What you own:** value at the end of the period, share, and change during it. Clicking a kind opens Investments with that kind.
  - **Where it is:** the same per account. Clicking one selects it. An open fixed-term deposit has its own row, which leads to the transaction that opened it. With one investment account selected, this table goes away and "What you own" lists its instruments.

## Investments

- Same periods as the Dashboard, plus an Import button.
- Under the value is what was earned during the period, as a percentage and an amount, not how much the value changed. Money added or taken out isn't earned, and selling or buying only moves money between shares and cash. Below the chart: money put in (never with a plus, because it isn't a gain), dividends and tax the broker took. With one IKE, IKZE or PPE account, also how much of this year's limit was paid in. With an OKI, also the estimated OKI tax for the year and how much of the tax-free 100,000 zł is used, and a notice for each fund TrackIt can't place, leading to the question.
- Only investments count. The middle of the circle is an amount in PLN, and banks aren't a slice.
- All accounts: circle by account, and rows that expand to their instruments. A switch above the circle shows what all accounts hold together instead, with the same share on two accounts as one slice. One account: circle by instrument, with logo and ticker.
- On a wide screen, instruments have columns for shares, average price and current price. On a phone the number of shares and the current price are under the name.
- Returns are on money put in: what was earned as a share of what was in at the start of the period plus everything put in during it. So a return always matches the money earned next to it, and adding an account that did worse always lowers a total. It doesn't count when the money went in, and it's never per year. In Settings the user can choose time-weighted returns instead, which is what funds and indexes report. The other kind is below the chart. With a year or more of money in, the time-weighted one is per year (CAGR), written as "a year", or "/yr" in a table. Returns leave dividends out unless the user counts them in Settings. Below the chart there's also tax withheld by the broker and an estimate of the Belka tax to pay for the year. A single share is the exception: it shows what the ones still held gained since they were bought, as brokers do.
- Names that need explaining have an "i" next to them. Pointing at it, or pressing it on a phone, shows what the name means.
- A single day in a form is chosen in the same calendar (`DateInput`), never in the browser's own. It opens on the chosen day or today, and a day that isn't required can be cleared.
- What comes from a long known list, such as a town or a street, is suggested while it's typed (`SuggestionInput`): the first letters of any word are enough, without Polish letters too, Enter takes the first, and the next field gets the focus.
- The calendar for two dates has lists of months and years, so a long period is a few clicks. It opens on the period chosen before, with its days marked, and the first click starts a new one.
- When something is missing (older files, a price) the page says what, and offers to import the older files or to leave that account out. Until market prices are connected, it says that the value is an estimate.
- Investments can be narrowed to one kind, such as stocks, with the row of kinds above the table. Then the main number, chart, return and table are only what's of that kind and held at the end, as on the Dashboard, without cash, tax to pay and yearly limits. The kind is in the address, so it stays when the period or the accounts change.
- The table lists only what's held at the end of the period. Sold shares are under "All transactions", which follows the same period and accounts, and can be narrowed down by kind and name.
- Instruments show the company's logo, or their first letter when there is none. Pages with logos end with "Logos by Elbstream".
- An account shown alone has a link to its past imports.
- The arrow expands a row, the account's name selects it, and an instrument opens its page. Column headers sort. (proposed)
- **An account's page** can rename it, close or reopen it, or delete it for good, from one window. So can Settings, which lists every account, and Investments with one account chosen. Deleting asks for the account's name to be typed, because it takes out its past too. A closed account leaves the menu and can't be chosen or imported into, but its past still counts up to the day it was closed, so earlier values and returns don't change. In a period it counts in, it's still a row in the tables, saying when it was closed and leading to its page. Settings lists closed accounts, and its page and Settings can reopen one.
- **Adding an account** asks what kind it is first (regular, IKE, IKZE, OKI, PPK, PPE, shares from an employer, other), with this year's limit, and then offers only the brokers whose files TrackIt can read for it, plus another broker.
- **Import** opens a window: account, then file. Sending the file leads to the import's own page, which shows progress and then the result. (proposed) While it runs, it can be stopped, which also takes out what it saved. If it stopped halfway, the page says how many transactions it had saved and offers to take them out. A finished import can be undone too. Each of these asks first.

## One instrument

- Price chart with a value axis and marks for buys, sells and dividends.
- **Transaction history** with a filter: all, buys, sells, dividends. It replaces "Purchases".
- Hovering a row highlights its mark on the chart, and the other way round. Clicking opens the details in a panel on the right, or from the bottom on a phone. Trades and dividends of one kind, day and account are one row and one mark, such as an order filled in parts, so the counts match. With many marks they're small dots.
- A sale's panel says what it earned over what was paid for those shares.
- Opened from All transactions, the link back says Transactions and leads to the same place in that list, with the same filters and as many rows shown. It stays while panels open and close.
- **Your position** starts with the value and what the shares held gained since they were bought, the same as in the table on Investments. Below is what it earned in the chosen period with the sold ones included, with its return. When the first purchase was later than the period's start, it says since when. Everything below it covers the time until today: what was paid, profit from sales, dividends, then realised profit (sales and dividends, taxed in the year they happen) with an estimate of this year's Belka tax, apart from unrealised profit on what is held with the tax if it was sold today. The average price and the current price are next to each other. The percentage next to the price is how much the price changed.
- The chart shows the whole period, also before the first purchase. Prices go back at least a year.
- A tax or fee on its own is listed under All, without a mark.
- TrackIt says when it only guesses what an instrument is. The user confirms its kind and country, and whether it's the same as one at another broker. The notice on the Investments page goes through all of them, one by one. A merge can be undone.
- The page counts only the chosen accounts. If none of them hold the stock, it says so, names the accounts that do, and offers to show all accounts.

## Banking

**Choosing a period**
- Choose a year, then a month or several. Arrows step to the previous and next one. (arrows proposed)
- The budget period is a month that can start on any day, or a week that can start on any weekday. Unspent money doesn't carry over. It's named after the month that holds most of its days: starting on the 25th, "December" means 25 November to 24 December.
- With several months, limits are added together and averages per month appear. (proposed)
- Looking at an earlier period is clearly marked, with a button back to the current one. (proposed)

**Budget**
- It's part of "Where it went", not a section of its own: each category there with a limit shows a bar of how much of it is used, and what's left. So a limit nothing was spent on isn't shown. With a budget, categories without a limit have no bar. All the limits together, and the days left, are at the top, with the button that changes them.
- When the budget's days aren't the calendar month's, the limit says its own days and amount.
- The limits, and the month or week they are for, are set in one window. An empty field is no limit.
- A notice on Banking and the Dashboard names the limits that are used up, that will be when the rest of the period goes as usual (from half of the limit), or that are 80% used while more usually comes. Rent paid on the first that takes all of its limit isn't warned about. All of them are in one box.
- In the household view it's the household's budget, which both partners see and change.

**Income**
- Shown next to spending, split by where it came from: salary, bonus, refunds and so on. Money from family and friends lowers what was spent on them instead. Clicking a source shows its transactions.
- Transfers between own accounts are neither income nor spending.

**Goals**
- They're on the Dashboard: something named (a trip, with an optional day and what to put aside each month until then), savings every month, an emergency fund in months of usual spending, and net worth (around when it's reached at the pace so far).
- A named goal follows a linked account's balance, or an amount typed in.

**New transactions**
- From an account shared with its payments, each one is shared by itself. From any other account none is.

**Savings rate**
- Can be expanded to show months, years or chosen dates.
- Hovering shows income, spending and the amount saved. Clicking a month moves the whole page to it.
- The months follow the calendar: 12 months is January to December of the chosen month's year, 6 its half, 24 the year before it too. Clicking a month only moves the highlight, and months still to come keep their place without a bar.

**Household view**
- Shows shared costs and who paid them: the total against the period before, what each person paid, the split per category, and the payments by day with who paid. A category opens to its payments. Only your own payments open.
- Says so when only one of the two shares payments, and leads to Settings when neither does.
- No savings rate or savings goal here. Only spending from shared accounts counts, and money coming in isn't listed.
- Says who paid more as a plain fact ("You paid 2,928 more than Adam"), without assuming how the costs should be split. (proposed)

**Accounts not in TrackIt**
- A notice at the top, also on the Dashboard, says when a bank hasn't updated for 2 days ("Update now"), when its access ends within 14 days, and when it has ended ("Renew access", which goes straight to the bank). With one account chosen, its own panel says it instead.
- A notice asks about an expense that several people seem to have paid a part of, one at a time: "Check who paid" opens the list with the likely payments ticked, "Nobody did" ends the question.
- A notice at the top says how many of the user's accounts are missing, and opens a list: the bank with the last four digits, whose it is, what moved and when. Each can be added, or answered with "Mine, but don't add it" or "Not mine". An answered one isn't asked about again.

**One transaction**
- All the details the bank gave, a note, and the category. After changing the category, it offers to do the same for this shop from now on, which creates a rule. (rule proposed)
- An expense has "Others paid part of this": tick who paid from the money received around that time, with the cost, what was paid back and your part adding up below. It then says how much was paid back, in lists too. Money that pays back an expense has a link to it instead of a category. When more came back in a category than was spent there, the rest is listed in Income with "More came back than you spent".
- With a partner, a Personal switch keeps it from them, and can be changed at any time.

**Import** takes a file from any bank TrackIt knows and says what each account in it got. It asks which account a file is for only when the file doesn't say and nothing in it matches. For any other file, and any other broker, the user **matches the columns**: each with examples from the file and a guess of what it is, then the words for kinds of transactions, how dates and amounts are written, and below it what would be added and which rows wouldn't, before anything is saved. A file like one matched before shows only that result, with the columns folded. **Connect a bank** says it isn't supported yet to those it isn't open to, and leads to importing.

**Subscriptions and bills**
- A panel shows what's paid again and again, the most expensive first, with what it all costs a year and a month, when the next payment is due, and what a price was before it changed. It appears once some are found, and only with all accounts chosen. A window lists all of them, also ones no longer paid, and "Not recurring" hides one, which can be shown again.

## Social

- No Import button.
- Each post shows the percentages ("2.5% to 4.0%") and the label: increased, reduced, new, or sold.
- If the author shares their portfolio, the post also shows it as a circle before and after the change. This is off at the start.
- The changed instrument has the same colour in both circles, and the rest is quieter. Hovering a slice highlights it in both. (proposed)
- On the right are suggested people instead of portfolios: those followed by people you already follow. Never based on what someone owns. "Follow" turns into "Requested" until they approve.
- Above the suggestions is "People you follow": their savings rate and performance this year, or "Not shared". Clicking one opens their profile. It isn't sorted by performance, so it doesn't become a contest. (proposed: so far it lists only their names)
- Above both is "Wants to follow you", with Accept and Decline, when someone asks.
- New trades are offered above the posts and on a finished import: the newest, or how many wait, with "Not now", which stops offering them, and "Write a post". The window lists every one waiting to pick from, says who will see the post, and can stop offering all of them.
- The author's own posts have Edit and Delete, each a window over the post's page. A changed post says "edited".
- A post shows how many comments it has, which opens its page with the comments under it, the oldest first, and a box to write one. Your own comment has Edit, in place, and Delete. On your own post you can delete anyone's comment, after confirming.
- The right side stays in view while the posts scroll. On a phone there is no right side, so Social has two tabs, Posts and People, and People shows how many want to follow you. (proposed: for now the people come after the posts)
- A person's full split is on their profile.
- A post's portfolio lists the instrument of the post first, then the biggest, five in all, each with its logo, before → after. "All N holdings" opens every one in a window.
- On the profile, each investment account is a panel: its return for the period, and what it holds as the circle with names around it, "N holdings" in the middle, and the list with logos beside it, the biggest six, the rest in a window. Pointing at one highlights it in both. Your own view shows every open account under your name for it, shared ones first, each with its badge and the name followers see. Followers see only the shared ones, under that name.
- A post says whose account it's about: "of Kasia's Dividends", "of your IKE · XTB".

## Notifications

- They're part of Social, not a menu item of their own, so that the menu keeps only the main sections. The Social item, in the sidebar and at the bottom on a phone, shows how many are new, checked every minute. "Notifications" at the top of Social opens them.
- The page lists follow requests, accepted requests, invitations to share a household and their acceptance, comments on your posts, and comments written after yours on someone else's post. Opening it marks all of them as seen, and those that were new stay marked until you leave.
- A request is answered in its row, which then offers to follow back. A comment shows its first two lines and opens the post at that comment. The rest open the person's page. (proposed)

## Profile and settings

- Settings is a short list of topics, each with a line saying what's in it: look and currency, accounts, categories, sharing and privacy, household, login and data. Each opens its own page. On a wide screen the other topics stay on the left, and on a phone "Settings" leads back. Links from elsewhere open the right topic.
- Savings rate, amount saved, net worth, performance %, net worth growth %, followers, following and household.
- Performance and net worth growth are labelled separately, because deposits also make net worth grow.
- Followers and following open a list. Household names the partner and leads to its page in Settings: who it is and since when, invitations, and ending it.
- "Share a household" is on a person's page, unless you already have a partner. Inviting, answering and ending are a window over it. Before inviting or accepting you choose what the other will see, with everything off at the start, and Settings has the same choices, saved as they're changed. An invitation is therefore never accepted straight from Notifications: "Answer" opens that window.
- Milestones and dividends are there too, visible only to you.
- Settings decide what is shared, one switch per item, and one per investment account, each off at the start, with a public name to give it (else its kind and broker). Only trades in shared accounts can be posted about, and "Write a post" says so when there's nothing to offer. Amounts (net worth and amount saved) are hidden at the start, because together with the percentages they reveal what each position is worth. "View as follower" shows the result.
- Each number carries a badge, "Followers" or "Only you", which leads to the switch in Settings.
- Without a profile, the page is a form for name, handle and a few words. Editing them later is a window over the page.
- What you own is shown as each holding's share, never an amount, so it reads the same for you and your followers.
- "Your data", in Settings under "Login and data", downloads everything as one file, and opens a window that deletes it. The window lists what goes, says that backups keep it for up to 40 days, and asks for the word DELETE. Then you're logged out. (proposed)
- On your own machine only, Settings has "Test user", to act as one of the made-up people, or as Guest, whom another device on the home network starts as.
- Under the bio: followers, following and, when there are some, requests waiting, each opening its list in a window, and "Find people". Followers see only the numbers.
- A person's page shows Follow (or Follow back), which turns into "Requested" until they accept, and withdraws the request when pressed. A request from them is answered at the top of their page.
- Once they accept you, a person's page shows what they share for the period you pick, in your main currency and with returns the way you chose in Settings. Before that it says what to do.
- Blocking is asked first, then leads back to your profile. Blocked people are listed only in Settings, where they're unblocked.

## Before logging in

- The landing page is at `/` until someone logs in. "See the demo" is always in view: in the header, which stays at the top, or on a phone in a bar at the bottom once the big button is scrolled away. The big one draws the eye with a ring a few times and then stops. The logo's mountains are drawn as a year of net worth, then each feature plays as a small animated drawing beside its text: on a wide screen on a stage that stays while the texts scroll, pushing the last scene up, on a phone under each text. Then how to start in three steps with the banks and brokers whose files work, what TrackIt can't do with your money, and questions and answers. No screenshots, because they're blurry and can't move. Every other address shows the login, which also leads to the demo.
- The demo (`/demo`) is the whole app with made-up people and money. A bar at the top of every page says so, starts the tour and leaves. Changes work until the page is loaded again. What needs a server, such as importing or connecting a bank, says that it works with an account.
- The demo starts its tour by itself, once in a browser tab, and Skip ends it. The tour darkens all but one part of a real page and explains it on a card with Back, Next and Skip. Between steps a pointer (a fingertip on a phone) travels to what has to be pressed, presses it, and only then the page changes and the light glides to the next part, so that you see how to get there. That takes 1 to 3 seconds. Esc ends it.
- Someone new, without accounts and a profile, is greeted after logging in and shown where to add investments and a bank, what Social is for and where it all comes together. Who finished the demo's tour in the same browser gets only the first two. It's asked once, and Settings, "Login and data", leads to the demo again.
- With "reduce motion" set on the device nothing travels: everything is in its place at once.
- The privacy policy and the terms are linked from all of these and from Settings, "Login and data".

## Needs building in the backend

- Reports for a budget's own months and weeks. Reports are by calendar month today.
- Marking a transaction as household, and combining two people's finances.
- Transfers between own accounts must be recognised first (N9 in the [review](../project/review.md)), or savings rate and amount saved are wrong.
- Everything in social, including a portfolio split saved with each post.

## Clickable prototype

`/home/marcin/trackit-designs/prototype/trackit-prototype.html`, outside this repo. It opens in a browser, uses made-up data and follows this page. `trackit-phone.html` next to it shows the phone version. The boards in Figma are made from it by the scripts in its `figma` folder, so change the prototype first and send them again. Pictures of them are in [boards](boards/boards.md).
