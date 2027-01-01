import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import type { Account, NewAccount } from '@/api/accounts'
import type {
  Bank,
  BankAccount,
  BankBalances,
  BankConnection,
  SharedExpense,
  BankTransaction,
  OtherAccount,
  RecurringPayment,
  RecurringPayments,
  Category,
  StatementAccountChoice,
  StatementImport,
  StatementPreview,
  StatementIssue,
} from '@/api/banking'
import type { Budget, HouseholdBudget } from '@/api/budget'
import type { Goal } from '@/api/goals'
import type { Income } from '@/api/income'
import type { Rule } from '@/api/rules'
import type { AssetDays, HouseNumber, NewProperty, Place, Property, Street, Town } from '@/api/assets'
import type { BondOffer, BondPurchase, NewBonds } from '@/api/bonds'
import type { HouseholdCosts, HouseholdMoney, HouseholdPayment } from '@/api/household'
import type { Instrument, InstrumentPosition, Transaction } from '@/api/instruments'
import type { Import, ImportIssue, ImportPreview } from '@/api/imports'
import type { AccountTransaction } from '@/api/transactions'
import type { Holding, Performance, Portfolio, PortfolioAccount } from '@/api/portfolio'
import type {
  Comment,
  HouseholdSharing,
  Notification,
  OfferedTrade,
  Person,
  PersonNumbers,
  Post,
  Profile,
  ProfileChange,
  Sharing,
  Suggestion,
} from '@/api/social'
import type { ColumnMatch, FileMatch } from '@/lib/matching'

const api = `${window.location.origin}/api/investments/api`
const bankingApi = `${window.location.origin}/api/banking/api`
const socialApi = `${window.location.origin}/api/social/api`

export const fileMatch = (changes: Partial<FileMatch> = {}): FileMatch => {
  return {
    sheets: ['trades.csv'],
    sheet: 0,
    topRows: [
      { number: 1, cells: ['Day', 'Operation', 'Total'] },
      { number: 2, cells: ['05.02.2026', 'Buy', '-301,00'] },
    ],
    headerRow: 1,
    columns: [
      { index: 0, name: 'Day', examples: ['05.02.2026'], field: 'DATE' },
      { index: 1, name: 'Operation', examples: ['Buy', 'Rebate'], field: 'KIND' },
      { index: 2, name: 'Total', examples: ['-301,00', '5,00'], field: null },
    ],
    words: [
      { word: 'Buy', count: 2, meaning: 'BUY' },
      { word: 'Rebate', count: 1, meaning: null },
    ],
    dateOrder: 'DAY_FIRST',
    decimalMark: 'COMMA',
    missing: [],
    remembered: false,
    ...changes,
  }
}

export const importPreview = (changes: Partial<ImportPreview> = {}): ImportPreview => {
  return {
    file: fileMatch(),
    count: 2,
    rows: [
      {
        rowNumber: 2,
        type: 'BUY',
        date: '2026-02-05',
        instrument: 'AAPL',
        quantity: '2',
        price: '150.50',
        priceCurrency: 'USD',
        amount: '-301.00',
        currency: 'USD',
        fee: '1.20',
      },
    ],
    issueCount: 1,
    issues: [{ rowNumber: 4, kind: 'UNKNOWN', reason: "This is a kind of row TrackIt doesn't know" }],
    onlyTrades: true,
    ...changes,
  }
}

export const statementPreview = (changes: Partial<StatementPreview> = {}): StatementPreview => {
  return {
    file: fileMatch({ words: [] }),
    count: 1,
    rows: [{ rowNumber: 2, date: '2026-02-05', amount: '-50.00', description: 'Card payment', otherParty: 'Shop', balance: '950.00' }],
    leftOut: 0,
    issueCount: 0,
    issues: [],
    currency: 'EUR',
    ...changes,
  }
}

/** Stands in for the backend. Tests put their data here, and it's emptied after each one. */
export const backend = {
  accounts: [] as Account[],
  imports: [] as Import[],
  issues: [] as ImportIssue[],
  /** The numbers of each account. One that isn't here is empty. */
  portfolio: [] as PortfolioAccount[],
  /** Which accounts and dates the page asked for, the newest last */
  portfolioRequests: [] as {
    accountIds: string[]
    from: string | null
    to: string | null
    kind: string | null
    currency: string | null
  }[],
  /** Changes to the numbers of the chosen accounts together, which add up the values of each */
  together: {} as Partial<Portfolio>,
  /** What accounts brought in, with the changes of a year over an empty one */
  income: {} as Partial<Income>,
  /** The accounts and the year of each request for it, the newest last */
  incomeRequests: [] as { accountIds: string[]; year: string | null }[],
  uploads: [] as { accountId: string | null; format: string | null }[],
  instruments: [] as Instrument[],
  positions: [] as InstrumentPosition[],
  transactions: [] as AccountTransaction[],
  /** What was sold in the month of any day that's asked about */
  bondOffer: [] as BondOffer[],
  bonds: [] as BondPurchase[],
  /** What was sent to buy, and to give back early */
  bondRequests: [] as unknown[],
  properties: [] as Property[],
  /** What all property was worth, oldest first. Without any it's the same every day, and bought before. */
  assetDays: [] as AssetDays['days'],
  /** What there is to choose an address from. Without streets, it's a village where they have no names. */
  towns: [] as Town[],
  streets: [] as Street[],
  houseNumbers: [] as HouseNumber[],
  /** What each request about property sent, the newest last */
  propertyRequests: [] as { path: string; body?: unknown }[],
  /** What the register of prices leads to. Without it the register doesn't answer. */
  estimate: undefined as Partial<Property> | undefined,
  merges: [] as { from: string; into: string }[],
  bankAccounts: [] as BankAccount[],
  /** Open fixed-term deposits, which count every day here */
  deposits: [] as BankBalances['deposits'],
  bankTransactions: [] as BankTransaction[],
  /** The balance at the end of each day of each account, oldest first */
  dailyBalances: {} as Record<string, { date: string; balance: string }[]>,
  /** What the next statement import answers. Without one it's refused, as bank-account-service refuses an empty file. */
  statementResult: undefined as StatementImport | StatementImport[] | undefined,
  /** The accounts the file could be from, until one is chosen */
  whichAccount: [] as StatementAccountChoice[],
  /** Whether a statement is from a bank TrackIt doesn't know, so its columns have to be matched */
  unknownBank: false,
  importPreview: importPreview(),
  statementPreview: statementPreview(),
  /** What was chosen each time a file with matched columns was sent, with the address's part after the ? */
  matches: [] as { path: string; query: string; match: ColumnMatch | null; accountName: string | null }[],
  statementIssues: [] as StatementIssue[],
  /** The format of each statement sent. jsdom loses the file's name on the way, so it isn't kept. */
  statementUploads: [] as (string | null)[],
  /** Accounts the user's money moves through that aren't theirs here */
  otherAccounts: [] as OtherAccount[],
  otherAccountAnswers: [] as unknown[],
  /** The user's limits and what's spent of each. The dates are those of the month. */
  budget: undefined as Budget | undefined,
  householdBudget: undefined as HouseholdBudget | undefined,
  /** The day each request for a budget asked about, null for today, the newest last */
  budgetDays: [] as (string | null)[],
  /** What each change of a budget sent, the newest last */
  budgetChanges: [] as unknown[],
  goals: [] as Goal[],
  /** What each change of goals sent, as "POST" or "PUT japan", the newest last */
  goalChanges: [] as { action: string; body?: unknown }[],
  recurring: [] as RecurringPayment[],
  notRecurring: [] as RecurringPayments['hidden'],
  banks: [] as Bank[],
  connections: [] as BankConnection[],
  sharedExpenses: [] as SharedExpense[],
  /** Payments TrackIt ticks for the user */
  suggestedPayments: [] as string[],
  /** What each request to bank-account-service's connection endpoints sent, the newest last */
  connectionRequests: [] as { path: string; body?: unknown }[],
  renames: [] as { id: string; displayName: string }[],
  /** The query of each request for the banking summary, the newest last */
  summaryRequests: [] as Record<string, string | string[]>[],
  /** What each change of a transaction sent, the newest last */
  transactionChanges: [] as { id: string; body: unknown }[],
  /** Closing, reopening and deleting bank accounts, the newest last */
  accountActions: [] as string[],
  /** Categories the user made */
  ownCategories: [] as Category[],
  /** The newest first, as they're tried */
  rules: [] as Rule[],
  /** What each change of a rule sent, as "POST" or "DELETE rule-1", the newest last */
  ruleChanges: [] as { action: string; body?: unknown }[],
  /** The user's own profile, missing until it's made. Its counts are worked out from people. */
  profile: undefined as Profile | undefined,
  /** Handles other people have, so that saving one of them is refused */
  takenHandles: [] as string[],
  /** What each change of what followers see sent, the newest last */
  sharingChanges: [] as Partial<Sharing>[],
  /** Everyone else, as the user sees them, apart from those the user blocked */
  people: [] as Person[],
  blocked: [] as Person[],
  /** How many each person follows and is followed by, on their page. Missing is none. */
  personCounts: {} as Record<string, { followers: number; following: number }>,
  /** Following, answering and blocking, as "follow ola", the newest last */
  personActions: [] as string[],
  /** What the user shares with their partner, or with the one they invited */
  householdSharing: { followerView: false, accounts: [] } as HouseholdSharing,
  /** Whether the partner lets the user see what their followers do */
  partnerShowsFollowerView: false,
  /** What two partners share with each other. Without it nothing is. */
  householdMoney: undefined as HouseholdMoney | undefined,
  householdCosts: undefined as HouseholdCosts | undefined,
  /** What both paid on each day, oldest first */
  householdDays: [] as { date: string; spent: string }[],
  /** The newest first */
  householdPayments: [] as HouseholdPayment[],
  /** What each person shares. Missing is nothing. */
  personNumbers: {} as Record<string, Partial<PersonNumbers>>,
  /** The query of each request for someone's numbers, the newest last */
  numbersRequests: [] as Record<string, string>[],
  /** Every post anyone can see, the newest first */
  posts: [] as Post[],
  /** What instruments cost each day, by their ids. The others have no prices. */
  prices: {} as Record<string, [date: string, price: string][]>,
  /** Trades waiting for a post, the newest first */
  offeredTrades: [] as OfferedTrade[],
  /** The ids of trades the user chose not to write about */
  dismissedTrades: [] as string[],
  suggestions: [] as Suggestion[],
  /** Comments of each post, the oldest first */
  comments: {} as Record<string, Comment[]>,
  /** The newest first */
  notifications: [] as Notification[],
  /** The time of the newest one seen, null before the first look */
  seenUntil: null as string | null,
  /** Why the download or deleting everything is refused, when it is */
  myDataRefused: undefined as { status: number; detail: string } | undefined,
  /** How many times everything was deleted */
  deletedEverything: 0,
}

