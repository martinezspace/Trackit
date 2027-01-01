import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeAll, beforeEach, expect, test } from 'vitest'
import type { BondOffer } from '@/api/bonds'
import { open } from '@/test/app'
import { account, api, backend, bondPurchase, instrumentPosition, server } from '@/test/backend'
import { chooseDay } from '@/test/day'

const offer = (changes: Partial<BondOffer> = {}): BondOffer => ({
  series: 'EDO1236',
  kind: 'EDO',
  months: 120,
  maturesOn: '2036-12-20',
  basedOn: 'INFLATION',
  paysOut: false,
  ratePct: '5.35',
  marginPct: '2.00',
  exchangePrice: '99.90',
  ...changes,
})

const bondAccount = () => account({ brokerName: 'Obligacje skarbowe', displayName: 'My bonds' })

// The app loads the calendar when it's first opened, which can take longer than one test is allowed
beforeAll(() => import('@/components/DateCalendar'))

beforeEach(() => {
  backend.bondOffer = [
    offer({ series: 'OTS0327', kind: 'OTS', months: 3, basedOn: 'FIXED', ratePct: '2.00', marginPct: null, exchangePrice: '100.00' }),
    offer(),
  ]
})

test('an account for bonds is in zloty and leads to adding the first ones', async () => {
  open('/investments/accounts/new')
  await userEvent.click(screen.getByRole('radio', { name: /^IKE/ }))
  await userEvent.click(screen.getByRole('radio', { name: /^Treasury bonds/ }))
  expect(screen.queryByLabelText('Account currency')).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Add account' }))

  expect(await screen.findByRole('dialog', { name: 'Add bonds' })).toBeInTheDocument()
  expect(backend.accounts).toMatchObject([
    { brokerName: 'Obligacje skarbowe', displayName: 'Treasury bonds IKE', accountType: 'IKE', currency: 'PLN' },
  ])
})

test('bonds are added by the day, the series and how many', async () => {
  backend.accounts = [bondAccount()]
  open('/investments/accounts/a1')
  expect(await screen.findByText(/No bonds here yet/)).toBeInTheDocument()
  expect(screen.queryByText('Past imports')).not.toBeInTheDocument()
  await userEvent.click(screen.getAllByRole('link', { name: 'Add bonds' })[0]!)

  const window = await screen.findByRole('dialog', { name: 'Add bonds' })
  expect(await within(window).findByText('3 months, 2% a year all the time')).toBeInTheDocument()
  expect(within(window).getByText('10 years, 5.35% in the first year, then inflation + 2%')).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('radio', { name: /EDO1236/ }))
  await userEvent.type(within(window).getByLabelText('Number of bonds'), '25')
  await userEvent.click(within(window).getByRole('checkbox', { name: /Exchanged/ }))
  await userEvent.click(within(window).getByRole('button', { name: 'Add bonds' }))

  expect(await screen.findByRole('link', { name: /EDO1236 × 25/ })).toBeInTheDocument()
  expect(backend.bondRequests).toMatchObject([{ accountId: 'a1', series: 'EDO1236', quantity: 25, exchanged: true }])
})

test('bonds can be added before the rates of their month are known', async () => {
  backend.accounts = [bondAccount()]
  backend.bondOffer = [offer({ ratePct: null, marginPct: null, exchangePrice: null })]
  open('/investments/accounts/a1/bonds/new')

  expect(await screen.findByText(/aren't published yet/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('radio', { name: /EDO1236/ }))
  expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
})

test('a month whose bonds are not known says why', async () => {
  backend.accounts = [bondAccount()]
  server.use(
    http.get(`${api}/bonds/offer`, () =>
      HttpResponse.json({ error: "TrackIt doesn't know which bonds were sold in that month" }, { status: 400 }),
    ),
  )
  open('/investments/accounts/a1/bonds/new')

  expect(await screen.findByText("TrackOwn doesn't know which bonds were sold in that month")).toBeInTheDocument()
})

test('some bonds can be given back early', async () => {
  backend.accounts = [bondAccount()]
  backend.bonds = [bondPurchase(), bondPurchase({ id: 'b2', series: 'OTS0626', held: 0, value: '0.00' })]
  open('/investments/accounts/a1')
  await userEvent.click(await screen.findByRole('button', { name: 'Paid back' }))
  expect(screen.getByRole('row', { name: /OTS0626.*Paid back/ })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /EDO1236/ })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Still held' }))
  await userEvent.click(screen.getByRole('link', { name: /EDO1236/ }))

  const window = await screen.findByRole('dialog', { name: 'EDO1236' })
  await userEvent.click(await within(window).findByRole('button', { name: 'Give back' }))
  await chooseDay(within(window).getByLabelText('Money came on'), '2026-12-10')
  const quantity = within(window).getByLabelText('Number of bonds')
  await userEvent.clear(quantity)
  await userEvent.type(quantity, '4')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.bondRequests).toMatchObject([{ date: '2026-12-10', quantity: 4 }])
})

test('bonds added by mistake can be removed', async () => {
  backend.accounts = [bondAccount()]
  backend.bonds = [bondPurchase()]
  open('/investments/accounts/a1/bonds/b1')
  await userEvent.click(await screen.findByRole('button', { name: 'Remove bonds' }))

  expect(await screen.findByText(/No bonds here yet/)).toBeInTheDocument()
})

test("a bond's page says what it pays and what it would bring today", async () => {
  backend.accounts = [bondAccount()]
  backend.positions = [
    instrumentPosition({
      name: 'EDO0136 (2.01.2026)',
      type: 'TREASURY_BOND',
      bond: {
        series: 'EDO0136',
        kind: 'EDO',
        boughtOn: '2026-01-02',
        maturesOn: '2036-01-02',
        basedOn: 'INFLATION',
        paysOut: false,
        ratePct: '5.60',
        rateUntil: '2027-01-02',
        marginPct: '2.00',
        feeIfRedeemed: '30.00',
        taxIfRedeemed: '4.83',
        amountIfRedeemed: '1020.57',
      },
    }),
  ]
  open('/investments/instruments/n1')

  const terms = await screen.findByRole('region', { name: 'What it pays' })
  expect(terms).toHaveTextContent('5.6% until 2 Jan 2027')
  expect(terms).toHaveTextContent('After thatinflation + 2%')
  expect(terms).toHaveTextContent('1,020.57')
  // Everything about it is known, and its tax is taken before the money comes
  expect(screen.queryByRole('link', { name: 'What is it?' })).not.toBeInTheDocument()
  expect(screen.queryByText('Tax if you sold now')).not.toBeInTheDocument()
})

test("a bond's page says when its new rate isn't published yet", async () => {
  backend.accounts = [bondAccount()]
  backend.positions = [
    instrumentPosition({
      type: 'TREASURY_BOND',
      bond: {
        series: 'COI1229',
        kind: 'COI',
        boughtOn: '2025-12-10',
        maturesOn: '2029-12-10',
        basedOn: 'INFLATION',
        paysOut: true,
        ratePct: null,
        rateUntil: '2027-12-10',
        marginPct: '1.50',
        feeIfRedeemed: null,
        taxIfRedeemed: null,
        amountIfRedeemed: null,
      },
    }),
  ]
  open('/investments/instruments/n1')

  expect(await screen.findByText(/The interest for now isn't published yet/)).toBeInTheDocument()
  expect(screen.getByRole('region', { name: 'What it pays' })).toHaveTextContent('Interest nownot known yet')
})
