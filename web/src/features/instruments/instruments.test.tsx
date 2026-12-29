import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import {
  account,
  backend,
  holding,
  instrument,
  instrumentPosition,
  performance,
  portfolioAccount,
  server,
  transaction,
} from '@/test/backend'

const page = '/investments/instruments/n1'
// The name can have an explanation next to it
const fact = (name: string) => screen.getByText(name, { selector: 'dt, dt > span' }).closest('div')!.querySelector('dd')
const heading = (name = 'Some Company') => screen.findByRole('heading', { name })

test('the table leads to the instrument, with the same period and accounts', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Other' })]
  backend.portfolio = [portfolioAccount()]
  backend.positions = [instrumentPosition()]
  open('/investments?period=3M&accounts=a1')
  await userEvent.click(await screen.findByRole('link', { name: 'Some Company' }))

  expect(await heading()).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '3M' })).toHaveAttribute('aria-pressed', 'true')
  const back = within(screen.getByRole('main')).getByRole('link', { name: 'Investments' })
  expect(back).toHaveAttribute('href', '/investments?period=3M&accounts=a1')
})

test('shows the position and leaves out what does not matter', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  open(page)
  await heading()

  expect(screen.getByText(/held at My XTB/)).toBeInTheDocument()
  expect(fact('You paid')).toHaveTextContent('501.00')
  expect(fact('Average price')).toHaveTextContent('PLN 50.00')
  expect(fact('Current price')).toHaveTextContent('PLN 80.00')
  expect(fact('Dividends received')).toHaveTextContent('none')
  expect(screen.queryByText('Profit from sales')).not.toBeInTheDocument()
})

test('shows the return on the shares held, the same as in the table, and the one of the period with sales', async () => {
  backend.accounts = [account()]
  backend.portfolio = [portfolioAccount({ holdings: [holding({ heldReturnPct: '59.68' })] })]
  backend.positions = [instrumentPosition({ performance: performance({ returnPct: '5.40' }) })]
  open('/investments')
  expect((await screen.findAllByText('+59.7%')).length).toBeGreaterThan(0)
  await userEvent.click(screen.getByRole('link', { name: 'Some Company' }))
  await heading()

  expect(screen.getByText('+59.7%')).toBeInTheDocument()
  expect(screen.getByText('on the shares you hold')).toBeInTheDocument()
  expect(fact('Earned, with sales')).toHaveTextContent('+50.00 +5.4% ·')
  expect(fact('Unrealised profit')).toHaveTextContent('+299.00')
})

test('a logo replaces the letter until it turns out to be missing, and its source is named', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  backend.instruments = [instrument({ logoUrl: 'https://logos.example/some.png' })]
  open(page)
  await heading()
  // Decoration, so it has no name to find it by
  const logo = await waitFor(() => {
    const image = document.querySelector('main img')
    expect(image).not.toBeNull()
    return image!
  })
  expect(logo).toHaveAttribute('src', 'https://logos.example/some.png')
  expect(screen.getByRole('link', { name: 'Logos by Elbstream' })).toBeInTheDocument()

  fireEvent.error(logo)
  expect(document.querySelector('main img')).toBeNull()
})

test('the return covers only the time since the first purchase', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition({ days: [{ date: '2025-12-17', price: '40.00', averagePrice: null }] })]
  open(page)
  await heading()

  expect(screen.getByText('Since 2 Mar 2026')).toBeInTheDocument()
})

test('an unknown profit is never shown as 0', async () => {
  backend.accounts = [account()]
  backend.positions = [
    instrumentPosition({
      position: { realisedProfit: null, realised: null, totalProfit: null, soldWithoutPurchase: '8' },
    }),
  ]
  open(page)
  await heading()

  expect(fact('Profit from sales')).toHaveTextContent('–')
  expect(fact('Realised profit')).toHaveTextContent('–')
  expect(screen.getByText(/You sold more than TrackIt knows you bought/)).toBeInTheDocument()
})