export const resetBackend = () => {
  backend.myDataRefused = undefined
  backend.deletedEverything = 0
  backend.otherAccounts = []
  backend.otherAccountAnswers = []
  backend.budget = undefined
  backend.householdBudget = undefined
  backend.budgetDays = []
  backend.budgetChanges = []
  backend.goals = []
  backend.goalChanges = []
  backend.recurring = []
  backend.notRecurring = []
  backend.accounts = []
  backend.imports = []
  backend.issues = []
  backend.portfolio = []
  backend.portfolioRequests = []
  backend.together = {}
  backend.income = {}
  backend.incomeRequests = []
  backend.uploads = []
  backend.instruments = []
  backend.positions = []
  backend.transactions = []
  backend.bondOffer = []
  backend.bonds = []
  backend.bondRequests = []
  backend.properties = []
  backend.assetDays = []
  backend.towns = []
  backend.streets = []
  backend.houseNumbers = []
  backend.propertyRequests = []
  backend.estimate = undefined
  backend.merges = []
  backend.bankAccounts = []
  backend.deposits = []
  backend.bankTransactions = []
  backend.dailyBalances = {}
  backend.statementResult = undefined
  backend.whichAccount = []
  backend.unknownBank = false
  backend.importPreview = importPreview()
  backend.statementPreview = statementPreview()
  backend.matches = []
  backend.statementIssues = []
  backend.statementUploads = []
  backend.banks = []
  backend.connections = []
  backend.sharedExpenses = []
  backend.suggestedPayments = []
  backend.connectionRequests = []
  backend.renames = []
  backend.summaryRequests = []
  backend.transactionChanges = []
  backend.accountActions = []
  backend.ownCategories = []
  backend.rules = []
  backend.ruleChanges = []
  backend.profile = undefined
  backend.takenHandles = []
  backend.sharingChanges = []
  backend.people = []
  backend.blocked = []
  backend.personCounts = {}
  backend.personActions = []
  backend.householdSharing = { followerView: false, accounts: [] }
  backend.partnerShowsFollowerView = false
  backend.householdMoney = undefined
  backend.householdCosts = undefined
  backend.householdDays = []
  backend.householdPayments = []
  backend.personNumbers = {}
  backend.numbersRequests = []
  backend.posts = []
  backend.prices = {}
  backend.offeredTrades = []
  backend.dismissedTrades = []
  backend.suggestions = []
  backend.comments = {}
  backend.notifications = []
  backend.seenUntil = null
}

/** Adam's comment, which only he can change */
export const comment = (changes: Partial<Comment> = {}): Comment => ({
  id: 'comment-1',
  author: { userId: '00000000-0000-0000-0000-000000000003', handle: 'adam', displayName: 'Adam' },
  mine: false,
  canDelete: false,
  body: 'Good call.',
  writtenAt: '2026-12-19T12:00:00Z',
  editedAt: null,
  ...changes,
})

/** A trade the user made yesterday, that took their share of it from nothing to 3% */
export const offeredTrade = (changes: Partial<OfferedTrade> = {}): OfferedTrade => ({
  tradeId: 'trade-1',
  date: '2026-12-19',
  side: 'BUY',
  instrumentId: 'asml',
  instrumentName: 'ASML',
  accountType: 'IKE',
  broker: 'XTB',
  accountName: null,
  ticker: 'ASML',
  quantity: '1',
  percentBefore: '7.5',
  percentAfter: '9.4',
  ...changes,
})

/** Ola's post about a new position, without her portfolio */
export const post = (changes: Partial<Post> = {}): Post => ({
  id: 'post-1',
  author: { userId: '00000000-0000-0000-0000-000000000002', handle: 'ola', displayName: 'Ola' },
  mine: false,
  side: 'BUY',
  label: 'NEW',
  tradedOn: '2026-12-18',
  instrumentId: 'novo',
  instrumentName: 'Novo Nordisk',
  ticker: 'NVO',
  accountType: 'IKE',
  broker: 'XTB',
  accountName: null,
  percentBefore: '0.0',
  percentAfter: '3.0',
  body: 'Small on purpose.',
  publishedAt: '2026-12-19T10:00:00Z',
  editedAt: null,
  comments: 0,
  split: [],
  ...changes,
})

/** Percentages shared and amounts not, as social-service starts a profile */
export const profile = (changes: Partial<Profile> = {}): Profile => ({
  userId: '00000000-0000-0000-0000-000000000001',
  handle: 'marcin',
  displayName: 'Marcin',
  bio: null,
  createdAt: '2026-12-20',
  sharing: {
    savingsRate: true,
    performance: true,
    netWorthGrowth: true,
    portfolioInPosts: false,
    amountSaved: false,
    netWorth: false,
  },
  accounts: [],
  followers: 0,
  following: 0,
  requests: 0,
  ...changes,
})

/** Someone the user isn't connected with yet */
export const person = (changes: Partial<Person> = {}): Person => ({
  userId: '00000000-0000-0000-0000-000000000002',
  handle: 'ola',
  displayName: 'Ola',
  bio: null,
  createdAt: '2026-01-10',
  following: 'NONE',
  followsYou: false,
  requestedYou: false,
  partner: 'NONE',
  ...changes,
})

/** A comment on the user's post, unless changed */
export const notification = (changes: Partial<Notification> = {}): Notification => ({
  id: 'comment-1',
  type: 'COMMENT',
  at: '2026-12-20T10:00:00Z',
  person: person(),
  comment: { id: 'comment-1', body: 'Good call.', postId: 'post-1', instrumentName: 'ASML', onOwnPost: true },
  ...changes,
})

/** Counts come from the people, as social-service counts the follows */
const withCounts = (own: Profile): Profile => ({
  ...own,
  followers: backend.people.filter(({ followsYou }) => followsYou).length,
  following: backend.people.filter(({ following }) => following === 'FOLLOWING').length,
  requests: backend.people.filter(({ requestedYou }) => requestedYou).length,
})

/** To the followers they accepted, and to their partner if they let them */
const showsNumbers = ({ following, partner }: Person) =>
  following === 'FOLLOWING' || (partner === 'PARTNER' && backend.partnerShowsFollowerView)

const noProfile = () => HttpResponse.json({ status: 400, detail: 'Make your profile first' }, { status: 400 })

/** Changes someone the user can see, and keeps what was done */
const changePerson = (action: string, id: unknown, change: Partial<Person>) => {
  const found = backend.people.find(({ userId }) => userId === id)
  if (!found) return HttpResponse.json({ status: 404, detail: "That person can't be found" }, { status: 404 })
  backend.personActions.push(`${action} ${found.handle}`)
  Object.assign(found, change)
  return new HttpResponse(null, { status: 204 })
}

export const bankConnection = (changes: Partial<BankConnection> = {}): BankConnection => {
  return {
    id: 'conn-1',
    bankName: 'Mock ASPSP',
    country: 'PL',
    status: 'ACTIVE',
    consentExpiresAt: '2027-06-17T11:50:00',
    lastSyncedAt: '2026-12-19T10:30:00',
    lastError: null,
    createdAt: '2026-12-19T10:00:00',
    ...changes,
  }
}

export const bankAccount = (changes: Partial<BankAccount> = {}): BankAccount => {
  return {
    id: 'bank-1',
    connectionId: null,
    userId: 'user-1',
    externalAccountId: null,
    iban: 'PL11109010140000071219812874',
    displayName: 'Erste PLN ··2874',
    name: 'Erste PLN ··2874',
    currency: 'PLN',
    accountType: 'CURRENT',
    currentBalance: '1150.00',
    availableBalance: null,
    balanceUpdatedAt: '2026-02-05T00:00:00',
    active: true,
    closedOn: null,
    createdAt: '2026-03-10T10:00:00',
    updatedAt: '2026-03-10T10:00:00',
    ...changes,
  }
}

const emptyBudget: Budget = { period: 'MONTH', startDay: 1, from: '2026-12-01', to: '2026-12-31', currency: 'PLN', limits: [] }

export const goal = (changes: Partial<Goal> = {}): Goal => ({
  id: 'japan',
  kind: 'NAMED',
  name: 'Japan',
  target: '12000.00',
  months: null,
  currency: 'PLN',
  dueOn: null,
  accountId: null,
  accountSource: null,
  saved: '3000.00',
  ...changes,
})

export const recurringPayment = (changes: Partial<RecurringPayment> = {}): RecurringPayment => {
  return {
    transactionId: 'r1',
    payee: 'Netflix',
    categoryId: 'c-subscriptions',
    categoryCode: 'SUBSCRIPTIONS',
    period: 'MONTH',
    amount: '60.00',
    currency: 'PLN',
    varies: false,
    perYear: '720.00',
    before: null,
    changedOn: null,
    since: '2025-06-30',
    lastDate: '2025-11-30',
    nextDate: '2025-12-30',
    active: true,
    ...changes,
  }
}

