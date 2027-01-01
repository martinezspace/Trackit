import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import type { HouseholdAccount } from '@/api/household'
import { open } from '@/test/app'
import { backend, person } from '@/test/backend'

const returns = {
  returnPct: '10.00',
  priceReturnPct: '10.00',
  putInReturnPct: '10.00',
  pricePutInReturnPct: '10.00',
  investedDays: 30,
}

const shared = (changes: Partial<HouseholdAccount>): HouseholdAccount => ({
  accountId: 'x',
  bank: false,
  name: 'IKE',
  broker: 'XTB',
  accountType: 'IKE',
  value: '1000.00',
  earned: '100.00',
  returns,
  cash: '0.00',
  holdings: [{ instrumentId: 'i1', name: 'Apple', ticker: 'AAPL', value: '1000.00', earned: '100.00', returns }],
  ...changes,
})

beforeEach(() => {
  backend.people = [person({ userId: 'a', handle: 'adam', displayName: 'Adam', partner: 'PARTNER' })]
  backend.householdMoney = {
    currency: 'PLN',
    from: '2026-12-01',
    to: '2026-12-02',
    parts: [
      {
        owner: 'ME',
        accounts: [shared({ accountId: 'mine', name: 'My IKE' })],
        days: [
          { date: '2026-12-01', investments: '900.00', withoutEarnings: '900.00', banks: '0.00' },
          { date: '2026-12-02', investments: '1000.00', withoutEarnings: '900.00', banks: '0.00' },
        ],
      },
      {
        owner: 'PARTNER',
        accounts: [
          shared({ accountId: 'theirs', name: "Adam's IKE" }),
          shared({ accountId: 'bank', bank: true, name: 'Savings', broker: null, value: '500.00', earned: null, holdings: [] }),
        ],
        days: [
          { date: '2026-12-01', investments: '900.00', withoutEarnings: '900.00', banks: '500.00' },
          { date: '2026-12-02', investments: '1000.00', withoutEarnings: '900.00', banks: '500.00' },
        ],
      },
    ],
  }
})

test("Home adds up both people's shared accounts, and says whose they are", async () => {
  open('/?view=household')

  expect(await screen.findByRole('heading', { name: 'Household net worth, PLN' })).toBeInTheDocument()
  expect(await screen.findByText('2,500.00')).toBeInTheDocument()
  expect(screen.getByText((_, element) => element?.textContent?.trim().startsWith('+200.00 earned by investments') ?? false, { selector: 'p' }))
    .toBeInTheDocument()
  const whose = within(screen.getByRole('region', { name: 'Whose it is' }))
  expect(whose.getAllByRole('listitem').map((item) => item.textContent)).toEqual(['You 1,000.00 40.0%', 'Adam 1,500.00 60.0%'])
  const accounts = within(screen.getByRole('region', { name: 'Accounts you share' }))
  expect(accounts.getByText('Savings')).toBeInTheDocument()
  expect(accounts.getByText("Adam's IKE")).toBeInTheDocument()
})

test('Investments leave out bank accounts, and the menu keeps the household view', async () => {
  open('/?view=household')

  const menu = within((await screen.findAllByRole('navigation', { name: 'Main menu' }))[0]!)
  await screen.findByText('2,500.00')
  await userEvent.click(menu.getByRole('link', { name: 'Investments' }))

  expect(await screen.findByRole('heading', { name: 'Household investments, PLN' })).toBeInTheDocument()
  expect(await screen.findByText('2,000.00', { selector: 'p' })).toBeInTheDocument()
  expect(screen.queryByText('Savings')).not.toBeInTheDocument()
})

test("an amount nobody knows makes the total unknown, and never 0", async () => {
  backend.householdMoney!.parts[1]!.days[1]!.investments = null
  open('/?view=household')

  const title = await screen.findByRole('heading', { name: 'Household net worth, PLN' })
  await waitFor(() => expect(title.nextElementSibling).toHaveTextContent('–'))
  expect(screen.queryByText('2,500.00')).not.toBeInTheDocument()
})
