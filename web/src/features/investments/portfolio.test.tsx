import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeAll, beforeEach, expect, test } from 'vitest'
import { setAmountsHidden } from '@/lib/hiddenAmounts'
import { open } from '@/test/app'
import {
  account,
  backend,
  holding,
  instrument,
  instrumentPosition,
  performance,
  portfolioAccount,
} from '@/test/backend'

// The app loads the calendar when it's first opened, which can take longer than one test is allowed
beforeAll(() => import('@/components/DateRangeCalendar'))

const main = () => within(screen.getByRole('main'))
const loaded = () => screen.findByRole('table')
// The value under a name in the row below the chart
const summary = (name: string) =>
  main().getByText(name, { selector: 'dt, dt > span' }).closest('div')!.querySelector('dd')
const rowNames = () =>
  main()
    .getAllByRole('row')
    .slice(1)
    .map((row) => row.querySelector('.font-semibold.break-words')?.textContent ?? 'Cash')

beforeEach(() => {
  setAmountsHidden(false)
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Trading', brokerName: 'Trading 212' })]
  backend.portfolio = [
    portfolioAccount({
      performance: performance({ value: '3000.00', returnPct: '2.00' }),
      cash: '500.00',
      holdings: [
        holding({ instrumentId: 'n1', name: 'Big', performance: performance({ value: '2000.00' }), heldReturnPct: '-3.00' }),
        holding({ instrumentId: 'n2', name: 'Small', performance: performance({ value: '500.00' }), heldReturnPct: '9.00' }),
      ],
    }),
    portfolioAccount({
      accountId: 'a2',
      performance: performance({ value: '1000.00', returnPct: '8.00' }),
      holdings: [holding({ instrumentId: 'n4', name: 'Other' })],
    }),
  ]
})

test('shows the value of all accounts, with the biggest one open', async () => {
  open('/investments')
  await loaded()

  // What was earned, not what was added
  expect(main().getByText((_, element) => element?.textContent === '+5.4% +50.00 This year', { selector: 'p' }))
    .toBeInTheDocument()

  expect(main().getAllByText('4,000.00')[0]).toBeInTheDocument()
  expect(rowNames()).toEqual(['My XTB', 'Big', 'Small', 'Cash', 'Trading'])
})

test('a holding shows what a share cost on average and what it costs now', async () => {
  open('/investments')
  await loaded()

  const big = main().getByRole('row', { name: /^Big/ })
  expect(within(big).getByText('PLN 60.00')).toBeInTheDocument()
  expect(within(big).getByText('PLN 80.00')).toBeInTheDocument()
  expect(main().getByRole('columnheader', { name: 'Average price' })).toBeInTheDocument()
  expect(main().getByRole('columnheader', { name: 'Current price' })).toBeInTheDocument()
})

test('with several accounts, the circle shows them or what they hold together', async () => {
  backend.portfolio = [
    portfolioAccount({
      performance: performance({ value: '3000.00' }),
      cash: '500.00',
      holdings: [
        holding({ instrumentId: 'n1', ticker: 'BIG', performance: performance({ value: '2000.00' }) }),
        holding({ instrumentId: 'n2', ticker: 'SML', performance: performance({ value: '500.00' }) }),
      ],
    }),
    portfolioAccount({
      accountId: 'a2',
      performance: performance({ value: '1000.00' }),
      holdings: [holding({ instrumentId: 'n1', ticker: 'BIG', performance: performance({ value: '1000.00' }) })],
    }),
  ]
  open('/investments')
  await loaded()
  const label = (name: string) => main().queryByText(name, { selector: 'p' })
  expect(label('My XTB')).toBeInTheDocument()
  expect(label('BIG')).not.toBeInTheDocument()

  await userEvent.click(main().getByRole('button', { name: 'Holdings' }))

  // The same share on both accounts is one slice
  expect(label('BIG')?.nextElementSibling).toHaveTextContent('75')
  expect(label('SML')).toBeInTheDocument()
  expect(label('My XTB')).not.toBeInTheDocument()
})

