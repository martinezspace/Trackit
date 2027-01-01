import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, bankConnection, categories, categorised, rule } from '@/test/backend'
import { showOnPhone } from '@/test/screen'

const main = () => within(screen.getByRole('main'))

test('Settings lists every account, and each opens the window to edit it', async () => {
  backend.accounts = [account()]
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' }), bankAccount({ id: 'files', displayName: 'From files', name: 'From files' })]
  backend.connections = [bankConnection({ lastSyncedAt: new Date().toISOString().slice(0, 19) })]
  open('/settings/accounts')

  const investments = within(await screen.findByRole('region', { name: 'Investments' }))
  expect(investments.getByRole('link', { name: /My XTB.*Regular account, XTB/ })).toHaveAttribute('href', '/investments/accounts/a1/edit')
  const banks = within(await screen.findByRole('region', { name: 'Banks' }))
  expect(await banks.findByText('Access until 17 Jun 2027')).toBeInTheDocument()
  expect(banks.getByRole('link', { name: /Erste PLN.*Updated/ })).toHaveAttribute('href', '/banking/accounts/bank-1/edit?from=settings')
  await userEvent.click(banks.getByRole('link', { name: /From files.*From statement files/ }))

  expect(await screen.findByRole('dialog')).toBeInTheDocument()
})

test('a closed account is listed apart, and can be opened again', async () => {
  backend.accounts = [account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  backend.bankAccounts = [bankAccount({ id: 'old', name: 'Old', displayName: 'Old', active: false, closedOn: '2026-02-10' })]
  open('/settings/accounts')

  const closed = within(await screen.findByRole('region', { name: 'Closed' }))
  expect(await closed.findAllByText('Closed 10 Feb 2026. Its past still counts')).toHaveLength(2)
  await userEvent.click(closed.getByRole('button', { name: 'Reopen Old' }))

  await waitFor(() => expect(backend.accountActions).toEqual(['reopen old']))
  expect(screen.getByRole('heading', { name: 'Accounts and banks', level: 1 })).toBeInTheDocument()
})

test('the main currency chosen in Settings is what Investments asks for and shows', async () => {
  backend.accounts = [account()]
  open('/settings/language')
  await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Main currency' }), 'EUR, Euro')

  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)

  expect(await screen.findByRole('heading', { name: 'My XTB, EUR' })).toBeInTheDocument()
  expect(backend.portfolioRequests.at(-1)?.currency).toBe('EUR')
})

test('without accounts, Settings leads to adding the first ones', async () => {
  open('/settings/accounts')

  expect(await screen.findByRole('link', { name: 'Add an investment account' })).toHaveAttribute('href', '/investments/accounts/new')
  expect(await screen.findByRole('link', { name: 'Add a bank' })).toHaveAttribute('href', '/banking/connect')
})

test('Settings opens its first topic, and keeps the others next to it', async () => {
  open('/settings')
  expect(await screen.findByRole('heading', { name: 'Colours', level: 1 })).toBeInTheDocument()
  const topics = within(screen.getByRole('navigation', { name: 'Topics in Settings' }))
  expect(topics.getAllByRole('link')).toHaveLength(6)
  expect(topics.getByRole('link', { name: 'Colours' })).toHaveAttribute('aria-current', 'page')
  await userEvent.click(topics.getByRole('link', { name: 'Your data' }))

  expect(await screen.findByRole('heading', { name: 'Your data', level: 1 })).toBeInTheDocument()
})

test('on a phone, Settings is a list that says what each topic is set to', async () => {
  showOnPhone()
  backend.accounts = [account()]
  backend.rules = [rule()]
  open('/settings')
  const topics = within(await screen.findByRole('navigation', { name: 'Topics in Settings' }))

  expect(topics.getByRole('link', { name: /Language and currency.*English, PLN/ })).toBeInTheDocument()
  expect(await topics.findByRole('link', { name: /Accounts and banks.*1 investment account/ })).toBeInTheDocument()
  expect(await topics.findByRole('link', { name: /Categories and rules.*1 rule/ })).toBeInTheDocument()
  await userEvent.click(topics.getByRole('link', { name: /Your data/ }))

  expect(await screen.findByRole('heading', { name: 'Your data', level: 1 })).toBeInTheDocument()
  await userEvent.click(within(screen.getAllByRole('banner')[0]!).getAllByRole('link', { name: 'Settings' })[0]!)
  expect(await screen.findByRole('heading', { name: 'Settings', level: 1 })).toBeInTheDocument()
})

