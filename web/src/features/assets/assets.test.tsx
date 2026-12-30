import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest'
import { setAmountsHidden } from '@/lib/hiddenAmounts'
import { today } from '@/lib/netWorth'
import { open } from '@/test/app'
import { api, backend, estimatedFlat, property, server } from '@/test/backend'
import { chooseDay } from '@/test/day'

// The app loads the calendar when it's first opened, which can take longer than one test is allowed
beforeAll(() => import('@/components/DateCalendar'))

// They're hidden for now, but have to keep working
beforeEach(() => vi.stubEnv('VITE_SHOWS_ASSETS', 'true'))
afterEach(() => vi.unstubAllEnvs())

const place = (address: string) => ({ address, north: '486993.22', east: '637005.05' })
const dialog = async (name: string) => within(await screen.findByRole('dialog', { name }))

test('a flat is found by its address and estimated right away', async () => {
  backend.towns = [
    { id: '0000001', name: 'Miasto', where: 'mazowieckie' },
    { id: '0000002', name: 'Miasto', where: 'Gmina, łódzkie' },
  ]
  backend.streets = [
    { id: '00001', name: 'Inna' },
    { id: '00002', name: 'Świętej Zmyślonej' },
  ]
  backend.houseNumbers = [
    { number: '1', place: place('Świętej Zmyślonej 1, 00-001 Miasto') },
    { number: '12', place: place('Świętej Zmyślonej 12, 00-001 Miasto') },
  ]
  backend.estimate = estimatedFlat({ id: 'p9' })
  open('/assets')
  await userEvent.click(await screen.findByRole('link', { name: 'Add property' }))

  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'mia')
  await userEvent.click(await screen.findByRole('option', { name: /mazowieckie/ }))
  // Any of its words, without Polish letters. Enter takes the first one.
  await userEvent.type(await window.findByLabelText('Street'), 'zmys')
  await screen.findByRole('option', { name: 'Świętej Zmyślonej' })
  expect(screen.queryByRole('option', { name: 'Inna' })).not.toBeInTheDocument()
  await userEvent.keyboard('{Enter}')
  await userEvent.type(await window.findByLabelText('Number'), '1')
  await userEvent.click(await screen.findByRole('option', { name: '1' }))
  expect(window.getByText('Świętej Zmyślonej 1, 00-001 Miasto')).toBeInTheDocument()
  await userEvent.type(window.getByLabelText('Area in m²'), '48.5')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))

  const flat = await dialog('My flat')
  expect(flat.getAllByText('512,000')[0]).toBeInTheDocument()
  expect(flat.getByText('About 7 in 10 flats like it sell for 430,000 PLN to 610,000 PLN.')).toBeInTheDocument()
  expect(flat.getByText('From 40 similar flats sold within 450 m, the newest on 24 Nov 2026.')).toBeInTheDocument()
  expect(flat.getByRole('link', { name: 'Rejestr Cen Nieruchomości' })).toBeInTheDocument()
  expect(backend.propertyRequests).toEqual([
    { path: 'house-numbers', body: { townId: '0000001', streetId: '00002' } },
    { path: '', body: { type: 'FLAT', name: 'Flat', sharePct: 100, area: 48.5, place: place('Świętej Zmyślonej 1, 00-001 Miasto') } },
    { path: 'p9/estimate' },
  ])
})

test('a number that is not in the register gets the place of the nearest one', async () => {
  backend.towns = [{ id: '0000001', name: 'Miasto', where: 'mazowieckie' }]
  backend.streets = [{ id: '00001', name: '3 Maja' }]
  backend.houseNumbers = ['3', '79', '81'].map((number) => ({ number, place: { ...place(`3 Maja ${number}, 00-001 Miasto`), north: number } }))
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'Miasto')
  await userEvent.click(await screen.findByRole('option', { name: /Miasto/ }))
  await userEvent.type(await window.findByLabelText('Street'), 'ul. 3')
  await userEvent.click(await screen.findByRole('option', { name: '3 Maja' }))
  await userEvent.type(await window.findByLabelText('Number'), '81b')
  await userEvent.click(await screen.findByRole('option', { name: /^81B.*placed at 81$/ }))
  expect(window.getByText('3 Maja 81B, 00-001 Miasto')).toBeInTheDocument()

  await userEvent.type(window.getByLabelText('Area in m²'), '50')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))
  await waitFor(() =>
    expect(backend.propertyRequests[1]).toMatchObject({ body: { place: { address: '3 Maja 81B, 00-001 Miasto', north: '81' } } }),
  )
})

