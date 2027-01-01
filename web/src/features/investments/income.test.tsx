import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import { account, backend, portfolioAccount } from '@/test/backend'

const main = () => within(screen.getByRole('main'))
const thisYear = 2026
const fact = async (name: string) => (await main().findByText(name, { selector: 'header dt' })).nextElementSibling

beforeEach(() => {
  // The year of the made-up portfolio
  vi.useFakeTimers({ toFake: ['Date'], now: new Date(`${thisYear}-12-20T12:00:00`) })
  backend.accounts = [account(), account({ id: 'a2', displayName: 'My IKE', accountType: 'IKE' })]
  backend.portfolio = [portfolioAccount(), portfolioAccount({ accountId: 'a2', paidInThisYear: '10000.00' })]
  backend.income = {
    firstYear: thisYear - 2,
    dividends: '310.50',
    saleProfit: '-120.00',
    costs: '14.00',
    months: Array.from({ length: 12 }, (_, month) => ({
      month: `${thisYear}-${String(month + 1).padStart(2, '0')}`,
      dividends: month === 0 ? '310.50' : '0.00',
    })),
    payers: [{ instrumentId: 'n1', name: 'Some Company', ticker: 'SOME', amount: '310.50', times: 2, quantity: '12.5', valuePct: '3.10' }],
    tax: { saleGains: '80.00', saleLosses: '-200.00', dividends: '400.00', taken: '60.00', toPay: '16.00' },
  }
})

afterEach(() => {
  vi.useRealTimers()
})

test('a year says what came in, who paid it and what tax is still to pay', async () => {
  open('/investments/income')

  expect(await main().findByRole('heading', { name: 'Income and tax', level: 1 })).toBeInTheDocument()
  expect(await fact('Dividends')).toHaveTextContent('310.50')
  expect(await fact('Profit from sales')).toHaveTextContent('−120.00')
  expect(await fact('Tax to pay')).toHaveTextContent('16.00')
  // Nothing came from cash, so there's no number for it
  expect(main().queryByText('Interest on cash')).not.toBeInTheDocument()
  const payer = main().getByRole('link', { name: /Some Company/ })
  expect(payer).toHaveAccessibleName(/2 times, 12\.5 held/)
  expect(payer).toHaveAttribute('href', '/investments/instruments/n1')

  const tax = within(main().getByRole('region', { name: `Tax for ${thisYear}` }))
  expect(tax.getByText('Taken by the broker').nextElementSibling).toHaveTextContent('60.00')
  expect(tax.getByText(`To pay by 30 April ${thisYear + 1}`).nextElementSibling).toHaveTextContent('16.00')
  expect(tax.getByText(/The loss of 120\.00 can lower your tax in the next 5 years\. Your IKE isn't taxed here\./)).toBeInTheDocument()
  expect(await main().findByRole('region', { name: 'IKE this year' })).toBeInTheDocument()
})

test('an earlier year is asked for and stays in the address', async () => {
  open('/investments/income')
  await main().findByRole('region', { name: `Tax for ${thisYear}` })
  expect(main().getByRole('button', { name: 'Year after' })).toBeDisabled()
  await userEvent.click(main().getByRole('button', { name: 'Year before' }))

  await expect.poll(() => backend.incomeRequests.at(-1)?.year).toBe(String(thisYear - 1))
  expect(await main().findByRole('region', { name: `Tax for ${thisYear - 1}` })).toBeInTheDocument()
})

test('only the chosen accounts count, and ones that are never taxed yearly say so', async () => {
  backend.income = { ...backend.income, tax: null }
  open('/investments/income?accounts=a2')

  expect(await main().findByText("These accounts aren't taxed every year, so there's nothing to pay.")).toBeInTheDocument()
  expect(main().queryByText('Tax to pay')).not.toBeInTheDocument()
  expect(backend.incomeRequests.at(-1)?.accountIds).toEqual(['a2'])
})

test('a year without dividends says so', async () => {
  backend.income = {}
  open('/investments/income')

  expect(await main().findByText(`No dividends in ${thisYear}.`)).toBeInTheDocument()
})
