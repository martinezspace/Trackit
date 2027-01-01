import type { HouseholdBudget } from '@/api/budget'
import type { HouseholdAccount, HouseholdCosts, HouseholdMoney, HouseholdPart, HouseholdPayment } from '@/api/household'
import type { Comment, HouseholdSharing, Notification, OfferedTrade, Person, PersonNumbers, Post, Profile, Sharing } from '@/api/social'
import { missing, type Answers } from './answers'
import type { Banking } from './banking'
import { spendingIn, type Period } from './budget'
import { addDays, days, lastDay, placeOf } from './days'
import type { Investments } from './investing'
import { sharedLimits } from './lives'
import { instrument } from './market'
import { converter, plnFrom, sum } from './money'
import { say } from './say'

type Someone = { investments: Investments; banking: Banking }

const you = { userId: 'you', handle: 'alex', displayName: 'Alex' }

const ago = (hours: number) => new Date(Date.now() - hours * 60 * 60 * 1000).toISOString()

const someone = (handle: string, displayName: string, bio: string | null, changes: Partial<Person> = {}): Person => ({
  userId: handle, handle, displayName, bio, createdAt: days[300]!, following: 'NONE', followsYou: false, requestedYou: false, partner: 'NONE', ...changes,
})

const authorOf = ({ userId, handle, displayName }: Person) => ({ userId, handle, displayName })

const percent = (value: number) => value.toFixed(1)

/** 0.314 for 31.4%, as savings rates and shares of an account are sent */
const fraction = (value: number) => (value / 100).toFixed(3)

type Shares = [instrumentId: string, share: number][]

/** What people share. Their return for a shorter period is a part of a year's. */
const shown: Record<string, { savingsRate: number; growth: number; return: number; account: [string, string]; holdings: Shares }> = {
  ola: { savingsRate: 31.4, growth: 18.2, return: 14.6, account: ['IKE', 'mBank'], holdings: [['world', 62.5], ['norvik', 14.2], ['harbor', 12.8], ['bonds', 8.1]] },
  adam: { savingsRate: 22.7, growth: 11.9, return: 19.3, account: ['BROKERAGE', 'XTB'], holdings: [['pixel', 34.6], ['norvik', 28.3], ['world', 21.4], ['solara', 9.5]] },
  kasia: { savingsRate: 27.5, growth: 15.1, return: 12.2, account: ['IKE', 'XTB'], holdings: [['world', 58.3], ['emerging', 26.4], ['bonds', 12.6]] },
}