test('a village without street names needs only a number, and an address can be changed', async () => {
  backend.towns = [{ id: '0000001', name: 'Wieś', where: 'Gmina, łódzkie' }]
  backend.houseNumbers = [{ number: '5', place: place('Wieś 5, 00-001 Wieś (Gmina, łódzkie)') }]
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'Nigdzie')
  expect(await screen.findByText("There's no such town. Check the spelling.")).toBeInTheDocument()
  await userEvent.clear(window.getByLabelText('Town'))
  await userEvent.type(window.getByLabelText('Town'), 'Wi')
  await userEvent.click(await screen.findByRole('option', { name: /Wieś/ }))
  await userEvent.type(await window.findByLabelText('Number'), '5')
  expect(window.queryByLabelText('Street')).not.toBeInTheDocument()
  await userEvent.click(await screen.findByRole('option', { name: '5' }))

  expect(window.queryByLabelText('Town')).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Change' }))
  expect(window.getByLabelText('Town')).toHaveValue('')
})

test('a register that is down says so', async () => {
  backend.towns = [{ id: '0000001', name: 'Miasto', where: 'mazowieckie' }]
  const detail = "The address lookup isn't answering. Try again in a moment."
  server.use(http.get(`${api}/properties/towns/:id/streets`, () => HttpResponse.json({ detail }, { status: 502 })))
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'Miasto')
  await userEvent.click(await screen.findByRole('option', { name: /Miasto/ }))
  expect(await window.findByText(detail)).toBeInTheDocument()
})

test('a flat to estimate needs its address first', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Area in m²'), '50')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))

  expect(window.getByRole('alert')).toHaveTextContent('Choose the address first: the town, the street and the number.')
  expect(backend.propertyRequests).toEqual([])
})

test('a house needs what it is worth, and can say what it cost and whose it is', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.click(window.getByRole('radio', { name: /^House/ }))
  expect(window.queryByLabelText('Town')).not.toBeInTheDocument()
  expect(window.getByLabelText('Name')).toHaveValue('House')
  await userEvent.type(window.getByLabelText("What it's worth today, in zł"), '700000')
  await chooseDay(window.getByLabelText('Day'), '2020-06-01')
  expect(window.getByLabelText('Day')).toHaveTextContent('1 Jun 2020')
  await userEvent.type(window.getByLabelText('Price, in zł'), '400000')
  await userEvent.clear(window.getByLabelText('Your share, in %'))
  await userEvent.type(window.getByLabelText('Your share, in %'), '50')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))

  expect(await screen.findByRole('dialog', { name: 'House' })).toBeInTheDocument()
  expect(backend.propertyRequests).toEqual([
    { path: '', body: { type: 'HOUSE', name: 'House', sharePct: 50, value: 700000, boughtOn: '2020-06-01', boughtFor: 400000 } },
  ])
})

test('a flat is kept when the register is down, and estimated on the next try', async () => {
  backend.properties = [estimatedFlat({ checkedOn: null, estimate: null, value: null, values: [] })]
  open('/assets/p1')
  const window = await dialog('My flat')
  expect(window.getByText(/isn't estimated yet/)).toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Try again' }))
  expect(await window.findByRole('alert')).toHaveTextContent("The register of prices isn't answering")

  backend.estimate = estimatedFlat()
  await userEvent.click(window.getByRole('button', { name: 'Try again' }))
  expect(await window.findByText('Estimate from 20 Dec 2026')).toBeInTheDocument()
})

test('too few sales to estimate it are said', async () => {
  backend.properties = [estimatedFlat({ estimate: null, value: null, values: [] })]
  open('/assets/p1')

  expect(await screen.findByText(/Too few similar flats/)).toBeInTheDocument()
})