test('the history can be narrowed down', async () => {
  backend.accounts = [account()]
  backend.positions = [
    instrumentPosition({
      transactions: [
        transaction({ id: 't3', type: 'TAX', convertedAmount: '2.00', quantity: null, price: null }),
        transaction({ id: 't2', type: 'DIVIDEND', convertedAmount: '10.00', quantity: null, price: null }),
        transaction(),
      ],
    }),
  ]
  open(page)
  expect(await screen.findByRole('link', { name: 'Bought 10' })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Tax' })).toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: /Dividends/ }))
  expect(screen.getByRole('link', { name: 'Dividend' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Bought 10' })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Tax' })).not.toBeInTheDocument()
})

test('trades of one day are one row, as on the chart', async () => {
  backend.accounts = [account()]
  backend.positions = [
    instrumentPosition({
      transactions: [
        transaction({ id: 't2', quantity: '10', price: '60', amount: '600.00', convertedAmount: '600.00' }),
        transaction({ id: 't1' }),
      ],
    }),
  ]
  open(page)
  await screen.findByRole('link', { name: 'Bought 20' })
  expect(screen.getByRole('button', { name: /Buys.*1/ })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'Bought 20' }))

  const panel = within(await screen.findByRole('dialog', { name: 'Bought 20 SOME' }))
  expect(panel.getByText(/2 transactions on this day/)).toBeInTheDocument()
  expect(panel.getByText('Average price', { selector: 'dt > span' }).closest('div')!.querySelector('dd'))
    .toHaveTextContent('PLN 55.00')
})

test('says roughly how much tax there is to pay', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition({ position: { taxThisYear: '32.50' } })]
  open(page)
  await heading()

  expect(fact(`Tax to pay for ${new Date().getFullYear()}`)).toHaveTextContent('32.50')
  expect(fact('Tax if sold today')).toHaveTextContent('56.81')
  await userEvent.click(screen.getByRole('button', { name: `What Tax to pay for ${new Date().getFullYear()} means` }))
  expect(await screen.findByText(/19% Belka tax/)).toBeInTheDocument()
})

test('a sale says what it earned', async () => {
  backend.accounts = [account()]
  backend.positions = [
    instrumentPosition({
      transactions: [transaction({ type: 'SELL', saleProfit: '120.50' }), transaction({ id: 't0', date: '2026-01-02' })],
    }),
  ]
  open(page)
  await userEvent.click(await screen.findByRole('link', { name: 'Sold 10' }))

  const panel = within(await screen.findByRole('dialog', { name: 'Sold 10 SOME' }))
  expect(panel.getByText('Profit on this sale', { selector: 'dt > span' }).closest('div')!.querySelector('dd'))
    .toHaveTextContent('+120.50')
})

test('a long history opens in two steps', async () => {
  backend.accounts = [account()]
  // On different days, or they would be one row
  const transactions = Array.from({ length: 13 }, (_, index) =>
    transaction({ id: `t${index}`, date: `2026-02-${String(index + 1).padStart(2, '0')}` }),
  )
  backend.positions = [instrumentPosition({ transactions })]
  open(page)
  await heading()

  expect(screen.getAllByRole('link', { name: 'Bought 10' })).toHaveLength(10)
  await userEvent.click(screen.getByRole('button', { name: 'Show 3 more' }))
  expect(screen.getAllByRole('link', { name: 'Bought 10' })).toHaveLength(13)
})

test('a transaction opens with its details', async () => {
  backend.accounts = [account({ currency: 'EUR' })]
  backend.positions = [
    instrumentPosition({
      transactions: [transaction({ currency: 'EUR', amount: '100.00', convertedAmount: '427.12', exchangeRate: '4.2712' })],
    }),
  ]
  open(page)
  await userEvent.click(await screen.findByRole('link', { name: 'Bought 10' }))

  const panel = within(await screen.findByRole('dialog', { name: 'Bought 10 SOME' }))
  expect(panel.getByText(/427\.12/)).toBeInTheDocument()
  expect(panel.getByText('1 EUR = 4.2712 PLN')).toBeInTheDocument()
  expect(panel.getByRole('link', { name: 'imported file' })).toHaveAttribute(
    'href',
    '/investments/accounts/a1/imports/i1',
  )
  await userEvent.keyboard('{Escape}')
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('hiding amounts hides the number of shares but not the prices', async () => {
  localStorage.setItem('hideAmounts', 'true')
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  open(page)
  await heading()

  expect(screen.getByRole('link', { name: 'Bought' })).toBeInTheDocument()
  expect(fact('Shares')).not.toHaveTextContent('10')
  expect(fact('Average price')).toHaveTextContent('PLN 50.00')
})

test('says who holds it when the chosen account does not', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Other' })]
  backend.positions = [instrumentPosition()]
  open(`${page}?accounts=a2`)

  expect(await screen.findByText(/It's held at My XTB/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'Show all accounts' }))
  expect(await screen.findByRole('link', { name: 'Bought 10' })).toBeInTheDocument()
})

test('something the user never had says so', async () => {
  backend.accounts = [account()]
  open(page)

  expect(await heading("You don't own this")).toBeInTheDocument()
})

test('a guess can be corrected', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition({ confirmed: false })]
  backend.instruments = [instrument({ confirmed: false })]
  open(page)
  await userEvent.click(await screen.findByRole('link', { name: 'Check now' }))
  await userEvent.selectOptions(await screen.findByLabelText('Kind'), 'ETF')
  await userEvent.selectOptions(screen.getByLabelText('Country'), "I don't know")
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }))

  await expect.poll(() => screen.queryByRole('dialog')).toBeNull()
  expect(backend.instruments).toMatchObject([{ type: 'ETF', country: null, confirmed: true }])
})