export const otherAccount = (changes: Partial<OtherAccount> = {}): OtherAccount => {
  return {
    number: '10102010260000042270201111',
    kind: 'MINE',
    name: 'Jan Testowy',
    title: 'Na wakacje',
    bank: 'PKO BP',
    count: 3,
    firstDate: '2025-11-02',
    lastDate: '2025-12-10',
    moved: [{ currency: 'PLN', sent: '3500.00', received: '400.50' }],
    ...changes,
  }
}

export const bankTransaction = (changes: Partial<BankTransaction> = {}): BankTransaction => {
  return {
    id: 'bt-1',
    accountId: 'bank-1',
    userId: 'user-1',
    externalId: 'file:1',
    amount: '50.00',
    direction: 'OUTBOUND',
    currency: 'PLN',
    bookingDate: '2026-02-04',
    valueDate: '2026-02-02',
    description: 'DOP. VISA PŁATNOŚĆ KARTĄ',
    merchantName: null,
    // The backend cleans it from the other party or the description, which tests don't need to repeat
    payee: changes.merchantName ?? null,
    counterpartyAccount: null,
    balanceAfter: '950.00',
    categoryId: null,
    categoryName: null,
    categoryCode: null,
    kind: changes.direction === 'INBOUND' ? 'INCOME' : 'SPENDING',
    categorizationStatus: 'UNCATEGORIZED',
    manual: false,
    notes: null,
    personal: false,
    repays: null,
    paidBack: [],
    createdAt: '2026-03-10T10:00:00',
    updatedAt: '2026-03-10T10:00:00',
    ...changes,
  }
}

/** Sorts one shop's payments, 3 of them so far, unless changed */
export const rule = (changes: Partial<Rule> = {}): Rule => ({
  id: 'rule-1',
  userId: 'user-1',
  name: 'Corner Shop',
  matchField: 'PAYEE',
  matchPattern: 'Corner Shop',
  direction: 'OUTBOUND',
  amountMin: null,
  amountMax: null,
  categoryId: 'cat-GROCERIES',
  categoryName: 'Groceries',
  priority: 0,
  payments: 3,
  active: true,
  createdAt: '2026-03-10T10:00:00',
  updatedAt: '2026-03-10T10:00:00',
  ...changes,
})

const systemCategories: [string, string, string][] = [
  ['GROCERIES', 'Groceries', 'DEBIT'],
  ['EATING_OUT', 'Eating out', 'DEBIT'],
  ['HOUSING', 'Housing', 'DEBIT'],
  ['FEES', 'Bank fees', 'DEBIT'],
  ['FAMILY_FRIENDS', 'Family and friends', 'BOTH'],
  ['SALARY', 'Salary', 'CREDIT'],
  ['INVESTING', 'Investing', 'BOTH'],
  ['OWN_TRANSFER', 'Own transfer', 'BOTH'],
]

/** The categories every user has, as bank-account-service lists them, with the id cat-CODE. */
export const categories: Category[] = systemCategories.map(([code, name, type], index) => ({
  id: `cat-${code}`,
  userId: null,
  name,
  type,
  icon: null,
  color: null,
  parentId: null,
  system: true,
  sortOrder: (index + 1) * 10,
  code,
  createdAt: '2026-03-10T10:00:00',
  children: [],
}))

const kindOf = (code: string | null, direction: string) => {
  if (code === 'OWN_TRANSFER') return 'TRANSFER'
  if (code === 'INVESTING') return 'INVESTING'
  if (code === 'FAMILY_FRIENDS' || categories.find((each) => each.code === code)?.type === 'DEBIT') return 'SPENDING'
  return direction === 'INBOUND' ? 'INCOME' : 'SPENDING'
}

/** A transaction placed in one of the categories every user has, as the guesses would. */
export const categorised = (code: string, changes: Partial<BankTransaction> = {}): BankTransaction => {
  const category = categories.find((each) => each.code === code)!
  const transaction = bankTransaction(changes)
  return {
    ...transaction,
    categoryId: category.id,
    categoryName: category.name,
    categoryCode: code,
    kind: kindOf(code, transaction.direction),
    categorizationStatus: 'AUTO',
    ...changes,
  }
}

const matches = (transaction: BankTransaction, query: URLSearchParams) => {
  const accountIds = query.getAll('accountIds').flatMap((ids) => ids.split(','))
  const from = query.get('from')
  const to = query.get('to')
  const search = query.get('search')?.toLowerCase()
  const kinds = query.getAll('kind').flatMap((each) => each.split(','))
  return (
    (accountIds.length === 0 || accountIds.includes(transaction.accountId)) &&
    (!from || transaction.bookingDate >= from) &&
    (!to || transaction.bookingDate <= to) &&
    (kinds.length === 0 || (kinds.includes(transaction.kind) && !transaction.repays)) &&
    (!query.get('direction') || transaction.direction === query.get('direction')) &&
    (!query.get('categoryId') || transaction.categoryId === query.get('categoryId')) &&
    (query.get('uncategorised') !== 'true' || (transaction.categoryId === null && !transaction.repays)) &&
    (!search || `${transaction.merchantName ?? ''} ${transaction.description ?? ''}`.toLowerCase().includes(search))
  )
}

/** What the backend groups transactions to sort by: the other account, else the payee, and the direction. */
const sortedWith = ({ id, direction, counterpartyAccount, payee }: BankTransaction) => {
  const account = counterpartyAccount?.replace(/\D/g, '')
  if (account) return `${direction} account ${account}`
  return payee ? `${direction} payee ${payee.toLowerCase()}` : id
}

const keepMatch = async (path: string, request: Request) => {
  // Read as text, because a file sent by the test browser can't be read back as a form
  const text = await request.text()
  const part = (name: string) => new RegExp(`name="${name}"\\r\\n(?:[^\\r]+\\r\\n)*\\r\\n([^\\r]*)`).exec(text)?.[1] ?? null
  const match = part('match')
  backend.matches.push({
    path,
    query: new URL(request.url).search,
    match: match ? (JSON.parse(match) as ColumnMatch) : null,
    accountName: part('accountName'),
  })
}

export const statementImport = (changes: Partial<StatementImport> = {}): StatementImport => {
  return {
    id: 'statement-1',
    accountId: 'bank-1',
    accountName: 'Erste PLN ··2874',
    format: 'ERSTE_CSV',
    filename: 'historia.csv',
    status: 'COMPLETED',
    newCount: 3,
    duplicateCount: 0,
    failedCount: 0,
    mismatchCount: 0,
    pendingCount: 0,
    failureReason: null,
    createdAt: '2026-03-10T10:00:00Z',
    ...changes,
  }
}

export const account = (changes: Partial<Account> = {}): Account => {
  return {
    id: 'a1',
    accountType: 'BROKERAGE',
    brokerName: 'XTB',
    displayName: 'My XTB',
    accountNumber: null,
    currency: 'PLN',
    closedOn: null,
    active: true,
    notes: null,
    createdAt: '2026-01-01T10:00:00Z',
    ...changes,
  }
}

export const finishedImport = (changes: Partial<Import> = {}): Import => {
  return {
    id: 'i1',
    accountId: 'a1',
    brokerFormat: 'XTB_STANDARD',
    filename: 'xtb.xlsx',
    status: 'COMPLETED',
    newCount: 12,
    duplicateCount: 3,
    skippedCount: 0,
    failedCount: 0,
    unknownCount: 0,
    mismatchCount: null,
    savedSoFar: null,
    failureReason: null,
    finishedAt: '2026-01-02T10:00:05Z',
    createdAt: '2026-01-02T10:00:00Z',
    ...changes,
  }
}

export const importIssue = (changes: Partial<ImportIssue> = {}): ImportIssue => {
  return { rowNumber: 2, kind: 'SKIPPED', reason: 'A reason', instrumentId: null, instrumentName: null, ...changes }
}

/**
 * Returns with and without dividends are the same unless a test gives the one without, and returns on money put in
 * the same as time-weighted ones unless a test gives them.
 */
export const performance = (changes: Partial<Performance> = {}): Performance => {
  const returnPct = changes.returnPct === undefined ? '5.40' : changes.returnPct
  const priceReturnPct = changes.priceReturnPct === undefined ? returnPct : changes.priceReturnPct
  const putInReturnPct = changes.putInReturnPct === undefined ? returnPct : changes.putInReturnPct
  return {
    value: '1000.00',
    putIn: '100.00',
    earned: '50.00',
    returnPct,
    priceReturnPct,
    putInReturnPct,
    pricePutInReturnPct: changes.putInReturnPct === undefined ? priceReturnPct : putInReturnPct,
    investedDays: 200,
    dividends: '7.00',
    taxes: '1.50',
    ...changes,
  }
}

export const holding = (changes: Partial<Holding> = {}): Holding => {
  return {
    instrumentId: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    quantity: '12.5',
    performance: performance(),
    heldProfit: '40.00',
    heldReturnPct: '4.20',
    price: '80.00',
    priceCurrency: 'PLN',
    priceDate: '2026-03-05',
    priceSource: 'MARKET',
    averagePrice: '60.00',
    trend: ['900.00', '1000.00'],
    ...changes,
  }
}

export const portfolioAccount = (changes: Partial<PortfolioAccount> = {}): PortfolioAccount => {
  return {
    accountId: 'a1',
    performance: performance(),
    paidInThisYear: '0.00',
    cash: '0.00',
    importing: false,
    missingOlderTransactions: false,
    trend: ['900.00', '1000.00'],
    holdings: [holding()],
    ...changes,
  }
}