test('pointing at a share lights up its row only, and its slice, or its account while the circle shows accounts', async () => {
  // One mouse for the whole test, so that it leaves one row when it goes to another
  const mouse = userEvent.setup()
  open('/investments')
  await loaded()
  const row = (name: RegExp) => main().getByRole('row', { name })
  // What's written in the middle of the circle while a slice is lit
  const inMiddle = (name: string) => main().queryByText(new RegExp(`^${name}, `), { selector: 'p' })

  await mouse.hover(row(/^Small/))
  expect(row(/^Small/)).toHaveClass('bg-accent')
  expect(row(/^My XTB/)).not.toHaveClass('bg-accent')
  expect(inMiddle('My XTB')).toBeInTheDocument()

  await mouse.hover(row(/^My XTB/))
  expect(row(/^My XTB/)).toHaveClass('bg-accent')
  expect(row(/^Small/)).not.toHaveClass('bg-accent')

  await mouse.click(main().getByRole('button', { name: 'Holdings' }))
  await mouse.hover(row(/^Small/))
  expect(row(/^Small/)).toHaveClass('bg-accent')
  expect(inMiddle('Small')).toBeInTheDocument()

  await mouse.unhover(row(/^Small/))
  expect(row(/^Small/)).not.toHaveClass('bg-accent')
  expect(inMiddle('Small')).not.toBeInTheDocument()
})

test('with one account, the circle shows only what it holds', async () => {
  open('/investments?accounts=a1')
  await loaded()

  expect(main().queryByRole('button', { name: 'Holdings' })).not.toBeInTheDocument()
})

test('an account opens and closes', async () => {
  open('/investments')
  await loaded()
  await userEvent.click(screen.getByRole('button', { name: "What's inside Trading" }))
  await userEvent.click(screen.getByRole('button', { name: "What's inside My XTB" }))

  expect(rowNames()).toEqual(['My XTB', 'Trading', 'Other'])
})

test('sorting by return changes the order, and cash stays last', async () => {
  open('/investments')
  await loaded()
  await userEvent.click(screen.getAllByRole('button', { name: 'Return' })[0]!)

  expect(rowNames()).toEqual(['Trading', 'My XTB', 'Small', 'Big', 'Cash'])
})

test('a share shows what the ones still held gained, as brokers do, and its account the return of the period', async () => {
  backend.portfolio = [
    portfolioAccount({
      performance: performance({ returnPct: '12.00', earned: '900.00' }),
      // Bought and sold several times, so the return on everything put in is lower
      holdings: [
        holding({ performance: performance({ returnPct: '36.10', earned: '365.00' }), heldReturnPct: '52.20', heldProfit: '296.00' }),
      ],
    }),
  ]
  open('/investments')
  await loaded()

  const share = main().getByRole('row', { name: /^Some Company/ })
  expect(share).toHaveTextContent('+52.2%')
  expect(share).toHaveTextContent('+296.00')
  expect(share).not.toHaveTextContent('+36.1%')
  expect(main().getByRole('row', { name: /^My XTB/ })).toHaveTextContent('+12.0%')
})

test("choosing an account's name shows only what's in it", async () => {
  open('/investments')
  await loaded()
  await userEvent.click(main().getByRole('link', { name: 'Trading' }))

  await waitFor(() => expect(rowNames()).toEqual(['Other']))
  expect(main().getByRole('heading', { level: 1 })).toHaveTextContent('Investments, Trading, PLN')
  expect(backend.portfolioRequests.at(-1)?.accountIds).toEqual(['a2'])
})

test('a checkbox leaves an account out, but never the last one', async () => {
  open('/investments')
  await loaded()
  const xtb = screen.getByRole('checkbox', { name: 'Include My XTB' })
  const trading = screen.getByRole('checkbox', { name: 'Include Trading' })
  await userEvent.click(xtb)
  expect(xtb).not.toBeChecked()

  await userEvent.click(trading)
  expect(trading).toBeChecked()

  await userEvent.click(xtb)
  expect(xtb).toBeChecked()
})

test('choosing a period asks for it and keeps it when the account changes', async () => {
  open('/investments')
  await loaded()
  await userEvent.click(screen.getByRole('button', { name: 'All' }))
  await waitFor(() => expect(backend.portfolioRequests.at(-1)).toMatchObject({ accountIds: [], from: null, to: null }))

  await userEvent.click(main().getByRole('link', { name: 'Trading' }))
  await waitFor(() => expect(backend.portfolioRequests.at(-1)).toMatchObject({ accountIds: ['a2'], from: null }))
})