const twoApples = () => {
  const xtb = { id: 'n1', name: 'Apple', ticker: 'AAPL.US', isin: null }
  const other = { id: 'n2', name: 'Apple Inc', ticker: 'AAPL', isin: 'US0378331005' }
  backend.accounts = [account()]
  backend.portfolio = [portfolioAccount()]
  backend.instruments = [
    instrument({ ...xtb, confirmed: false, possibleDuplicates: [other] }),
    instrument({ ...other, confirmed: false, possibleDuplicates: [xtb] }),
  ]
}

test('the same share under two names is answered once, and the one with an ISIN stays', async () => {
  twoApples()
  open('/investments')
  await userEvent.click(await screen.findByRole('link', { name: 'Check now' }))
  expect(await screen.findByText('2 left')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('radio', { name: /The same as Apple Inc/ }))
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }))

  expect(await screen.findByText(/That's all of them/)).toBeInTheDocument()
  expect(backend.merges).toEqual([{ from: 'n1', into: 'n2' }])
  expect(backend.instruments).toMatchObject([{ id: 'n2', confirmed: true }])
})

test('two different shares are compared only once', async () => {
  twoApples()
  open('/investments/check')
  await userEvent.click(await screen.findByRole('radio', { name: "No, it's a different one" }))
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }))

  expect(await screen.findByText('1 left')).toBeInTheDocument()
  expect(screen.queryByRole('radio')).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }))
  expect(await screen.findByText(/That's all of them/)).toBeInTheDocument()
  expect(backend.merges).toEqual([])
})

test('a guess about an OKI is shown but not saved, and asked again for another kind', async () => {
  backend.accounts = [account({ accountType: 'OKI' })]
  backend.positions = [instrumentPosition()]
  backend.instruments = [instrument({ onOki: true, okiTaxFree: true })]
  const saved: unknown[] = []
  server.events.on('request:start', ({ request }) => {
    if (request.method === 'PUT') void request.clone().json().then((body) => saved.push(body))
  })
  open(`${page}/edit`)
  expect(await screen.findByLabelText('Tax-free on an OKI')).toHaveDisplayValue('Yes, up to the limit')
  await userEvent.selectOptions(screen.getByLabelText('Kind'), 'ETF')
  expect(screen.getByLabelText('Tax-free on an OKI')).toHaveDisplayValue("I don't know")
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  await expect.poll(() => saved).toEqual([{ type: 'ETF', country: 'PL' }])
  server.events.removeAllListeners()
})

test('nothing is asked about an OKI when the instrument was never on one', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  backend.instruments = [instrument()]
  open(`${page}/edit`)

  expect(await screen.findByLabelText('Kind')).toBeInTheDocument()
  expect(screen.queryByLabelText('Tax-free on an OKI')).not.toBeInTheDocument()
})

test('two shares kept separate can still be merged later, with a change made at the same time', async () => {
  const other = { id: 'n2', name: 'Some Co', ticker: 'SOME.PL', isin: null }
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  backend.instruments = [
    instrument({ isin: 'PL0000000001', keptSeparate: [other] }),
    instrument({ ...other, keptSeparate: [{ id: 'n1', name: 'Some Company', ticker: 'SOME', isin: 'PL0000000001' }] }),
  ]
  open(`${page}/edit`)
  expect(await screen.findByRole('radio', { name: "No, it's a different one" })).toBeChecked()
  await userEvent.click(screen.getByRole('radio', { name: /The same as Some Co/ }))
  await userEvent.selectOptions(screen.getByLabelText('Kind'), 'ETF')
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  await expect.poll(() => screen.queryByRole('dialog')).toBeNull()
  expect(backend.merges).toEqual([{ from: 'n2', into: 'n1' }])
  expect(backend.instruments).toMatchObject([{ id: 'n1', type: 'ETF' }])
})

test('merged instruments can be separated again', async () => {
  backend.accounts = [account()]
  backend.positions = [instrumentPosition()]
  backend.merges = [{ from: 'n2', into: 'n1' }]
  backend.instruments = [instrument({ merged: [{ id: 'n2', name: 'Some Co', ticker: null, isin: null }] })]
  open(`${page}/edit`)
  await userEvent.click(await screen.findByRole('button', { name: 'Separate' }))

  await expect.poll(() => screen.queryByText('Some Co')).toBeNull()
  expect(backend.merges).toEqual([])
})