/** The people around the visitor: whom they follow, what's posted, and the partner they share a household with */
export const peopleAround = (own: Someone, partners: Someone): Answers => {
  let profile: Profile = {
    ...you,
    bio: say('Slowly building a pension of my own.', 'Powoli buduję własną emeryturę.'),
    createdAt: days[200]!,
    sharing: { savingsRate: true, performance: true, netWorthGrowth: true, portfolioInPosts: true, amountSaved: false, netWorth: false },
    accounts: [{ accountId: 'ike', publicName: null }],
    followers: 0,
    following: 0,
    requests: 0,
  }
  const kasia = someone('kasia', 'Kasia', say('Half of the household budget.', 'Połowa domowego budżetu.'), { following: 'FOLLOWING', followsYou: true, partner: 'PARTNER' })
  const ola = someone('ola', 'Ola', say('Index funds and long walks.', 'Fundusze indeksowe i długie spacery.'), { following: 'FOLLOWING', followsYou: true })
  const adam = someone('adam', 'Adam', say('Robots, mostly.', 'Głównie roboty.'), { following: 'FOLLOWING' })
  const people = [
    kasia, ola, adam,
    someone('tomek', 'Tomek', null, { requestedYou: true }),
    someone('marta', 'Marta', say('Learning as I go.', 'Uczę się po drodze.')),
  ]
  const blocked: Person[] = []

  const post = (author: Person, hours: number, instrumentId: string, [before, after]: [number, number], body: string, changes: Partial<Post> = {}): Post => {
    const [accountType, broker] = shown[author.handle]!.account
    return {
      id: `post-${author.handle}`, author: authorOf(author), mine: false, side: after > before ? 'BUY' : 'SELL',
      label: before === 0 ? 'NEW' : after === 0 ? 'SOLD' : after > before ? 'INCREASED' : 'REDUCED',
      tradedOn: ago(hours + 20).slice(0, 10), instrumentId, instrumentName: instrument(instrumentId).name, ticker: instrument(instrumentId).ticker,
      accountType, broker, accountName: null, percentBefore: percent(before), percentAfter: percent(after),
      body, publishedAt: ago(hours), editedAt: null, comments: 0, split: [], ...changes,
    }
  }
  const comment = (id: string, author: Person, hours: number, body: string): Comment => ({
    id, author: authorOf(author), mine: false, canDelete: false, body, writtenAt: ago(hours), editedAt: null,
  })
  const splitOf = (handle: string, changed: string, before: number) =>
    shown[handle]!.holdings.map(([id, share]) => ({
      instrumentId: id, name: instrument(id).name, ticker: instrument(id).ticker, percentAfter: percent(share),
      percentBefore: percent(id === changed ? before : (share * (100 - before)) / (100 - shown[handle]!.holdings.find(([each]) => each === changed)![1])),
    }))

  let posts: Post[] = [
    post(adam, 5, 'norvik', [21.6, 28.3], say(
      'Their orders grew again and the price barely moved, so I bought **a bit more**. Over a quarter of the account now, and that is my limit.',
      'Mają coraz więcej zamówień, a kurs prawie stoi, więc **trochę dokupiłem**. To już ponad jedna czwarta konta i to mój limit.',
    ), { split: splitOf('adam', 'norvik', 21.6) }),
    post(ola, 52, 'bonds', [0, 8.1], say(
      'First bonds on my IKE. Boring on purpose:\n\n- I may need some of it in a few years\n- I sleep better',
      'Pierwsze obligacje na moim IKE. Celowo nudne:\n\n- część może mi się przydać za kilka lat\n- lepiej śpię',
    )),
  ]
  const comments: Record<string, Comment[]> = {
    'post-adam': [comment('c1', ola, 3, say('A limit is a good idea. What happens when it grows past it?', 'Limit to dobry pomysł. A co, gdy sam go przekroczy?'))],
    'post-ola': [comment('c2', adam, 40, say('Boring usually wins.', 'Nudne zwykle wygrywa.')), comment('c3', kasia, 30, say('Same here, for the same reasons.', 'U mnie tak samo i z tych samych powodów.'))],
  }
  const dismissed = new Set<string>()
  let seenUntil: string | null = null
  let sharing: HouseholdSharing = {
    followerView: true,
    accounts: [{ accountId: 'xtb', level: 'HOLDINGS' }, { accountId: 'ike', level: 'HOLDINGS' }, { accountId: 'everyday', level: 'PAYMENTS' }],
  }
  const since = days[lastDay - 260]!

  const withCounts = (found: Post): Post => ({ ...found, comments: comments[found.id]?.length ?? 0 })
  const byHandle = (handle: string | undefined) => {
    const found = people.find((each) => each.handle === handle?.toLowerCase())
    if (!found) throw missing('That person')
    return found
  }
  const byId = (id: string | undefined) => {
    const found = people.find(({ userId }) => userId === id)
    if (!found) throw missing('That person')
    return found
  }
  const postBy = (id: string | undefined) => {
    const found = posts.find((each) => each.id === id)
    if (!found) throw missing('Post')
    return found
  }
  const ownProfile = (): Profile => ({
    ...profile,
    followers: people.filter(({ followsYou }) => followsYou).length,
    following: people.filter(({ following }) => following === 'FOLLOWING').length,
    requests: people.filter(({ requestedYou }) => requestedYou).length,
  })

  const offered = (): OfferedTrade[] =>
    own.investments.trades
      .filter(({ id, type, at, accountId }) =>
        (type === 'BUY' || type === 'SELL') && at >= lastDay - 14 && !dismissed.has(id) && profile.accounts.some((shared) => shared.accountId === accountId))
      .toReversed()
      .map(({ id, type, at, accountId, instrumentId, quantity }) => {
        const account = own.investments.accounts.find((each) => each.id === accountId)!
        return {
          tradeId: id, date: days[at]!, side: type, instrumentId: instrumentId!, instrumentName: instrument(instrumentId!).name, ticker: instrument(instrumentId!).ticker,
          accountType: account.accountType, broker: account.brokerName, accountName: profile.accounts.find((shared) => shared.accountId === accountId)!.publicName,
          quantity: String(quantity), percentBefore: percent(own.investments.shareOn(accountId, instrumentId!, at - 1)), percentAfter: percent(own.investments.shareOn(accountId, instrumentId!, at)),
        }
      })

  const notifications = (): Notification[] => [
    { id: 'n1', type: 'FOLLOW_REQUEST' as const, at: ago(7), person: people.find(({ handle }) => handle === 'tomek')! },
    { id: 'n2', type: 'REQUEST_ACCEPTED' as const, at: ago(70), person: adam },
  ].filter(({ person, type }) => type !== 'FOLLOW_REQUEST' || person?.requestedYou).map((each) => ({ ...each, comment: null }) as unknown as Notification)

  const numbersOf = (handle: string, query: URLSearchParams): PersonNumbers => {
    const { savingsRate, growth, return: yearly, account, holdings } = shown[handle]!
    const from = query.get('from') ?? days[0]!
    const to = query.get('to') ?? days[lastDay]!
    const investedDays = placeOf(to) - placeOf(from)
    const pct = (value: number) => ((value * investedDays) / 365).toFixed(2)
    const performance = { returnPct: pct(yearly), priceReturnPct: pct(yearly * 0.93), putInReturnPct: pct(yearly * 0.88), pricePutInReturnPct: pct(yearly * 0.82), investedDays }
    const cash = 100 - sum(holdings.map(([, share]) => share))
    const shares: Sharing = { savingsRate: true, performance: true, netWorthGrowth: true, portfolioInPosts: true, amountSaved: false, netWorth: false }
    return {
      currency: query.get('currency') ?? 'PLN', from, to, sharing: shares, savingsRate: fraction(savingsRate), amountSaved: null, netWorth: null, netWorthGrowth: pct(growth), performance,
      accounts: [{
        accountType: account[0], broker: account[1], accountName: null, performance,
        holdings: [
          ...holdings.map(([id, share]) => ({ instrumentId: id, name: instrument(id).name, ticker: instrument(id).ticker, share: fraction(share) })),
          { instrumentId: null, name: '', ticker: null, share: fraction(cash) },
        ],
      }],
    }
  }

  const sharedBy = (level?: 'PAYMENTS') => sharing.accounts.filter((each) => !level || each.level === level).map(({ accountId }) => accountId)

  const partOf = (owner: 'ME' | 'PARTNER', { investments, banking }: Someone, ids: string[], query: URLSearchParams): HouseholdPart => {
    const currency = query.get('currency')
    const money = converter(currency)
    const investing = investments.accounts.filter(({ id }) => ids.includes(id))
    const banks = banking.accounts.filter(({ id }) => ids.includes(id))
    const from = query.get('from') ?? days[0]!
    const to = query.get('to')
    const portfolio = investing.length ? investments.portfolio(investing.map(({ id }) => id), { from, to }, null, currency) : undefined
    const nothing = { returnPct: null, priceReturnPct: null, putInReturnPct: null, pricePutInReturnPct: null, investedDays: null }
    const accounts: HouseholdAccount[] = [
      ...investing.map((account): HouseholdAccount => {
        const { performance, cash, holdings } = portfolio!.accounts.find(({ accountId }) => accountId === account.id)!
        return {
          accountId: account.id, bank: false, name: account.displayName, broker: account.brokerName, accountType: account.accountType,
          value: performance.value, earned: performance.earned, returns: performance, cash,
          holdings: holdings.map(({ instrumentId, name, ticker, performance: held }) => ({ instrumentId, name, ticker, value: held.value, earned: held.earned, returns: held })),
        }
      }),
      ...banks.map((account): HouseholdAccount => ({
        accountId: account.id, bank: true, name: account.displayName, broker: null, accountType: account.accountType,
        value: money(Number(account.currentBalance)), earned: null, returns: nothing, cash: null, holdings: [],
      })),
    ]
    return {
      owner,
      accounts,
      days: days.slice(placeOf(from), (to ? placeOf(to) : lastDay) + 1).map((date, index) => ({
        date,
        investments: portfolio?.days[index]?.value ?? '0',
        withoutEarnings: portfolio?.days[index]?.withoutEarnings ?? '0',
        banks: money(sum(banks.map(({ id }) => banking.balances.get(id)![placeOf(date)]!))),
      })),
    }
  }

  const money = (query: URLSearchParams): HouseholdMoney => ({
    currency: query.get('currency') ?? 'PLN',
    from: query.get('from') ?? days[0]!,
    to: query.get('to') ?? days[lastDay]!,
    parts: [
      partOf('ME', own, sharedBy(), query),
      partOf('PARTNER', partners, [...partners.investments.accounts, ...partners.banking.accounts].map(({ id }) => id), query),
    ],
  })

  /** Everything spent from the accounts shared with their payments, the newest first. What was paid back is taken off. */
  const shared = (query: URLSearchParams) =>
    ([['ME', own.banking, sharedBy('PAYMENTS')], ['PARTNER', partners.banking, partners.banking.accounts.map(({ id }) => id)]] as const)
      .flatMap(([owner, banking, ids]) =>
        banking.transactions
          .filter((each) => ids.includes(each.accountId) && each.kind === 'SPENDING' && each.direction === 'OUTBOUND' && !each.personal
            && each.bookingDate >= query.get('from')! && each.bookingDate <= query.get('to')!)
          .map((each) => ({ owner, each, cost: Number(each.amount) - sum(each.paidBack.map(({ amount }) => Number(amount))) })))
      .toSorted((a, b) => b.each.bookingDate.localeCompare(a.each.bookingDate))

  const costs = (query: URLSearchParams): HouseholdCosts => {
    const inCurrency = converter(query.get('currency'))
    const all = shared(query)
    const codes = [...new Set(all.map(({ each }) => each.categoryCode ?? 'NONE'))]
    return {
      currency: query.get('currency') ?? 'PLN',
      payers: (['ME', 'PARTNER'] as const).map((owner) => ({
        owner,
        sharing: owner === 'PARTNER' || sharedBy('PAYMENTS').length > 0,
        spent: inCurrency(sum(all.filter((each) => each.owner === owner).map(({ cost }) => cost))),
      })),
      categories: codes
        .map((code) => ({ code, of: all.filter(({ each }) => (each.categoryCode ?? 'NONE') === code) }))
        .toSorted((a, b) => sum(b.of.map(({ cost }) => cost)) - sum(a.of.map(({ cost }) => cost)))
        .map(({ code, of }) => ({ key: code, code: code === 'NONE' ? null : code, name: null, amount: inCurrency(sum(of.map(({ cost }) => cost))), count: of.length })),
    }
  }

  const spendingDays = (query: URLSearchParams) => {
    const inCurrency = converter(query.get('currency'))
    const all = shared(query)
    let spent = 0
    const found = []
    for (let day = query.get('from')!; day <= query.get('to')!; day = addDays(day, 1)) {
      spent += sum(all.filter(({ each }) => each.bookingDate === day).map(({ cost }) => cost))
      found.push({ date: day, spent: inCurrency(spent) })
    }
    return { currency: query.get('currency') ?? 'PLN', days: found }
  }

  type SharedLimit = { code: string | null; name: string | null; amount: number }
  let limits: { period: Period; startDay: number; limits: SharedLimit[] } = { period: 'MONTH', startDay: 1, limits: sharedLimits }
  const keyOf = ({ code, name }: SharedLimit) => code ?? `own:${name?.trim().toLowerCase()}`

  const householdBudget = (query: URLSearchParams): HouseholdBudget => {
    const mine = sharedBy('PAYMENTS')
    const money = converter(query.get('currency'))
    const both = [
      ...own.banking.transactions.filter(({ accountId, personal }) => mine.includes(accountId) && !personal),
      ...partners.banking.transactions,
    ]
    const { from, to, of } = spendingIn(both, limits.period, limits.startDay, query.get('on') ?? days[lastDay]!)
    return {
      period: limits.period, startDay: limits.startDay, from, to, currency: query.get('currency') ?? 'PLN',
      limits: limits.limits.map((limit) => {
        const { spent, usuallyLeft } = of(({ categoryCode }) => categoryCode === limit.code)
        return {
          key: keyOf(limit), code: limit.code, name: limit.name, limit: money(limit.amount), spent: money(spent),
          usuallyLeft: usuallyLeft === null ? null : money(usuallyLeft),
        }
      }),
    }
  }

  const change = (id: string | undefined, changes: Partial<Person>) => void Object.assign(byId(id), changes)

  return {
    'GET /profile': ownProfile,
    'PUT /profile': ({ body }) => {
      profile = { ...profile, handle: String(body.handle).replace(/^@/, '').toLowerCase(), displayName: String(body.displayName), bio: body.bio ? String(body.bio) : null }
      return ownProfile()
    },
    'PATCH /profile/sharing': ({ body }) => {
      profile = { ...profile, sharing: { ...profile.sharing, ...(body as Partial<Sharing>) } }
      return ownProfile()
    },
    'PUT /profile/accounts/*': ({ path: [id], body }) => {
      const changed = { accountId: id!, publicName: body.publicName ? String(body.publicName) : null }
      const known = profile.accounts.some(({ accountId }) => accountId === id)
      profile = { ...profile, accounts: known ? profile.accounts.map((each) => (each.accountId === id ? changed : each)) : [...profile.accounts, changed] }
      return ownProfile()
    },
    'DELETE /profile/accounts/*': ({ path: [id] }) => {
      profile = { ...profile, accounts: profile.accounts.filter(({ accountId }) => accountId !== id) }
      return ownProfile()
    },
    'GET /people': ({ query }) => {
      const text = (query.get('query') ?? '').replace(/^@/, '').toLowerCase()
      return people.filter(({ handle, displayName }) => handle.startsWith(text) || displayName.toLowerCase().includes(text))
    },
    'GET /people/suggestions': () =>
      people.filter(({ handle, following }) => handle === 'marta' && following === 'NONE').map((person) => ({ person, followedBy: ['Ola'], followedByCount: 1 })),
    'GET /people/*': ({ path: [handle] }) => {
      const person = byHandle(handle)
      return { person, followers: 3 + person.handle.length, following: 2 + person.handle.length, sharesWithYou: person.following === 'FOLLOWING' && person.handle in shown }
    },
    'GET /people/*/numbers': ({ path: [handle], query }) => numbersOf(byHandle(handle).handle, query),
    'GET /people/*/posts': ({ path: [handle] }) => ({ posts: posts.filter(({ author }) => author.handle === handle).map(withCounts), older: null }),
    'GET /followers': () => people.filter(({ followsYou }) => followsYou),
    'GET /following': () => people.filter(({ following }) => following !== 'NONE'),
    'GET /follow-requests': () => people.filter(({ requestedYou }) => requestedYou),
    'GET /blocks': () => blocked,
    'POST /follows/*': ({ path: [id] }) => change(id, { following: 'REQUESTED' }),
    'DELETE /follows/*': ({ path: [id] }) => change(id, { following: 'NONE' }),
    'POST /follow-requests/*/accept': ({ path: [id] }) => change(id, { requestedYou: false, followsYou: true }),
    'DELETE /follow-requests/*': ({ path: [id] }) => change(id, { requestedYou: false }),
    'DELETE /followers/*': ({ path: [id] }) => change(id, { followsYou: false }),
    'PUT /blocks/*': ({ path: [id] }) => {
      const person = byId(id)
      people.splice(people.indexOf(person), 1)
      blocked.push({ ...person, following: 'NONE', followsYou: false, requestedYou: false, partner: 'NONE' })
      posts = posts.filter(({ author }) => author.userId !== id)
    },
    'DELETE /blocks/*': ({ path: [id] }) => {
      const place = blocked.findIndex(({ userId }) => userId === id)
      if (place >= 0) people.push(...blocked.splice(place, 1))
    },
    'GET /feed': () => ({ posts: posts.map(withCounts), older: null }),
    'GET /posts/*': ({ path: [id] }) => withCounts(postBy(id)),
    'POST /posts': ({ body }) => {
      const trade = offered().find(({ tradeId }) => tradeId === body.tradeId)
      if (!trade) throw missing('Trade')
      const { accountId, at } = own.investments.trades.find(({ id }) => id === trade.tradeId)!
      const held = own.investments.portfolio([accountId], { from: null, to: null }, null, null).accounts[0]!.holdings
      const before = Number(trade.percentBefore)
      const after = Number(trade.percentAfter)
      const made: Post = {
        ...post(ola, 0, trade.instrumentId, [before, after], String(body.body ?? '')),
        id: `post-${trade.tradeId}`, author: you, mine: true, tradedOn: trade.date, side: trade.side,
        accountType: trade.accountType, broker: trade.broker, accountName: trade.accountName,
        split: profile.sharing.portfolioInPosts
          ? held.map(({ instrumentId, name, ticker }) => ({
              instrumentId, name, ticker,
              percentBefore: percent(own.investments.shareOn(accountId, instrumentId, at - 1)), percentAfter: percent(own.investments.shareOn(accountId, instrumentId, at)),
            }))
          : [],
      }
      posts = [made, ...posts]
      dismissed.add(trade.tradeId)
      return made
    },
    'PATCH /posts/*': ({ path: [id], body }) => Object.assign(postBy(id), { body: String(body.body ?? ''), editedAt: ago(0) }),
    'DELETE /posts/*': ({ path: [id] }) => {
      posts = posts.filter((each) => each.id !== id)
    },
    'GET /posts/*/comments': ({ path: [id] }) => comments[postBy(id).id] ?? [],
    'POST /posts/*/comments': ({ path: [id], body }) => {
      const made: Comment = { id: `own-${Date.now()}`, author: you, mine: true, canDelete: true, body: String(body.body ?? ''), writtenAt: ago(0), editedAt: null }
      comments[id!] = [...(comments[id!] ?? []), made]
      return made
    },
    'PATCH /comments/*': ({ path: [id], body }) =>
      Object.assign(Object.values(comments).flat().find((each) => each.id === id) ?? {}, { body: String(body.body ?? ''), editedAt: ago(0) }),
    'DELETE /comments/*': ({ path: [id] }) => {
      for (const key of Object.keys(comments)) comments[key] = comments[key]!.filter((each) => each.id !== id)
    },
    'GET /offered-trades': offered,
    'POST /offered-trades/dismiss': ({ body }) => {
      for (const id of body.tradeIds as string[]) dismissed.add(id)
    },
    'GET /notifications': () => ({ notifications: notifications(), seenUntil, older: null }),
    'GET /notifications/new': () => ({ count: notifications().filter(({ at }) => !seenUntil || at > seenUntil).length }),
    'PUT /notifications/seen': ({ body }) => {
      seenUntil = String(body.until)
    },
    'GET /household': () => {
      const partner = people.find(({ partner: each }) => each === 'PARTNER') ?? null
      return { partner, since: partner && since, invited: null, invitations: [], sharing }
    },
    'PUT /household/*/sharing': ({ body }) => {
      sharing = body as unknown as HouseholdSharing
    },
    'DELETE /household': () => change('kasia', { partner: 'NONE' }),
    'GET /household/money': ({ query }) => money(query),
    'GET /household/costs': ({ query }) => costs(query),
    'GET /household/costs/days': ({ query }) => spendingDays(query),
    'GET /household/budget': ({ query }) => householdBudget(query),
    'PUT /household/budget': ({ body }) => {
      const { period, startDay, limits: chosen, currency } = body as unknown as typeof limits & { currency: string }
      limits = {
        period, startDay,
        limits: chosen.map(({ code = null, name = null, amount }) => ({ code, name, amount: plnFrom(amount, currency) })),
      }
    },
    'GET /household/payments': ({ query }) => {
      const page = Number(query.get('page') ?? 0)
      const category = query.get('category')
      const all = shared(query).filter(({ each }) => !category || (each.categoryCode ?? 'NONE') === category)
      return {
        total: all.length,
        payments: all.slice(page * 20, (page + 1) * 20).map(({ owner, each }): HouseholdPayment => ({
          id: each.id, paidBy: owner, mine: owner === 'ME', title: each.payee, date: each.bookingDate, amount: each.amount, currency: each.currency,
          categoryCode: each.categoryCode, categoryName: each.categoryName, paidBack: each.paidBack,
        })),
      }
    },
  }
}