test('two dates in the address are the period', async () => {
  open('/investments?period=2026-01-05_2026-02-10')
  await loaded()

  expect(main().getAllByText('5 Jan 2026 to 10 Feb 2026')[0]).toBeInTheDocument()
  expect(backend.portfolioRequests).toContainEqual({ accountIds: [], from: '2026-01-05', to: '2026-02-10', kind: null, currency: 'PLN' })
})

test('two days in the calendar become the period', async () => {
  open('/investments?period=2026-01-05_2026-02-10')
  await loaded()
  await userEvent.click(screen.getByRole('button', { name: 'Choose two dates' }))
  await userEvent.click(await screen.findByRole('button', { name: / 12 January 2026/ }))
  expect(screen.getByText('From 12 Jan 2026. Now choose the last day.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: / 20 January 2026/ }))

  await waitFor(() =>
    expect(backend.portfolioRequests.at(-1)).toMatchObject({ from: '2026-01-12', to: '2026-01-20' }),
  )
  expect(screen.queryByText('Choose the first day')).not.toBeInTheDocument()
})

test('the calendar opens on the chosen period, with its days marked', async () => {
  open('/investments?period=2026-01-05_2026-02-10')
  await loaded()
  await userEvent.click(screen.getByRole('button', { name: 'Choose two dates' }))

  const first = await screen.findByRole('button', { name: / 5 January 2026/ })
  expect(first.closest('[aria-selected]')).toHaveAttribute('aria-selected', 'true')
  expect(screen.getByRole('button', { name: / 4 January 2026/ }).closest('td')).not.toHaveAttribute('aria-selected', 'true')
  expect(screen.getByText('Choose the first day')).toBeInTheDocument()
})

test('a month and a year can be picked from a list, for a long period', async () => {
  open('/investments?period=2026-01-05_2026-02-10')
  await loaded()
  await userEvent.click(screen.getByRole('button', { name: 'Choose two dates' }))
  const [year] = await screen.findAllByRole('combobox', { name: /year/i })
  await userEvent.selectOptions(year!, '2024')
  await userEvent.click(screen.getAllByRole('button', { name: / 2024/ })[0]!)

  expect(screen.getByText(/^From .* 2024\. Now choose the last day\.$/)).toBeInTheDocument()
})

test('what was put in has no plus, because it is not a gain, and taxes are next to it', async () => {
  open('/investments')
  await loaded()

  expect(summary('Put in')).toHaveTextContent(/^100\.00$/)
  expect(summary('Tax withheld')).toHaveTextContent('1.50')
  expect(summary('Tax to pay for 2026')).toHaveTextContent('120.00')
})

test('the hard words have an explanation behind an i', async () => {
  open('/investments')
  await loaded()
  expect(screen.queryByText(/PIT-38/)).not.toBeInTheDocument()

  await userEvent.hover(main().getByRole('button', { name: 'What Tax to pay for 2026 means' }))
  expect(await screen.findByText(/PIT-38/)).toBeInTheDocument()
  await userEvent.unhover(main().getByRole('button', { name: 'What Tax to pay for 2026 means' }))
  await waitFor(() => expect(screen.queryByText(/PIT-38/)).not.toBeInTheDocument())

  // A phone has nothing to point with
  await userEvent.click(main().getByRole('button', { name: 'What Time-weighted means' }))
  expect(await screen.findByText(/called CAGR/)).toBeInTheDocument()
})

// The line under the main number
const headline = () => main().getByText((_, element) => element?.tagName === 'P' && /%.*(This year|All time|Since)/.test(element.textContent ?? ''))

test('the return at the top has the sign of the money earned, and the time-weighted one is below the chart', async () => {
  // Most of the money went in after a drop
  backend.together = { performance: performance({ returnPct: '-2.00', putInReturnPct: '7.70', earned: '3443.00' }) }
  open('/investments')
  await loaded()

  expect(headline()).toHaveTextContent('+7.7% +3,443.00 This year')
  expect(summary('Time-weighted')).toHaveTextContent(/^−2\.0%$/)
})

test('settings can put the time-weighted return at the top, and the one on money put in below', async () => {
  backend.together = { performance: performance({ returnPct: '-2.00', putInReturnPct: '7.70', earned: '3443.00' }) }
  open('/settings/display')
  await userEvent.click(await screen.findByRole('button', { name: 'Of my investments' }))
  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)
  await loaded()

  expect(headline()).toHaveTextContent('−2.0% +3,443.00 This year')
  expect(summary('On money put in')).toHaveTextContent(/^\+7\.7%$/)
})

test('with two years of money in, the time-weighted return is per year, and the one on money put in is not', async () => {
  backend.together = {
    performance: performance({ returnPct: '21.00', putInReturnPct: '44.00', investedDays: 730 }),
  }
  open('/investments?period=ALL')
  await loaded()

  // It doesn't count how long the money was in, so it's for the whole time
  expect(headline()).toHaveTextContent('+44.0% +50.00 Since the beginning')
  // 1.21 over two years is 1.1 a year
  expect(summary('Time-weighted')).toHaveTextContent('+10.0% a year')
})

test('the page can be narrowed to one kind, and back to everything', async () => {
  backend.together = {
    kinds: [
      { instrumentType: 'ETF', performance: performance({ value: '300.00' }) },
      { instrumentType: 'STOCK', performance: performance({ value: '800.00' }) },
    ],
  }
  open('/investments?period=3M')
  await loaded()
  const kinds = within(main().getByRole('navigation', { name: 'Kinds' }))
  expect(kinds.getAllByRole('link').map((link) => link.textContent)).toEqual(['All', 'Stocks', 'ETFs'])
  expect(kinds.getByRole('link', { name: 'All' })).toHaveAttribute('aria-current', 'page')

  await userEvent.click(kinds.getByRole('link', { name: 'Stocks' }))

  expect(await main().findByRole('heading', { name: 'Investments, Stocks, PLN' })).toBeInTheDocument()
  expect(backend.portfolioRequests.at(-1)?.kind).toBe('STOCK')
  expect(main().getByRole('link', { name: 'Stocks' })).toHaveAttribute('aria-current', 'page')
  // Tax is worked out for whole accounts
  expect(main().queryByText(/Tax to pay for/)).not.toBeInTheDocument()
  await userEvent.click(main().getByRole('link', { name: 'All' }))
  expect(await main().findByRole('heading', { name: 'Investments, PLN' })).toBeInTheDocument()
  expect(backend.portfolioRequests.at(-1)?.kind).toBeNull()
})

test("an IKE shows how much of the year's limit was paid in", async () => {
  backend.accounts = [account({ accountType: 'IKE' })]
  backend.portfolio = [portfolioAccount({ paidInThisYear: '10000.00' })]
  open('/investments')
  await loaded()

  expect(main().getByText('Paid in during 2026')).toBeInTheDocument()
  expect(main().getByText('of PLN 28,260.00')).toBeInTheDocument()
  expect(main().getByText('18,260.00 left')).toBeInTheDocument()
})

const oki = {
  tax: '340.00',
  ratePct: '0.85',
  averageValue: '140000.00',
  taxFreeValue: '80000.00',
  taxFreeLimit: '100000',
  savingsValue: '0.00',
  savingsLimit: '25000',
  undecided: [],
}

test('an OKI shows its own yearly tax and how much of the tax-free amount is used', async () => {
  backend.accounts = [account({ accountType: 'OKI' })]
  backend.portfolio = [portfolioAccount()]
  backend.together = { to: '2027-03-05', oki }
  open('/investments')
  await loaded()

  expect(main().getByText('OKI tax for 2027').closest('div')).toHaveTextContent('340.00')
  expect(main().getByText('Tax-free on OKI').closest('div')).toHaveTextContent('80,000.00 of PLN 100,000.00')
  await userEvent.click(main().getByRole('button', { name: /OKI tax for 2027/ }))
  expect(await screen.findByText(/140,000.00\. It's 0.85% of what isn't tax-free/)).toBeInTheDocument()
})

test('an OKI tax is unknown until the rate of the year is', async () => {
  backend.accounts = [account({ accountType: 'OKI' })]
  backend.portfolio = [portfolioAccount()]
  backend.together = { to: '2028-03-05', oki: { ...oki, tax: null, ratePct: null } }
  open('/investments')
  await loaded()

  expect(main().getByText('OKI tax for 2028').closest('div')).toHaveTextContent('–')
})

test('no OKI, no OKI tax', async () => {
  backend.accounts = [account()]
  backend.portfolio = [portfolioAccount()]
  open('/investments')
  await loaded()

  expect(main().queryByText(/OKI tax/)).not.toBeInTheDocument()
})

test('a fund on an OKI asks whether it is tax-free, and saves the answer', async () => {
  backend.accounts = [account({ accountType: 'OKI' })]
  backend.portfolio = [portfolioAccount()]
  backend.positions = [instrumentPosition()]
  backend.instruments = [instrument({ type: 'ETF', onOki: true, okiTaxFree: null })]
  backend.together = { to: '2027-03-05', oki: { ...oki, undecided: [{ instrumentId: 'n1', name: 'Some Company' }] } }
  open('/investments')
  expect(await screen.findByText(/Is Some Company tax-free on an OKI\?/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'Answer' }))

  expect(await screen.findByLabelText('Tax-free on an OKI')).toHaveDisplayValue("I don't know")
  await userEvent.selectOptions(screen.getByLabelText('Tax-free on an OKI'), 'Yes, up to the limit')
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  await expect.poll(() => screen.queryByRole('dialog')).toBeNull()
  expect(backend.instruments).toMatchObject([{ type: 'ETF', okiTaxFree: true }])
})