test('your own categories are added, renamed and deleted in Settings', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.ownCategories = [{ ...categories[0]!, id: 'own-1', userId: 'user-1', name: 'Parents', type: 'CREDIT', code: null, system: false }]
  open('/settings/categories')

  await userEvent.click(await screen.findByRole('link', { name: /Parents.*Income/ }))
  const edit = within(await screen.findByRole('dialog', { name: 'Edit the category' }))
  await userEvent.clear(await edit.findByRole('textbox', { name: 'Name' }))
  await userEvent.type(edit.getByRole('textbox', { name: 'Name' }), 'Family')
  await userEvent.click(edit.getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.ownCategories[0]!.name).toBe('Family'))

  await userEvent.click(await screen.findByRole('link', { name: /Family.*Income/ }))
  await userEvent.click(await screen.findByRole('button', { name: 'Delete' }))
  expect(await screen.findByText(/None yet\. The ones everybody has/)).toBeInTheDocument()

  await userEvent.click(await screen.findByRole('link', { name: 'Add a category' }))
  const added = within(await screen.findByRole('dialog', { name: 'New category' }))
  await userEvent.type(added.getByRole('textbox', { name: 'Name' }), 'Climbing')
  expect(added.getByRole('radio', { name: /Spending/ })).toBeChecked()
  await userEvent.click(added.getByRole('button', { name: 'Add it' }))
  expect(await screen.findByRole('link', { name: /Climbing.*Spending/ })).toBeInTheDocument()
})

test('a rule is added after seeing what it would sort', async () => {
  backend.bankTransactions = [
    categorised('GROCERIES', { id: 't1', payee: 'Corner Shop' }),
    categorised('FEES', { id: 't2', payee: 'Corner Shop' }),
    categorised('FEES', { id: 't3', payee: 'Corner Shop', categorizationStatus: 'MANUAL' }),
  ]
  open('/settings/categories')
  expect(await screen.findByText(/No rules yet/)).toBeInTheDocument()

  await userEvent.click(screen.getByRole('link', { name: 'Add a rule' }))
  const window = within(await screen.findByRole('dialog', { name: 'Add a rule' }))
  const add = await window.findByRole('button', { name: 'Add the rule' })
  expect(add).toBeDisabled()
  await userEvent.type(window.getByRole('textbox', { name: 'It says' }), 'corner')
  await userEvent.selectOptions(window.getByRole('combobox', { name: 'Money' }), 'Only going out')
  await userEvent.selectOptions(window.getByRole('combobox', { name: 'Category' }), 'Groceries')

  expect(await window.findByText('3 payments fit')).toBeInTheDocument()
  expect(window.getByText('1 is in Groceries already. 1 will change. 1 keeps the category you chose for it.')).toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'See the newest' }))
  expect(window.getAllByRole('listitem')).toHaveLength(3)
  await userEvent.click(add)

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.ruleChanges).toEqual([
    {
      action: 'POST',
      body: { name: 'corner', matchField: 'BOTH', matchPattern: 'corner', direction: 'OUTBOUND', categoryId: 'cat-GROCERIES' },
    },
  ])
})

test('a rule says what it sorts by and how many payments, and can be changed and deleted', async () => {
  backend.rules = [
    rule(),
    rule({ id: 'rule-2', matchField: 'ACCOUNT', matchPattern: 'PL61109010140000071219812874', name: 'Rent', direction: null, categoryId: 'cat-HOUSING', categoryName: 'Housing', payments: 1 }),
  ]
  open('/settings/categories')

  expect(await screen.findByRole('link', { name: /Rent.*Housing, by account number.*1 payment/ })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: /Corner Shop.*Groceries, by shop or person, only money going out.*3 payments/ }))
  const window = within(await screen.findByRole('dialog', { name: 'Edit the rule' }))
  await userEvent.selectOptions(await window.findByRole('combobox', { name: 'Money' }), 'Going either way')
  await userEvent.click(window.getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.ruleChanges).toHaveLength(1))
  expect(backend.ruleChanges[0]).toMatchObject({ action: 'PATCH rule-1', body: { eitherDirection: true, matchPattern: 'Corner Shop' } })

  await userEvent.click(await screen.findByRole('link', { name: /Rent/ }))
  await userEvent.click(await screen.findByRole('button', { name: 'Delete' }))
  await waitFor(() => expect(screen.queryByRole('link', { name: /Rent/ })).not.toBeInTheDocument())
  expect(backend.ruleChanges.at(-1)).toEqual({ action: 'DELETE rule-2' })
})

test('without a profile, the household says to make one first', async () => {
  open('/settings/household')

  expect(await main().findByRole('link', { name: 'Make your profile' })).toHaveAttribute('href', '/profile')
})

test('amounts can start hidden each time the app opens', async () => {
  open('/settings/language')
  const hide = await screen.findByRole('switch', { name: 'Hide amounts when the app opens' })

  await userEvent.click(hide)

  expect(hide).toHaveAttribute('aria-checked', 'true')
})