export const instrument = (changes: Partial<Instrument> = {}): Instrument => {
  return {
    id: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    isin: null,
    type: 'STOCK',
    country: 'PL',
    logoUrl: null,
    confirmed: true,
    onOki: false,
    okiTaxFree: null,
    possibleDuplicates: [],
    keptSeparate: [],
    merged: [],
    ...changes,
  }
}

export const transaction = (changes: Partial<Transaction> = {}): Transaction => {
  return {
    id: 't1',
    accountId: 'a1',
    type: 'BUY',
    date: '2026-03-02',
    quantity: '10',
    price: '50',
    priceCurrency: 'PLN',
    amount: '501.00',
    currency: 'PLN',
    convertedAmount: '501.00',
    exchangeRate: null,
    fee: '1.00',
    tax: null,
    taxCurrency: null,
    priceChangePct: '60.00',
    importId: 'i1',
    saleProfit: null,
    ...changes,
  }
}

export const accountTransaction = (changes: Partial<AccountTransaction> = {}): AccountTransaction => {
  const { id, accountId, type, date, quantity, price, priceCurrency, amount, currency, convertedAmount } = transaction()
  return {
    ...{ id, accountId, type, date, quantity, price, priceCurrency, amount, currency, convertedAmount },
    instrumentId: 'n1',
    instrumentName: 'Some Company',
    ticker: 'SOME',
    ...changes,
  }
}

type PositionChanges = Partial<Omit<InstrumentPosition, 'position'>> & {
  position?: Partial<InstrumentPosition['position']>
}

export const instrumentPosition = ({ position, ...changes }: PositionChanges = {}): InstrumentPosition => {
  return {
    instrumentId: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    type: 'STOCK',
    confirmed: true,
    importing: false,
    heldByAccountIds: ['a1'],
    price: '80',
    priceCurrency: 'PLN',
    priceDate: '2026-03-05',
    priceSource: 'MARKET',
    priceChangePct: '60.00',
    days: [],
    performance: performance(),
    position: {
      quantity: '10',
      value: '800.00',
      cost: '501.00',
      profit: '299.00',
      profitPct: '59.68',
      realisedProfit: '0.00',
      dividends: '0.00',
      realised: '0.00',
      totalProfit: '299.00',
      taxThisYear: '0.00',
      taxIfSold: '56.81',
      averagePrice: '50',
      price: '80',
      sharePct: '12.50',
      soldWithoutPurchase: '0',
      ...position,
    },
    transactions: [transaction()],
    bond: null,
    ...changes,
  }
}

export const bondPurchase = (changes: Partial<BondPurchase> = {}): BondPurchase => ({
  id: 'b1',
  instrumentId: 'n1',
  series: 'EDO1236',
  boughtOn: '2026-12-02',
  maturesOn: '2036-12-02',
  quantity: 10,
  held: 10,
  ratePct: '5.35',
  value: '1003.80',
  ...changes,
})

/** A house worth what the user typed in */
export const property = (changes: Partial<Property> = {}): Property => ({
  id: 'p1',
  type: 'HOUSE',
  name: 'Our house',
  place: null,
  area: null,
  sharePct: '100',
  soldOn: null,
  estimated: false,
  canBeEstimated: false,
  checkedOn: null,
  value: '700000.00',
  estimate: null,
  values: [{ date: '2026-12-01', value: '700000.00', source: 'OWN' }],
  ...changes,
})

/** A flat TrackIt estimated from sales nearby */
export const estimatedFlat = (changes: Partial<Property> = {}): Property =>
  property({
    type: 'FLAT',
    name: 'My flat',
    place: { address: 'Zmyślona 1, 00-001 Miasto', north: '486993.22', east: '637005.05' },
    area: '48.5',
    estimated: true,
    canBeEstimated: true,
    checkedOn: '2026-12-20',
    value: '512000.00',
    estimate: { date: '2026-12-20', value: '512000.00', low: '430000.00', high: '610000.00', sales: 40, distance: 450, newestSale: '2026-11-24' },
    values: [{ date: '2026-12-20', value: '512000.00', source: 'ESTIMATE' }],
    ...changes,
  })

const addUp = (accounts: PortfolioAccount[]) => {
  const values = accounts.map((each) => each.performance.value)
  return values.includes(null) ? null : values.reduce((sum, value) => sum + Number(value), 0).toFixed(2)
}

const portfolio = (accountIds: string[]): Portfolio => {
  const accounts = backend.accounts
    .filter(({ id }) => accountIds.length === 0 || accountIds.includes(id))
    .map(
      ({ id }) =>
        backend.portfolio.find(({ accountId }) => accountId === id) ??
        portfolioAccount({ accountId: id, performance: performance({ value: '0.00' }), trend: [], holdings: [] }),
    )
  return {
    currency: 'PLN',
    from: '2025-12-31',
    to: '2026-03-05',
    performance: performance({ value: addUp(accounts) }),
    taxToPay: '120.00',
    oki: null,
    days: [],
    accounts,
    kinds: [],
    cash: '0.00',
    ...backend.together,
  }
}

const changeAccount = (id: unknown, changes: Partial<Account>) => {
  const found = backend.accounts.find((each) => each.id === id)
  if (!found) return HttpResponse.json({ error: 'Account not found' }, { status: 404 })
  Object.assign(found, changes)
  return HttpResponse.json(found)
}

const changeProperty = (id: unknown, changes: Partial<Property>) => {
  backend.properties = backend.properties.map((each) => (each.id === id ? { ...each, ...changes } : each))
  return new HttpResponse(null, { status: 204 })
}

const find = (id: unknown) => backend.imports.find((each) => each.id === id)
const missing = () => HttpResponse.json({ error: 'Import Batch Not Found' }, { status: 404 })