test('returns leave dividends out unless the user counts them in settings', async () => {
  backend.together = { performance: performance({ returnPct: '6.00', priceReturnPct: '5.00' }) }
  open('/investments?accounts=a1')
  expect((await main().findAllByText('+5.0%'))[0]).toBeInTheDocument()

  await userEvent.click(screen.getAllByRole('link', { name: 'Settings' })[0]!)
  await userEvent.click(await screen.findByRole('link', { name: /Look and currency/ }))
  await userEvent.click(await screen.findByRole('button', { name: 'Count them' }))
  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)
  expect((await main().findAllByText('+6.0%'))[0]).toBeInTheDocument()
  expect(main().queryByText('+5.0%')).not.toBeInTheDocument()
})

test('hiding amounts leaves percentages and prices', async () => {
  open('/investments')
  await loaded()
  await userEvent.click(screen.getAllByRole('button', { name: 'Hide amounts' })[0]!)

  expect(main().queryByText(/000\.00/)).not.toBeInTheDocument()
  expect(main().queryByText(/12\.5 ×/)).not.toBeInTheDocument()
  expect(main().getAllByText('+9.0%')[0]).toBeInTheDocument()
  expect(main().getAllByText(/PLN 80\.00/)[0]).toBeInTheDocument()
})

test('an unknown value is never shown as 0, and the account can be left out', async () => {
  backend.portfolio[1] = portfolioAccount({
    accountId: 'a2',
    performance: performance({ value: null, putIn: null, earned: null, returnPct: null }),
    cash: null,
    missingOlderTransactions: true,
    holdings: [],
  })
  open('/investments')
  await loaded()

  expect(main().getByRole('row', { name: /Trading/ })).toHaveTextContent('–')
  expect(main().getByText(/Trading doesn't add up/)).toBeInTheDocument()
  expect(main().getByRole('link', { name: 'See its imports' })).toHaveAttribute('href', '/investments/accounts/a2')
  expect(main().getByRole('link', { name: 'Import older files' })).toHaveAttribute('href', '/investments/import?account=a2')
  await userEvent.click(main().getByRole('link', { name: 'Leave it out' }))
  await waitFor(() => expect(main().queryByText(/doesn't add up/)).not.toBeInTheDocument())
})

test('says when prices are missing or come from own trades', async () => {
  backend.portfolio[1]!.holdings = [
    holding({ instrumentId: 'n5', name: 'Priceless', price: null, priceCurrency: null, priceDate: null, priceSource: null }),
    holding({ instrumentId: 'n6', name: 'Traded', priceSource: 'TRADE' }),
  ]
  open('/investments?accounts=a2')
  await loaded()

  expect(main().getByText(/no price for Priceless/)).toBeInTheDocument()
  expect(main().getByText(/1 price comes from your own last trade/)).toBeInTheDocument()
  expect(main().getByText('price from 5 Mar 2026')).toBeInTheDocument()
})

test('a new account says that nothing is in it yet', async () => {
  backend.portfolio = []
  open('/investments?accounts=a2')

  expect(await screen.findByText('Nothing here yet')).toBeInTheDocument()
})

test('on a phone, the accounts open from the top bar', async () => {
  open('/investments')
  await loaded()
  await userEvent.click(within(screen.getByRole('banner')).getByRole('button', { name: 'All accounts' }))
  await userEvent.click(within(screen.getByRole('dialog')).getByRole('link', { name: /Trading/ }))

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(within(screen.getByRole('banner')).getByRole('button', { name: 'Trading' })).toBeInTheDocument()
})