test('an estimate from old sales says that it can be further off', async () => {
  backend.properties = [estimatedFlat({ estimate: { ...estimatedFlat().estimate!, distance: 2950, newestSale: '2024-12-20' } })]
  open('/assets/p1')

  expect(await screen.findByText(/sold within 3 km/)).toBeInTheDocument()
  expect(screen.getByText(/late with its register/)).toBeInTheDocument()
})

test("the user's own value counts instead of the estimate, and can be removed", async () => {
  backend.properties = [estimatedFlat()]
  open('/assets/p1')
  const window = await dialog('My flat')
  expect(window.queryByRole('button', { name: /Remove the value/ })).not.toBeInTheDocument()
  await userEvent.type(window.getByLabelText('Value, in zł'), '480000')
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  expect(await window.findByText(/^Typed in, /)).toBeInTheDocument()
  expect(backend.propertyRequests).toEqual([{ path: 'p1/values', body: { date: today(), value: 480000 } }])
  expect(window.queryByText(/7 in 10/)).not.toBeInTheDocument()
  expect(window.getByRole('button', { name: 'Estimate it for me' })).toBeInTheDocument()

  await userEvent.click(window.getByRole('button', { name: 'Remove the value from 20 Dec 2026' }))
  // The last one stays, because something has to say what it's worth
  await waitFor(() => expect(window.queryByRole('button', { name: /Remove the value/ })).not.toBeInTheDocument())
})

test('a day can be cleared, and has to be chosen when there is a price', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.click(window.getByRole('radio', { name: /^House/ }))
  await userEvent.type(window.getByLabelText("What it's worth today, in zł"), '700000')
  await chooseDay(window.getByLabelText('Day'), '2020-06-01')
  await userEvent.click(window.getByLabelText('Day'))
  await userEvent.click(await screen.findByRole('button', { name: 'Clear' }))
  expect(window.getByLabelText('Day')).toHaveTextContent('Choose a day')

  await userEvent.type(window.getByLabelText('Price, in zł'), '400000')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))
  expect(backend.propertyRequests).toEqual([])
})

test('selling keeps it in the list without counting it, and removing takes it away', async () => {
  backend.properties = [property(), property({ id: 'p2', name: 'Plot', type: 'LAND', value: '100000.00' })]
  open('/assets/p1/edit')
  const window = await dialog('Change details')
  await chooseDay(await window.findByLabelText('Sold on'), '2026-12-10')
  await userEvent.click(window.getByRole('button', { name: 'Save' }))
  expect((await dialog('Our house')).getByText('Sold 10 Dec 2026')).toBeInTheDocument()
  expect(backend.propertyRequests).toEqual([{ path: 'p1', body: { name: 'Our house', sharePct: 100, soldOn: '2026-12-10' } }])

  await userEvent.keyboard('{Escape}')
  // Only one still counts, and its own row says how much
  expect(screen.queryByText('Worth together, PLN')).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('link', { name: /Our house/ }))
  await userEvent.click((await dialog('Our house')).getByRole('link', { name: 'Change details' }))
  await userEvent.click((await dialog('Change details')).getByRole('button', { name: 'Remove property' }))
  await waitFor(() => expect(screen.queryByRole('link', { name: /Our house/ })).not.toBeInTheDocument())
})

test('a value typed in over a year ago asks for a new one', async () => {
  backend.properties = [property({ values: [{ date: '2025-01-01', value: '700000.00', source: 'OWN' }] }), estimatedFlat({ id: 'p2' })]
  open('/assets')

  expect((await screen.findByText('Worth together, PLN')).nextElementSibling).toHaveTextContent('1,212,000')
  expect(await screen.findByText(/typed in what Our house is worth over a year ago/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Update it' })).toHaveAttribute('href', '/assets/p1')
})

test('hidden amounts are hidden here too', async () => {
  setAmountsHidden(true)
  backend.properties = [estimatedFlat()]
  open('/assets/p1')

  const window = await dialog('My flat')
  expect(window.queryByText(/512|430|610/)).not.toBeInTheDocument()
  setAmountsHidden(false)
})
