import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { setAmountsHidden } from '@/lib/hiddenAmounts'
import { today } from '@/lib/netWorth'
import { open } from '@/test/app'
import { backend, estimatedFlat, property } from '@/test/backend'

const place = (address: string) => ({ address, north: '486993.22', east: '637005.05' })
const dialog = async (name: string) => within(await screen.findByRole('dialog', { name }))

test('a flat is found by its address and estimated right away', async () => {
  backend.addresses = [place('Zmyślona 1, 00-001 Miasto')]
  backend.estimate = estimatedFlat({ id: 'p9' })
  open('/assets')
  await userEvent.click(await screen.findByRole('link', { name: 'Add property' }))

  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'Miasto')
  await userEvent.type(window.getByLabelText('Street and number'), 'Zmyślona 1{Enter}')
  expect(await window.findByText('Zmyślona 1, 00-001 Miasto')).toBeInTheDocument()
  await userEvent.type(window.getByLabelText('Area in m²'), '48.5')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))

  const flat = await dialog('My flat')
  expect(flat.getAllByText('512,000')[0]).toBeInTheDocument()
  expect(flat.getByText('About 7 in 10 flats like it sell for 430,000 PLN to 610,000 PLN.')).toBeInTheDocument()
  expect(flat.getByText('From 40 similar flats sold within 450 m, the newest on 24 Nov 2026.')).toBeInTheDocument()
  expect(flat.getByRole('link', { name: 'Rejestr Cen Nieruchomości' })).toBeInTheDocument()
  expect(backend.propertyRequests).toEqual([
    { path: 'address-search', body: { town: 'Miasto', street: 'Zmyślona 1' } },
    { path: '', body: { type: 'FLAT', name: 'Flat', sharePct: 100, area: 48.5, place: place('Zmyślona 1, 00-001 Miasto') } },
    { path: 'p9/estimate' },
  ])
})

test('one of several places with the same name is chosen, and none says so', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Town'), 'Dąbrówka')
  await userEvent.type(window.getByLabelText('Street and number'), '5')
  await userEvent.click(window.getByRole('button', { name: 'Find address' }))
  expect(await window.findByText(/There's no such address/)).toBeInTheDocument()

  backend.addresses = [place('Dąbrówka 5 (Buczek, łódzkie)'), place('Dąbrówka 5 (Brzyska, podkarpackie)')].map((each, index) => ({ ...each, north: `${index}` }))
  await userEvent.click(window.getByRole('button', { name: 'Find address' }))
  await userEvent.click(await window.findByRole('button', { name: 'Dąbrówka 5 (Brzyska, podkarpackie)' }))

  expect(window.queryByLabelText('Town')).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Change' }))
  expect(window.getByLabelText('Town')).toBeInTheDocument()
  expect(window.queryByText('Which one?')).not.toBeInTheDocument()
})

test('a flat to estimate needs its address first', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.type(window.getByLabelText('Area in m²'), '50')
  await userEvent.click(window.getByRole('button', { name: 'Add property' }))

  expect(window.getByRole('alert')).toHaveTextContent('Find the address first.')
  expect(backend.propertyRequests).toEqual([])
})

test('a house needs what it is worth, and can say what it cost and whose it is', async () => {
  open('/assets/new')
  const window = await dialog('Add property')
  await userEvent.click(window.getByRole('radio', { name: /^House/ }))
  expect(window.queryByLabelText('Town')).not.toBeInTheDocument()
  expect(window.getByLabelText('Name')).toHaveValue('House')
  await userEvent.type(window.getByLabelText("What it's worth today, in zł"), '700000')
  await userEvent.type(window.getByLabelText('Day'), '2020-06-01')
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

test('selling keeps it in the list without counting it, and removing takes it away', async () => {
  backend.properties = [property(), property({ id: 'p2', name: 'Plot', type: 'LAND', value: '100000.00' })]
  open('/assets/p1/edit')
  const window = await dialog('Change details')
  await userEvent.type(await window.findByLabelText('Sold on'), '2026-12-10')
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