export const server = setupServer(
  http.get(`${api}/investment-accounts`, () => HttpResponse.json(backend.accounts)),
  http.post(`${api}/investment-accounts`, async ({ request }) => {
    const { displayName, ...rest } = (await request.json()) as NewAccount
    const created = account({ ...(rest as Partial<Account>), id: 'a9', displayName: displayName ?? '' })
    backend.accounts.push(created)
    return HttpResponse.json(created, { status: 201 })
  }),
  http.patch(`${api}/investment-accounts/:id`, async ({ params, request }) => {
    const { displayName } = (await request.json()) as { displayName: string }
    return changeAccount(params.id, { displayName })
  }),
  http.post(`${api}/investment-accounts/:id/close`, ({ params }) =>
    changeAccount(params.id, { active: false, closedOn: '2026-03-05' }),
  ),
  http.delete(`${api}/investment-accounts/:id`, ({ params }) => {
    if (!backend.accounts.some(({ id }) => id === params.id)) return HttpResponse.json({ error: 'Account not found' }, { status: 404 })
    backend.accounts = backend.accounts.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${api}/investment-accounts/:id/reopen`, ({ params }) =>
    changeAccount(params.id, { active: true, closedOn: null }),
  ),
  http.get(`${api}/portfolio`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const accountIds = query.getAll('accountIds').flatMap((ids) => ids.split(','))
    backend.portfolioRequests.push({
      accountIds,
      from: query.get('from'),
      to: query.get('to'),
      kind: query.get('kind'),
      currency: query.get('currency'),
    })
    return HttpResponse.json({ ...portfolio(accountIds), currency: query.get('currency') ?? 'PLN' })
  }),
  http.get(`${api}/portfolio/instruments/:id`, ({ params, request }) => {
    const found = backend.positions.find(({ instrumentId }) => instrumentId === params.id)
    if (!found) return HttpResponse.json({ error: 'Instrument Not Found' }, { status: 404 })
    const accountIds = new URL(request.url).searchParams.getAll('accountIds').flatMap((ids) => ids.split(','))
    const transactions = found.transactions.filter(
      ({ accountId }) => accountIds.length === 0 || accountIds.includes(accountId),
    )
    return HttpResponse.json({ ...found, transactions })
  }),
  http.get(`${api}/portfolio/income`, ({ request }) => {
    const query = new URL(request.url).searchParams
    backend.incomeRequests.push({ accountIds: query.getAll('accountIds').flatMap((ids) => ids.split(',')), year: query.get('year') })
    const year = Number(query.get('year'))
    return HttpResponse.json({
      currency: query.get('currency') ?? 'PLN',
      year,
      firstYear: year,
      dividends: '0.00',
      interest: '0.00',
      saleProfit: '0.00',
      costs: '0.00',
      months: Array.from({ length: 12 }, (_, month) => ({ month: `${year}-${String(month + 1).padStart(2, '0')}`, dividends: '0.00' })),
      payers: [],
      tax: null,
      ...backend.income,
    } satisfies Income)
  }),
  http.get(`${api}/portfolio/transactions`, ({ request }) => {
    const accountIds = new URL(request.url).searchParams.getAll('accountIds').flatMap((ids) => ids.split(','))
    return HttpResponse.json(
      backend.transactions.filter(({ accountId }) => accountIds.length === 0 || accountIds.includes(accountId)),
    )
  }),
  http.get(`${api}/bonds/offer`, () => HttpResponse.json(backend.bondOffer)),
  http.get(`${api}/bonds`, () => HttpResponse.json(backend.bonds)),
  http.post(`${api}/bonds`, async ({ request }) => {
    const sent = (await request.json()) as NewBonds
    backend.bondRequests.push(sent)
    backend.bonds.unshift(bondPurchase({ id: 'new', series: sent.series, boughtOn: sent.boughtOn, quantity: sent.quantity, held: sent.quantity }))
    return new HttpResponse(null, { status: 201 })
  }),
  http.post(`${api}/bonds/:id/redemptions`, async ({ request }) => {
    backend.bondRequests.push(await request.json())
    return new HttpResponse(null, { status: 204 })
  }),
  http.delete(`${api}/bonds/:id`, ({ params }) => {
    backend.bonds = backend.bonds.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${api}/properties`, () => HttpResponse.json(backend.properties)),
  http.get(`${api}/properties/days`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const value = backend.properties.reduce((sum, each) => sum + Number(each.value), 0).toFixed(2)
    const ends = [query.get('from')!, query.get('to')!].map((date) => ({ date, value, putIn: value }))
    return HttpResponse.json({ currency: query.get('currency'), days: backend.assetDays.length ? backend.assetDays : ends })
  }),
  http.get(`${api}/properties/towns`, ({ request }) => {
    const name = new URL(request.url).searchParams.get('name')!.toLowerCase()
    return HttpResponse.json(backend.towns.filter((town) => town.name.toLowerCase().startsWith(name)))
  }),
  http.get(`${api}/properties/towns/:id/streets`, () => HttpResponse.json(backend.streets)),
  http.post(`${api}/properties/house-numbers`, async ({ request }) => {
    backend.propertyRequests.push({ path: 'house-numbers', body: await request.json() })
    return HttpResponse.json(backend.houseNumbers)
  }),
  http.post(`${api}/properties`, async ({ request }) => {
    const sent = (await request.json()) as NewProperty
    backend.propertyRequests.push({ path: '', body: sent })
    backend.properties.push(
      property({
        id: 'p9',
        type: sent.type,
        name: sent.name,
        ...(sent.value === undefined && { estimated: true, canBeEstimated: true, place: sent.place as Place, value: null, values: [] }),
      }),
    )
    return HttpResponse.json({ id: 'p9' }, { status: 201 })
  }),
  http.put(`${api}/properties/:id`, async ({ params, request }) => {
    const sent = (await request.json()) as Partial<Property>
    backend.propertyRequests.push({ path: String(params.id), body: sent })
    return changeProperty(params.id, { name: sent.name, soldOn: sent.soldOn ?? null })
  }),
  http.delete(`${api}/properties/:id`, ({ params }) => {
    backend.properties = backend.properties.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${api}/properties/:id/estimate`, ({ params }) => {
    backend.propertyRequests.push({ path: `${String(params.id)}/estimate` })
    return backend.estimate
      ? changeProperty(params.id, backend.estimate)
      : HttpResponse.json({ detail: "The register of prices isn't answering. Try again in a moment." }, { status: 502 })
  }),
  http.post(`${api}/properties/:id/values`, async ({ params, request }) => {
    const body = (await request.json()) as { date: string; value: number }
    backend.propertyRequests.push({ path: `${String(params.id)}/values`, body })
    const value = body.value.toFixed(2)
    const { values } = backend.properties.find(({ id }) => id === params.id)!
    return changeProperty(params.id, { value, estimated: false, values: [{ date: body.date, value, source: 'OWN' }, ...values] })
  }),
  http.delete(`${api}/properties/:id/values/:date`, ({ params }) => {
    const { values } = backend.properties.find(({ id }) => id === params.id)!
    return changeProperty(params.id, { values: values.filter(({ date }) => date !== params.date) })
  }),
  http.get(`${api}/instruments/:id/prices`, ({ params }) =>
    HttpResponse.json({
      instrumentId: params.id,
      name: 'Novo Nordisk',
      ticker: 'NVO',
      currency: 'USD',
      days: (backend.prices[String(params.id)] ?? []).map(([date, price]) => ({ date, price })),
    }),
  ),
  http.get(`${api}/user-instruments`, () => HttpResponse.json(backend.instruments)),
  http.put(`${api}/user-instruments/:id`, async ({ params, request }) => {
    const found = backend.instruments.find(({ id }) => id === params.id)!
    Object.assign(found, { country: null }, await request.json(), { confirmed: true })
    return HttpResponse.json(found)
  }),
  http.post(`${api}/user-instruments/:id/merge`, async ({ params, request }) => {
    const { intoInstrumentId } = (await request.json()) as { intoInstrumentId: string }
    const from = String(params.id)
    backend.merges.push({ from, into: intoInstrumentId })
    const { name, ticker, isin } = backend.instruments.find(({ id }) => id === from)!
    backend.instruments = backend.instruments
      .filter(({ id }) => id !== from)
      .map((each) => ({
        ...each,
        possibleDuplicates: each.possibleDuplicates.filter(({ id }) => id !== from),
        keptSeparate: each.keptSeparate.filter(({ id }) => id !== from),
        merged: each.id === intoInstrumentId ? [{ id: from, name, ticker, isin }] : each.merged,
      }))
    return new HttpResponse(null, { status: 204 })
  }),
  http.delete(`${api}/user-instruments/:id/merge`, ({ params }) => {
    backend.merges = backend.merges.filter(({ from }) => from !== params.id)
    for (const each of backend.instruments) each.merged = each.merged.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${api}/import/preview`, async ({ request }) => {
    await keepMatch('preview', request)
    return HttpResponse.json(backend.importPreview)
  }),
  http.post(`${api}/import`, async ({ request }) => {
    const query = new URL(request.url).searchParams
    if (query.get('brokerFormat') === 'OTHER') await keepMatch('import', request)
    backend.uploads.push({ accountId: query.get('accountId'), format: query.get('brokerFormat') })
    const started = finishedImport({ accountId: query.get('accountId') ?? '' })
    backend.imports.push(started)
    return HttpResponse.json({ ...started, status: 'PENDING', newCount: null }, { status: 202 })
  }),
  http.get(`${api}/import-batches`, () => HttpResponse.json(backend.imports)),
  http.get(`${api}/import-batches/:id`, ({ params }) => {
    const found = find(params.id)
    return found ? HttpResponse.json(found) : missing()
  }),
  http.get(`${api}/import-batches/:id/issues`, () => HttpResponse.json(backend.issues)),
  http.patch(`${api}/import-batches/:id/cancel`, ({ params }) => {
    const found = find(params.id)
    if (!found) return missing()
    found.status = 'CANCELLED'
    return HttpResponse.json(found)
  }),
  http.get(`${bankingApi}/bank-accounts`, () => HttpResponse.json(backend.bankAccounts)),
  http.get(`${bankingApi}/bank-accounts/:id/daily-balances`, ({ params }) =>
    HttpResponse.json(
      (backend.dailyBalances[String(params.id)] ?? []).map((day) => ({ ...day, currency: 'PLN' })),
    ),
  ),
  http.get(`${bankingApi}/categories`, () => HttpResponse.json([...categories, ...backend.ownCategories])),
  // Every account is in PLN here, so the amounts need no converting
  http.get(`${bankingApi}/bank-summary`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const accountIds = query.getAll('accountIds').flatMap((ids) => ids.split(','))
    backend.summaryRequests.push({
      accountIds,
      from: query.get('from') ?? '',
      to: query.get('to') ?? '',
      currency: query.get('currency') ?? '',
    })
    const chosen = backend.bankAccounts.filter(({ id }) => accountIds.length === 0 || accountIds.includes(id))
    const flows = new Map<string, { month: string; categoryId: string | null; kind: string; direction: string; amount: number; count: number }>()
    // Money back lowers spending, and with an expense it pays back it goes to that one's month and category
    for (const transaction of backend.bankTransactions) {
      const counted = backend.bankTransactions.find(({ id }) => id === transaction.repays?.id) ?? transaction
      if (!matches(counted, query)) continue
      const { kind, direction } = transaction
      const month = counted.bookingDate.slice(0, 7)
      const key = [month, counted.categoryId, kind, direction].join('|')
      const flow = flows.get(key) ?? { month, categoryId: counted.categoryId, kind, direction, amount: 0, count: 0 }
      const sign = kind === 'SPENDING' && direction === 'INBOUND' ? -1 : 1
      flows.set(key, { ...flow, amount: flow.amount + sign * Number(transaction.amount), count: flow.count + (transaction.repays ? 0 : 1) })
    }
    // It never lowers a category below nothing spent: the rest is income
    for (const [key, back] of flows) {
      if (back.kind !== 'SPENDING' || back.direction !== 'INBOUND') continue
      const spent = flows.get([back.month, back.categoryId, 'SPENDING', 'OUTBOUND'].join('|'))
      const rest = -(back.amount + (spent?.amount ?? 0))
      if (rest <= 0) continue
      flows.set([back.month, back.categoryId, 'INCOME', 'INBOUND'].join('|'), {
        ...back, kind: 'INCOME', amount: rest, count: spent ? 0 : back.count,
      })
      if (spent) flows.set(key, { ...back, amount: -spent.amount })
      else flows.delete(key)
    }
    return HttpResponse.json({
      currency: query.get('currency'),
      from: query.get('from'),
      to: query.get('to'),
      balance: null,
      accounts: chosen.map(({ id, currentBalance }) => ({ accountId: id, balance: currentBalance })),
      flows: [...flows.values()].map((flow) => ({ ...flow, amount: flow.amount.toFixed(2) })),
      firstDate: backend.bankTransactions.map(({ bookingDate }) => bookingDate).toSorted()[0] ?? null,
    })
  }),
  http.get(`${bankingApi}/bank-summary/days`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const days = new Map<string, number>()
    for (const transaction of backend.bankTransactions) {
      if (transaction.kind !== 'SPENDING' || !matches(transaction, query)) continue
      const sign = transaction.direction === 'INBOUND' ? -1 : 1
      days.set(transaction.bookingDate, (days.get(transaction.bookingDate) ?? 0) + sign * Number(transaction.amount))
    }
    return HttpResponse.json({
      currency: query.get('currency'),
      days: [...days].toSorted(([a], [b]) => a.localeCompare(b)).map(([date, spent]) => ({ date, spent: spent.toFixed(2) })),
    })
  }),
  http.get(`${bankingApi}/transaction-rules`, () => HttpResponse.json(backend.rules)),
  http.post(`${bankingApi}/transaction-rules`, async ({ request }) => {
    backend.ruleChanges.push({ action: 'POST', body: await request.json() })
    return new HttpResponse(null, { status: 201 })
  }),
  http.post(`${bankingApi}/transaction-rules/preview`, async ({ request }) => {
    const { matchPattern, categoryId } = (await request.json()) as { matchPattern: string; categoryId: string }
    const fits = backend.bankTransactions.filter(({ payee }) => payee?.toLowerCase().includes(matchPattern.toLowerCase()))
    const already = fits.filter((transaction) => transaction.categoryId === categoryId).length
    const kept = fits.filter(({ categorizationStatus }) => categorizationStatus === 'MANUAL').length
    return HttpResponse.json({ fits: fits.length, already, kept, changes: fits.length - already - kept, newest: fits.slice(0, 3) })
  }),
  http.patch(`${bankingApi}/transaction-rules/:id`, async ({ params, request }) => {
    backend.ruleChanges.push({ action: `PATCH ${String(params.id)}`, body: await request.json() })
    return new HttpResponse(null, { status: 204 })
  }),
  http.delete(`${bankingApi}/transaction-rules/:id`, ({ params }) => {
    backend.ruleChanges.push({ action: `DELETE ${String(params.id)}` })
    backend.rules = backend.rules.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  // Every account keeps today's balance on every day asked for
  http.get(`${bankingApi}/bank-balances`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const counted = backend.bankAccounts.filter(({ currentBalance }) => currentBalance !== null)
    const total =
      counted.reduce((sum, { currentBalance }) => sum + Number(currentBalance), 0) +
      backend.deposits.reduce((sum, { amount }) => sum + Number(amount), 0)
    const days: { date: string; balance: string }[] = []
    for (let day = query.get('from')!; day <= query.get('to')!; ) {
      days.push({ date: day, balance: total.toFixed(2) })
      const next = new Date(`${day}T00:00:00Z`)
      next.setUTCDate(next.getUTCDate() + 1)
      day = next.toISOString().slice(0, 10)
    }
    return HttpResponse.json({
      currency: query.get('currency'),
      days,
      accounts: backend.bankAccounts.map(({ id, currentBalance }) => ({
        accountId: id,
        balance: currentBalance,
        counted: currentBalance !== null,
      })),
      deposits: backend.deposits,
    })
  }),
  http.post(`${bankingApi}/categories`, async ({ request }) => {
    const body = (await request.json()) as { name: string; type: string }
    const made: Category = { ...categories[0]!, id: `own-${backend.ownCategories.length + 1}`, userId: 'user-1', name: body.name, type: body.type, code: null, system: false }
    backend.ownCategories.push(made)
    return HttpResponse.json(made, { status: 201 })
  }),
  http.patch(`${bankingApi}/categories/:id`, async ({ params, request }) => {
    const { name } = (await request.json()) as { name: string }
    const found = backend.ownCategories.find(({ id }) => id === params.id)
    if (found) found.name = name
    return HttpResponse.json(found)
  }),
  http.delete(`${bankingApi}/categories/:id`, ({ params }) => {
    backend.ownCategories = backend.ownCategories.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/other-accounts`, () => HttpResponse.json(backend.otherAccounts)),
  http.post(`${bankingApi}/other-accounts/answers`, async ({ request }) => {
    const answer = (await request.json()) as { number: string }
    backend.otherAccountAnswers.push(answer)
    backend.otherAccounts = backend.otherAccounts.filter(({ number }) => number !== answer.number)
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/budget`, ({ request }) => {
    backend.budgetDays.push(new URL(request.url).searchParams.get('on'))
    return HttpResponse.json(backend.budget ?? emptyBudget)
  }),
  http.put(`${bankingApi}/budget`, async ({ request }) => {
    backend.budgetChanges.push(await request.json())
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/household/budget`, () => HttpResponse.json(backend.householdBudget ?? { ...emptyBudget, from: null, to: null })),
  http.put(`${socialApi}/household/budget`, async ({ request }) => {
    backend.budgetChanges.push(await request.json())
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/goals`, () => HttpResponse.json(backend.goals)),
  http.post(`${bankingApi}/goals`, async ({ request }) => {
    backend.goalChanges.push({ action: 'POST', body: await request.json() })
    return new HttpResponse(null, { status: 201 })
  }),
  http.put(`${bankingApi}/goals/:id`, async ({ request, params }) => {
    backend.goalChanges.push({ action: `PUT ${String(params.id)}`, body: await request.json() })
    return new HttpResponse(null, { status: 204 })
  }),
  http.delete(`${bankingApi}/goals/:id`, ({ params }) => {
    backend.goals = backend.goals.filter(({ id }) => id !== params.id)
    backend.goalChanges.push({ action: `DELETE ${String(params.id)}` })
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/recurring-payments`, ({ request }) => {
    const isHidden = ({ payee, currency }: RecurringPayment) =>
      backend.notRecurring.some((hidden) => hidden.payee === payee.toLowerCase() && hidden.currency === currency)
    const payments = backend.recurring.filter((payment) => !isHidden(payment))
    const paid = payments.filter(({ active }) => active)
    return HttpResponse.json({
      currency: new URL(request.url).searchParams.get('currency') ?? 'PLN',
      perYear: paid.some(({ perYear }) => perYear === null)
        ? null
        : paid.reduce((sum, { perYear }) => sum + Number(perYear), 0).toFixed(2),
      payments,
      hidden: backend.notRecurring,
    } satisfies RecurringPayments)
  }),
  http.post(`${bankingApi}/recurring-payments/answers`, async ({ request }) => {
    const answer = (await request.json()) as { payee: string; currency: string; recurring: boolean }
    const payee = answer.payee.toLowerCase()
    backend.notRecurring = backend.notRecurring.filter((hidden) => hidden.payee !== payee || hidden.currency !== answer.currency)
    if (!answer.recurring) backend.notRecurring.push({ payee, currency: answer.currency })
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/transactions/uncategorised-groups`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const left = backend.bankTransactions
      .filter((transaction) => matches(transaction, query) && transaction.categoryId === null)
      .toSorted((a, b) => b.bookingDate.localeCompare(a.bookingDate))
    const groups = new Map<string, BankTransaction[]>()
    for (const transaction of left) groups.set(sortedWith(transaction), [...(groups.get(sortedWith(transaction)) ?? []), transaction])
    return HttpResponse.json({
      transactionCount: left.length,
      groups: [...groups.values()]
        .toSorted((a, b) => b.length - a.length)
        .map((group) => ({ payee: group[0]!.payee, count: group.length, latest: group.slice(0, 3) })),
    })
  }),
  http.get(`${bankingApi}/transactions/shared-expenses`, () => HttpResponse.json(backend.sharedExpenses)),
  http.get(`${bankingApi}/transactions/:id/repayments`, ({ params, request }) => {
    const expense = backend.bankTransactions.find(({ id }) => id === params.id)!
    const payments = backend.bankTransactions
      .filter(({ direction, repays, categoryCode }) => direction === 'INBOUND' && (!repays || repays.id === expense.id) && categoryCode !== 'SALARY')
      .map(({ id, payee, description, bookingDate, amount, currency, repays }) => ({
        id, payee, description, bookingDate, amount, currency, worth: amount, chosen: Boolean(repays), suggested: backend.suggestedPayments.includes(id),
      }))
      .toSorted((a, b) => Number(b.chosen) - Number(a.chosen) || Number(b.worth) - Number(a.worth))
    return HttpResponse.json({ currency: new URL(request.url).searchParams.get('currency'), cost: expense.amount, payments })
  }),
  http.put(`${bankingApi}/transactions/:id/repayments`, async ({ params, request }) => {
    const { transactionIds } = (await request.json()) as { transactionIds: string[] }
    const expense = backend.bankTransactions.find(({ id }) => id === params.id)!
    backend.sharedExpenses = backend.sharedExpenses.filter(({ id }) => id !== expense.id)
    backend.suggestedPayments = []
    let sum = 0
    for (const each of backend.bankTransactions) {
      if (transactionIds.includes(each.id)) {
        each.repays = { id: expense.id, title: expense.payee, bookingDate: expense.bookingDate }
        each.kind = 'SPENDING'
        sum += Number(each.amount)
      } else if (each.repays?.id === expense.id) {
        each.repays = null
        each.kind = kindOf(each.categoryCode, each.direction)
      }
    }
    expense.paidBack = sum ? [{ currency: 'PLN', amount: sum.toFixed(2) }] : []
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/transactions/:id`, ({ params }) => {
    const found = backend.bankTransactions.find(({ id }) => id === params.id)
    return found ? HttpResponse.json(found) : HttpResponse.json({ status: 404, detail: 'Transaction not found' }, { status: 404 })
  }),
  http.patch(`${bankingApi}/transactions/:id`, async ({ params, request }) => {
    const body = (await request.json()) as {
      categoryId?: string
      notes?: string
      rememberForMerchant?: boolean
      personal?: boolean
    }
    backend.transactionChanges.push({ id: String(params.id), body })
    const found = backend.bankTransactions.find(({ id }) => id === params.id)
    if (!found) return HttpResponse.json({ status: 404, detail: 'Transaction not found' }, { status: 404 })
    if (body.personal !== undefined) found.personal = body.personal
    const category = [...categories, ...backend.ownCategories].find(({ id }) => id === body.categoryId)
    if (category) {
      // Remembering it sorts the others like it, as the backend's rule would
      const sorted = body.rememberForMerchant
        ? backend.bankTransactions.filter((other) => other.categoryId === null && sortedWith(other) === sortedWith(found))
        : []
      for (const transaction of [...sorted, found]) {
        Object.assign(transaction, {
          categoryId: category.id,
          categoryName: category.name,
          categoryCode: category.code,
          kind: kindOf(category.code, transaction.direction),
          categorizationStatus: transaction === found ? 'MANUAL' : 'AUTO',
        })
      }
    }
    if (body.notes !== undefined) found.notes = body.notes || null
    return HttpResponse.json(found)
  }),
  http.post(`${bankingApi}/bank-accounts/:id/close`, ({ params }) => {
    backend.accountActions.push(`close ${String(params.id)}`)
    const found = backend.bankAccounts.find(({ id }) => id === params.id)
    if (found) Object.assign(found, { active: false, closedOn: '2026-12-19' })
    return HttpResponse.json(found)
  }),
  http.post(`${bankingApi}/bank-accounts/:id/reopen`, ({ params }) => {
    backend.accountActions.push(`reopen ${String(params.id)}`)
    const found = backend.bankAccounts.find(({ id }) => id === params.id)
    if (found) Object.assign(found, { active: true, closedOn: null })
    return HttpResponse.json(found)
  }),
  http.delete(`${bankingApi}/bank-accounts/:id`, ({ params }) => {
    backend.accountActions.push(`delete ${String(params.id)}`)
    backend.bankAccounts = backend.bankAccounts.filter(({ id }) => id !== params.id)
    backend.bankTransactions = backend.bankTransactions.filter(({ accountId }) => accountId !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${bankingApi}/transactions`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const page = Number(query.get('page') ?? 0)
    const size = Number(query.get('size') ?? 50)
    const all = backend.bankTransactions
      .filter((transaction) => matches(transaction, query))
      .toSorted((a, b) => b.bookingDate.localeCompare(a.bookingDate))
    const content = all.slice(page * size, (page + 1) * size)
    const totalPages = Math.ceil(all.length / size)
    return HttpResponse.json({
      content,
      page,
      size,
      totalElements: all.length,
      totalPages,
      last: page + 1 >= totalPages,
    })
  }),
  http.post(`${bankingApi}/bank-imports`, ({ request }) => {
    const choice = new URL(request.url).search
    backend.statementUploads.push(choice)
    if (backend.whichAccount.length > 0 && !choice) {
      return HttpResponse.json({ imports: [], whichAccount: backend.whichAccount, unknownBank: false })
    }
    if (backend.unknownBank) return HttpResponse.json({ imports: [], whichAccount: [], unknownBank: true })
    return backend.statementResult
      ? HttpResponse.json({ imports: [backend.statementResult].flat(), whichAccount: [], unknownBank: false })
      : HttpResponse.json({ status: 400, title: 'Bad Request', detail: 'The file is empty' }, { status: 400 })
  }),
  http.post(`${bankingApi}/bank-imports/preview`, async ({ request }) => {
    await keepMatch('bank preview', request)
    return HttpResponse.json(backend.statementPreview)
  }),
  http.post(`${bankingApi}/bank-imports/matched`, async ({ request }) => {
    await keepMatch('bank import', request)
    return HttpResponse.json(backend.statementResult)
  }),
  http.get(`${bankingApi}/bank-imports/:id/issues`, () => HttpResponse.json(backend.statementIssues)),
  http.get(`${bankingApi}/bank-connections/banks`, () => HttpResponse.json(backend.banks)),
  http.get(`${bankingApi}/bank-connections`, () => HttpResponse.json(backend.connections)),
  http.post(`${bankingApi}/bank-connections`, async ({ request }) => {
    backend.connectionRequests.push({ path: 'connect', body: await request.json() })
    return HttpResponse.json({ connectionId: 'conn-1', url: 'https://bank.example/login' })
  }),
  http.post(`${bankingApi}/bank-connections/finish`, async ({ request }) => {
    const body = (await request.json()) as { code: string | null }
    backend.connectionRequests.push({ path: 'finish', body })
    if (!body.code) {
      return HttpResponse.json(
        { status: 400, detail: "The bank didn't give access, so nothing was connected" },
        { status: 400 },
      )
    }
    const connected = bankConnection()
    backend.connections = [connected]
    return HttpResponse.json(connected)
  }),
  http.post(`${bankingApi}/bank-connections/:id/sync`, ({ params }) => {
    backend.connectionRequests.push({ path: `sync ${String(params.id)}` })
    const found = backend.connections.find(({ id }) => id === params.id)
    if (found) found.lastSyncedAt = '2026-12-19T18:00:00'
    return HttpResponse.json(found)
  }),
  http.delete(`${bankingApi}/bank-connections/:id`, ({ params }) => {
    backend.connectionRequests.push({ path: `disconnect ${String(params.id)}` })
    const found = backend.connections.find(({ id }) => id === params.id)
    if (found) found.status = 'REVOKED'
    return new HttpResponse(null, { status: 204 })
  }),
  http.patch(`${bankingApi}/bank-accounts/:id`, async ({ params, request }) => {
    const { displayName } = (await request.json()) as { displayName: string }
    backend.renames.push({ id: String(params.id), displayName })
    const found = backend.bankAccounts.find(({ id }) => id === params.id)
    if (!found) return HttpResponse.json({ status: 404, detail: 'Account not found' }, { status: 404 })
    found.displayName = displayName || found.name
    return HttpResponse.json(found)
  }),
  http.get(`${socialApi}/my-data`, () =>
    backend.myDataRefused
      ? HttpResponse.json(backend.myDataRefused, { status: backend.myDataRefused.status })
      : new HttpResponse('a zip file', { headers: { 'Content-Type': 'application/zip' } }),
  ),
  http.delete(`${socialApi}/my-data`, () => {
    if (backend.myDataRefused) return HttpResponse.json(backend.myDataRefused, { status: backend.myDataRefused.status })
    backend.deletedEverything += 1
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/profile`, () =>
    backend.profile
      ? HttpResponse.json(withCounts(backend.profile))
      : HttpResponse.json({ status: 404, detail: 'You have no profile yet' }, { status: 404 }),
  ),
  http.put(`${socialApi}/profile`, async ({ request }) => {
    const change = (await request.json()) as ProfileChange
    const handle = (change.handle ?? '').trim().replace(/^@/, '').toLowerCase()
    if (backend.takenHandles.includes(handle)) {
      return HttpResponse.json({ status: 400, detail: 'That handle is already taken' }, { status: 400 })
    }
    backend.profile = {
      ...(backend.profile ?? profile()),
      handle,
      displayName: (change.displayName ?? '').trim(),
      bio: change.bio?.trim() || null,
    }
    return HttpResponse.json(withCounts(backend.profile))
  }),
  http.patch(`${socialApi}/profile/sharing`, async ({ request }) => {
    const change = (await request.json()) as Partial<Sharing>
    backend.sharingChanges.push(change)
    if (!backend.profile) return HttpResponse.json({ status: 404, detail: 'You have no profile yet' }, { status: 404 })
    backend.profile = { ...backend.profile, sharing: { ...backend.profile.sharing, ...change } }
    return HttpResponse.json(withCounts(backend.profile))
  }),
  http.put(`${socialApi}/profile/accounts/:accountId`, async ({ params, request }) => {
    const { publicName } = (await request.json()) as { publicName: string | null }
    if (!backend.profile) return HttpResponse.json({ status: 404, detail: 'You have no profile yet' }, { status: 404 })
    const accountId = String(params.accountId)
    const others = backend.profile.accounts.filter((each) => each.accountId !== accountId)
    const known = backend.profile.accounts.some((each) => each.accountId === accountId)
    const changed = { accountId, publicName: publicName?.trim() || null }
    backend.profile = {
      ...backend.profile,
      accounts: known
        ? backend.profile.accounts.map((each) => (each.accountId === accountId ? changed : each))
        : [...others, changed],
    }
    return HttpResponse.json(withCounts(backend.profile))
  }),
  http.delete(`${socialApi}/profile/accounts/:accountId`, ({ params }) => {
    if (!backend.profile) return HttpResponse.json({ status: 404, detail: 'You have no profile yet' }, { status: 404 })
    backend.profile = {
      ...backend.profile,
      accounts: backend.profile.accounts.filter(({ accountId }) => accountId !== params.accountId),
    }
    return HttpResponse.json(withCounts(backend.profile))
  }),
  http.get(`${socialApi}/people`, ({ request }) => {
    const text = (new URL(request.url).searchParams.get('query') ?? '').trim().replace(/^@/, '').toLowerCase()
    if (text.length < 2) return HttpResponse.json([])
    return HttpResponse.json(
      backend.people.filter(
        ({ handle, displayName }) => handle.startsWith(text) || displayName.toLowerCase().includes(text),
      ),
    )
  }),
  // Before someone's handle, as in social-service
  http.get(`${socialApi}/people/suggestions`, () => HttpResponse.json(backend.suggestions)),
  http.get(`${socialApi}/people/:handle`, ({ params }) => {
    const found = backend.people.find(({ handle }) => handle === String(params.handle).toLowerCase())
    if (!found) return HttpResponse.json({ status: 404, detail: "That person can't be found" }, { status: 404 })
    return HttpResponse.json({
      person: found,
      followers: 0,
      following: 0,
      sharesWithYou: showsNumbers(found),
      ...backend.personCounts[found.handle],
    })
  }),
  http.get(`${socialApi}/people/:handle/numbers`, ({ params, request }) => {
    backend.numbersRequests.push(Object.fromEntries(new URL(request.url).searchParams))
    const found = backend.people.find(({ handle }) => handle === params.handle)
    if (!found || !showsNumbers(found)) {
      return HttpResponse.json({ status: 404, detail: 'Only their followers see their numbers' }, { status: 404 })
    }
    const numbers: PersonNumbers = {
      currency: 'PLN',
      from: '2025-12-31',
      to: '2026-12-20',
      sharing: { ...profile().sharing, savingsRate: false, performance: false, netWorthGrowth: false },
      savingsRate: null,
      amountSaved: null,
      netWorth: null,
      netWorthGrowth: null,
      performance: { returnPct: null, priceReturnPct: null, putInReturnPct: null, pricePutInReturnPct: null, investedDays: null },
      accounts: [],
      ...backend.personNumbers[found.handle],
    }
    return HttpResponse.json(numbers)
  }),
  http.get(`${socialApi}/feed`, () => HttpResponse.json({ posts: backend.posts, older: null })),
  http.get(`${socialApi}/people/:handle/posts`, ({ params }) =>
    HttpResponse.json({ posts: backend.posts.filter(({ author }) => author.handle === params.handle), older: null }),
  ),
  http.get(`${socialApi}/posts/:id`, ({ params }) => {
    const found = backend.posts.find(({ id }) => id === params.id)
    if (!found) return HttpResponse.json({ status: 404, detail: "That post can't be found" }, { status: 404 })
    return HttpResponse.json(found)
  }),
  http.get(`${socialApi}/posts/:id/comments`, ({ params }) =>
    HttpResponse.json(backend.comments[String(params.id)] ?? []),
  ),
  http.post(`${socialApi}/posts/:id/comments`, async ({ params, request }) => {
    const { body } = (await request.json()) as { body: string }
    if (!backend.profile) return noProfile()
    const { userId, handle, displayName } = backend.profile
    const made = comment({
      id: `comment-${Object.values(backend.comments).flat().length + 1}`,
      author: { userId, handle, displayName },
      mine: true,
      canDelete: true,
      body: body.trim(),
      writtenAt: new Date().toISOString(),
    })
    const id = String(params.id)
    backend.comments[id] = [...(backend.comments[id] ?? []), made]
    return HttpResponse.json(made)
  }),
  http.patch(`${socialApi}/comments/:id`, async ({ params, request }) => {
    const found = Object.values(backend.comments).flat().find(({ id, mine }) => id === params.id && mine)
    if (!found) return HttpResponse.json({ status: 404, detail: "That comment can't be found" }, { status: 404 })
    const { body } = (await request.json()) as { body: string }
    Object.assign(found, { body, editedAt: new Date().toISOString() })
    return HttpResponse.json(found)
  }),
  http.delete(`${socialApi}/comments/:id`, ({ params }) => {
    for (const [postId, comments] of Object.entries(backend.comments)) {
      backend.comments[postId] = comments.filter(({ id, canDelete }) => id !== params.id || !canDelete)
    }
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/offered-trades`, () =>
    HttpResponse.json(backend.offeredTrades.filter(({ tradeId }) => !backend.dismissedTrades.includes(tradeId))),
  ),
  http.post(`${socialApi}/offered-trades/dismiss`, async ({ request }) => {
    const { tradeIds } = (await request.json()) as { tradeIds: string[] }
    backend.dismissedTrades.push(...tradeIds)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${socialApi}/posts`, async ({ request }) => {
    const { tradeId, body } = (await request.json()) as { tradeId: string; body: string }
    const trade = backend.offeredTrades.find((each) => each.tradeId === tradeId)
    if (!trade || !backend.profile) {
      return HttpResponse.json({ status: 400, detail: "That trade can't be posted about anymore" }, { status: 400 })
    }
    const { userId, handle, displayName } = backend.profile
    const made = post({
      id: `post-${tradeId}`,
      author: { userId, handle, displayName },
      mine: true,
      side: trade.side,
      label: trade.side === 'SELL' ? 'REDUCED' : 'INCREASED',
      tradedOn: trade.date,
      instrumentId: trade.instrumentId,
      instrumentName: trade.instrumentName,
      ticker: trade.ticker,
      percentBefore: trade.percentBefore,
      percentAfter: trade.percentAfter,
      body: body.trim(),
      publishedAt: new Date().toISOString(),
    })
    backend.posts.unshift(made)
    backend.offeredTrades = backend.offeredTrades.filter((each) => each !== trade)
    return HttpResponse.json(made)
  }),
  http.patch(`${socialApi}/posts/:id`, async ({ params, request }) => {
    const found = backend.posts.find(({ id, mine }) => id === params.id && mine)
    if (!found) return HttpResponse.json({ status: 404, detail: "That post can't be found" }, { status: 404 })
    const { body } = (await request.json()) as { body: string }
    Object.assign(found, { body, editedAt: new Date().toISOString() })
    return HttpResponse.json(found)
  }),
  http.delete(`${socialApi}/posts/:id`, ({ params }) => {
    backend.posts = backend.posts.filter(({ id, mine }) => id !== params.id || !mine)
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/notifications`, ({ request }) => {
    const before = new URL(request.url).searchParams.get('before')
    const left = backend.notifications.filter(({ at }) => !before || at < before)
    // The person as they are now, as social-service reads them
    const shown = left.slice(0, 20).map((each) => ({
      ...each,
      person: backend.people.find(({ userId }) => userId === each.person.userId) ?? each.person,
    }))
    return HttpResponse.json({
      notifications: shown,
      seenUntil: backend.seenUntil,
      older: left.length > 20 ? shown.at(-1)!.at : null,
    })
  }),
  http.get(`${socialApi}/notifications/new`, () => {
    const seen = backend.seenUntil
    return HttpResponse.json({ count: backend.notifications.filter(({ at }) => !seen || at > seen).length })
  }),
  http.put(`${socialApi}/notifications/seen`, async ({ request }) => {
    backend.seenUntil = ((await request.json()) as { until: string }).until
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/followers`, () => HttpResponse.json(backend.people.filter(({ followsYou }) => followsYou))),
  http.get(`${socialApi}/following`, () =>
    HttpResponse.json(backend.people.filter(({ following }) => following !== 'NONE')),
  ),
  http.get(`${socialApi}/follow-requests`, () =>
    HttpResponse.json(backend.people.filter(({ requestedYou }) => requestedYou)),
  ),
  http.get(`${socialApi}/household`, () => {
    const partner = backend.people.find((each) => each.partner === 'PARTNER') ?? null
    return HttpResponse.json({
      partner,
      since: partner && '2026-12-21',
      invited: backend.people.find((each) => each.partner === 'INVITED') ?? null,
      invitations: backend.people.filter((each) => each.partner === 'INVITED_YOU'),
      sharing: backend.householdSharing,
    })
  }),
  http.put(`${socialApi}/household/:id/sharing`, async ({ request }) => {
    backend.householdSharing = (await request.json()) as HouseholdSharing
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${socialApi}/household/money`, () =>
    HttpResponse.json(backend.householdMoney ?? { currency: 'PLN', from: null, to: null, parts: [] }),
  ),
  http.get(`${socialApi}/household/costs`, () =>
    HttpResponse.json(
      backend.householdCosts ?? {
        currency: 'PLN',
        payers: [
          { owner: 'ME', sharing: false, spent: '0.00' },
          { owner: 'PARTNER', sharing: false, spent: '0.00' },
        ],
        categories: [],
      },
    ),
  ),
  http.get(`${socialApi}/household/costs/days`, () => HttpResponse.json({ currency: 'PLN', days: backend.householdDays })),
  http.get(`${socialApi}/household/payments`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const category = query.get('category')
    const found = backend.householdPayments.filter((each) => !category || (each.categoryCode ?? 'none') === category)
    const start = Number(query.get('page') ?? 0) * 20
    return HttpResponse.json({ payments: found.slice(start, start + 20), total: found.length })
  }),
  http.delete(`${socialApi}/household`, () =>
    changePerson('end', backend.people.find(({ partner }) => partner === 'PARTNER')?.userId, { partner: 'NONE' }),
  ),
  http.post(`${socialApi}/partner-invitations/:id`, async ({ params, request }) => {
    if (backend.people.some(({ partner }) => partner === 'INVITED')) {
      return HttpResponse.json({ status: 400, detail: 'Withdraw your other invitation first' }, { status: 400 })
    }
    backend.householdSharing = (await request.json()) as HouseholdSharing
    return changePerson('invite', params.id, { partner: 'INVITED' })
  }),
  http.post(`${socialApi}/partner-invitations/:id/accept`, async ({ params, request }) => {
    backend.householdSharing = (await request.json()) as HouseholdSharing
    return changePerson('accept partner', params.id, { partner: 'PARTNER' })
  }),
  http.delete(`${socialApi}/partner-invitations/:id`, ({ params }) =>
    changePerson('remove invitation', params.id, { partner: 'NONE' }),
  ),
  http.get(`${socialApi}/blocks`, () => HttpResponse.json(backend.blocked)),
  http.post(`${socialApi}/follows/:id`, ({ params }) =>
    backend.profile ? changePerson('follow', params.id, { following: 'REQUESTED' }) : noProfile(),
  ),
  http.delete(`${socialApi}/follows/:id`, ({ params }) => changePerson('unfollow', params.id, { following: 'NONE' })),
  http.post(`${socialApi}/follow-requests/:id/accept`, ({ params }) =>
    changePerson('accept', params.id, { requestedYou: false, followsYou: true }),
  ),
  http.delete(`${socialApi}/follow-requests/:id`, ({ params }) =>
    changePerson('decline', params.id, { requestedYou: false }),
  ),
  http.delete(`${socialApi}/followers/:id`, ({ params }) =>
    changePerson('remove', params.id, { followsYou: false }),
  ),
  http.put(`${socialApi}/blocks/:id`, ({ params }) => {
    if (!backend.profile) return noProfile()
    const answer = changePerson('block', params.id, { following: 'NONE', followsYou: false, requestedYou: false, partner: 'NONE' })
    backend.blocked.push(...backend.people.filter(({ userId }) => userId === params.id))
    backend.people = backend.people.filter(({ userId }) => userId !== params.id)
    return answer
  }),
  http.delete(`${socialApi}/blocks/:id`, ({ params }) => {
    const found = backend.blocked.find(({ userId }) => userId === params.id)
    if (found) {
      backend.personActions.push(`unblock ${found.handle}`)
      backend.blocked = backend.blocked.filter((each) => each !== found)
      backend.people.push(found)
    }
    return new HttpResponse(null, { status: 204 })
  }),
)

export { api }
