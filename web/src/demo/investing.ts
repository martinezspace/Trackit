import type { Account, AccountType } from '@/api/accounts'
import type { Income } from '@/api/income'
import type { InstrumentPosition } from '@/api/instruments'
import type { Holding, Performance, Portfolio } from '@/api/portfolio'
import type { AccountTransaction } from '@/api/transactions'
import { days, everyMonthOn, lastDay, placeOf } from './days'
import { instrument, prices } from './market'
import { converter, percentOf, pln, round, sum } from './money'

type Trade = {
  id: string
  accountId: string
  type: 'DEPOSIT' | 'BUY' | 'SELL' | 'DIVIDEND'
  /** Its place in the days */
  at: number
  instrumentId: string | null
  quantity: number
  price: number
  amount: number
  tax: number
}

export type Plan = {
  id: string
  name: string
  type: AccountType
  broker: string
  /** Paid in and invested on this day of every month */
  dayOfMonth: number
  monthly: number
  /** What's bought in turn, month after month */
  buys: string[]
  /** Skips months at the start */
  startMonth?: number
  /** Extra ones, by how many days ago */
  extra?: { ago: number; side: 'BUY' | 'SELL'; instrumentId: string; share: number }[]
  /** Funds are bought in fractions */
  fractions?: boolean
}

type Dates = { from: string | null; to: string | null }

const taxRate = 0.19

const tradesOf = (plan: Plan): Trade[] => {
  const trades: Trade[] = []
  const held = new Map<string, number>()
  let cash = 0
  const add = (type: Trade['type'], at: number, rest: Partial<Trade>) =>
    trades.push({
      id: `${plan.id}-${trades.length + 1}`, accountId: plan.id, type, at, instrumentId: null, quantity: 0, price: 0, amount: 0, tax: 0, ...rest,
    })
  const buy = (at: number, id: string, money: number) => {
    const price = round(prices[id]![at]!)
    const quantity = plan.fractions ? Math.floor((money / price) * 1000) / 1000 : Math.floor(money / price)
    if (quantity <= 0) return
    cash -= round(quantity * price)
    held.set(id, (held.get(id) ?? 0) + quantity)
    add('BUY', at, { instrumentId: id, quantity, price, amount: round(quantity * price) })
  }

  const months = everyMonthOn(plan.dayOfMonth).slice(plan.startMonth ?? 0)
  for (let at = 0; at <= lastDay; at++) {
    const month = months.indexOf(at)
    if (month >= 0) {
      cash += plan.monthly
      add('DEPOSIT', at, { amount: plan.monthly })
      buy(at, plan.buys[month % plan.buys.length]!, cash)
    }
    for (const { side, instrumentId, share } of (plan.extra ?? []).filter(({ ago }) => lastDay - ago === at)) {
      if (side === 'BUY') buy(at, instrumentId, cash * share)
      else {
        const quantity = Math.floor((held.get(instrumentId) ?? 0) * share)
        const price = round(prices[instrumentId]![at]!)
        cash += round(quantity * price)
        held.set(instrumentId, (held.get(instrumentId) ?? 0) - quantity)
        add('SELL', at, { instrumentId, quantity, price, amount: round(quantity * price) })
      }
    }
    for (const [id, quantity] of held) {
      const { dividend } = instrument(id)
      // In the middle of March, June, September and December
      if (!dividend || !quantity || !/-(03|06|09|12)-15$/.test(days[at]!)) continue
      const before = round(quantity * prices[id]![at]! * dividend)
      const tax = plan.type === 'IKE' ? 0 : round(before * taxRate)
      cash += before - tax
      add('DIVIDEND', at, { instrumentId: id, amount: round(before - tax), tax })
    }
  }
  return trades
}

/** Amounts by the place of their day */
type Flows = Map<number, number[]>

const flowsOf = (trades: Trade[], amountOf: (trade: Trade) => number): Flows => {
  const flows: Flows = new Map()
  for (const trade of trades) flows.set(trade.at, [...(flows.get(trade.at) ?? []), amountOf(trade)])
  return flows
}

const none: Flows = new Map()

/** Running total for every day */
const upTo = (changes: Flows) => {
  let total = 0
  return days.map((_, index) => (total += sum(changes.get(index) ?? [])))
}

const addUp = (series: number[][]) => days.map((_, index) => sum(series.map((each) => each[index]!)))

type Series = { values: number[]; flows: Flows; paidOut: Flows; dividends: Flows; taxes: Flows }

const within = (flows: Flows, from: number, to: number) =>
  [...flows].filter(([at]) => at > from && at <= to).map(([, amounts]) => sum(amounts))

/** The same as investment-service's Performance: how much was earned between the ends of two days. */
const performanceOf = ({ values, flows, paidOut, dividends, taxes }: Series, from: number, to: number, currency: string | null): Performance => {
  const money = converter(currency)
  const before = values[from]!
  const putIn = sum(within(flows, from, to))
  const earned = values[to]! - before - putIn + sum(within(paidOut, from, to))
  const received = sum(within(dividends, from, to))
  const putToWork = before + sum(within(flows, from, to).filter((amount) => amount > 0))
  let total = 1
  let priceOnly = 1
  let investedDays = 0
  for (let at = from + 1; at <= to; at++) {
    const today = flows.get(at) ?? []
    const added = sum(today.filter((amount) => amount > 0))
    const invested = values[at - 1]! + added
    if (invested < 1) continue
    investedDays++
    const gain = values[at]! - values[at - 1]! - sum(today) + sum(paidOut.get(at) ?? [])
    total *= 1 + gain / invested
    priceOnly *= 1 + (gain - sum(dividends.get(at) ?? [])) / invested
  }
  return {
    value: money(values[to]!),
    putIn: money(putIn),
    earned: money(earned),
    returnPct: ((total - 1) * 100).toFixed(2),
    priceReturnPct: ((priceOnly - 1) * 100).toFixed(2),
    putInReturnPct: percentOf(earned, putToWork),
    pricePutInReturnPct: percentOf(earned - received, putToWork),
    investedDays,
    dividends: money(received),
    taxes: money(sum(within(taxes, from, to))),
  }
}

/** The purchases still held, after sales took the oldest ones first, and what each sale earned */
const lotsOf = (trades: Trade[], to: number) => {
  const lots: { quantity: number; price: number }[] = []
  const profits = new Map<string, number>()
  for (const trade of trades.filter(({ at }) => at <= to)) {
    if (trade.type === 'BUY') lots.push({ quantity: trade.quantity, price: trade.price })
    if (trade.type !== 'SELL') continue
    let left = trade.quantity
    let cost = 0
    while (left > 0 && lots[0]) {
      const taken = Math.min(left, lots[0].quantity)
      cost += taken * lots[0].price
      lots[0].quantity -= taken
      left -= taken
      if (lots[0].quantity <= 0) lots.shift()
    }
    profits.set(trade.id, trade.amount - cost)
  }
  return { quantity: sum(lots.map(({ quantity }) => quantity)), cost: sum(lots.map(({ quantity, price }) => quantity * price)), profits }
}

const shares = (quantity: number) => String(Math.round(quantity * 1000) / 1000)

/** About 20 values, enough for a small line */
const trendOf = (values: number[], from: number, to: number, currency: string | null) => {
  const step = Math.max(1, Math.floor((to - from) / 20))
  return values.slice(from, to + 1).filter((_, index) => index % step === 0).map(converter(currency))
}

/** Someone's investment accounts, and everything the pages ask about them */
export const investmentsOf = (plans: Plan[]) => {
  const accounts: Account[] = plans.map(({ id, name, type, broker, startMonth = 0 }, index) => ({
    id,
    accountType: type,
    brokerName: broker,
    displayName: name,
    accountNumber: null,
    currency: 'PLN',
    closedOn: null,
    active: true,
    notes: null,
    createdAt: `${days[startMonth * 30 + index]!}T10:00:00Z`,
  }))
  const trades = plans.flatMap(tradesOf)
  const chosen = (ids: string[]) => accounts.filter(({ id }) => ids.length === 0 || ids.includes(id)).map(({ id }) => id)

  const cashOf = (accountId: string) =>
    upTo(flowsOf(trades.filter((trade) => trade.accountId === accountId), ({ type, amount }) => (type === 'BUY' ? -amount : amount)))

  /** One instrument on some accounts. What it pays out leaves it, and buying more is money put in. */
  const instrumentSeries = (accountIds: string[], id: string): Series & { trades: Trade[] } => {
    const own = trades.filter((trade) => trade.instrumentId === id && accountIds.includes(trade.accountId))
    const moves = own.filter(({ type }) => type !== 'DIVIDEND')
    const quantities = upTo(flowsOf(moves, ({ type, quantity }) => (type === 'BUY' ? quantity : -quantity)))
    const dividends = flowsOf(own.filter(({ type }) => type === 'DIVIDEND'), ({ amount }) => amount)
    return {
      trades: own,
      values: quantities.map((quantity, at) => quantity * prices[id]![at]!),
      flows: flowsOf(moves, ({ type, amount }) => (type === 'BUY' ? amount : -amount)),
      paidOut: dividends,
      dividends,
      taxes: flowsOf(own, ({ tax }) => tax),
    }
  }

  const together = (all: Series[]): Series => {
    const join = (of: (series: Series) => Flows) => {
      const joined: Flows = new Map()
      for (const series of all) for (const [at, amounts] of of(series)) joined.set(at, [...(joined.get(at) ?? []), ...amounts])
      return joined
    }
    return {
      values: addUp(all.map(({ values }) => values)),
      flows: join(({ flows }) => flows),
      paidOut: join(({ paidOut }) => paidOut),
      dividends: join(({ dividends }) => dividends),
      taxes: join(({ taxes }) => taxes),
    }
  }

  const heldBy = (accountIds: string[]) => [
    ...new Set(trades.filter(({ accountId, instrumentId }) => instrumentId && accountIds.includes(accountId)).map(({ instrumentId }) => instrumentId!)),
  ]

  /** One account with its cash, where only what's paid in is money put in */
  const accountSeries = (accountId: string): Series => {
    const own = trades.filter((trade) => trade.accountId === accountId)
    return {
      values: addUp([cashOf(accountId), ...heldBy([accountId]).map((id) => instrumentSeries([accountId], id).values)]),
      flows: flowsOf(own.filter(({ type }) => type === 'DEPOSIT'), ({ amount }) => amount),
      paidOut: none,
      dividends: flowsOf(own.filter(({ type }) => type === 'DIVIDEND'), ({ amount }) => amount),
      taxes: flowsOf(own, ({ tax }) => tax),
    }
  }

  const placesOf = (accountIds: string[], { from, to }: Dates) => {
    const first = Math.min(...trades.filter(({ accountId }) => accountIds.includes(accountId)).map(({ at }) => at))
    const end = to ? placeOf(to) : lastDay
    return { start: Math.min(from ? placeOf(from) : Math.max(0, first - 1), end), end }
  }

  const holdingOf = (accountId: string, id: string, start: number, end: number, currency: string | null): Holding => {
    const money = converter(currency)
    const series = instrumentSeries([accountId], id)
    const { quantity, cost } = lotsOf(series.trades, end)
    const { name, ticker } = instrument(id)
    return {
      instrumentId: id,
      name,
      ticker,
      quantity: shares(quantity),
      performance: performanceOf(series, start, end, currency),
      heldProfit: money(series.values[end]! - cost),
      heldReturnPct: percentOf(series.values[end]! - cost, cost),
      price: pln(prices[id]![end]!),
      priceCurrency: 'PLN',
      priceDate: days[end]!,
      priceSource: 'MARKET',
      averagePrice: pln(cost / quantity),
      trend: trendOf(series.values, start, end, currency),
    }
  }

  const portfolio = (ids: string[], dates: Dates, kind: string | null, currency: string | null): Portfolio => {
    const money = converter(currency)
    const accountIds = chosen(ids)
    const { start, end } = placesOf(accountIds, dates)
    const heldAtEnd = (accountId: string) =>
      heldBy([accountId]).filter(
        (id) => instrumentSeries([accountId], id).values[end]! > 0 && (!kind || instrument(id).type === kind),
      )
    const seriesOf = (accountId: string) =>
      kind ? together(heldAtEnd(accountId).map((id) => instrumentSeries([accountId], id))) : accountSeries(accountId)
    const counted = accountIds.filter((id) => !kind || heldAtEnd(id).length > 0)
    const all = together(counted.map(seriesOf))
    const kinds = [...new Set(accountIds.flatMap(heldAtEnd).map((id) => instrument(id).type))]
    const year = days[end]!.slice(0, 4)
    const cash = sum(accountIds.map((id) => cashOf(id)[end]!))
    let withoutEarnings = all.values[start]!

    // Only what was sold this year, and never on an IKE or PPK
    const taxable = trades.filter(({ accountId }) => accounts.find(({ id }) => id === accountId)!.accountType === 'BROKERAGE' && accountIds.includes(accountId))
    const profits = heldBy([...new Set(taxable.map(({ accountId }) => accountId))]).flatMap((id) => {
      const own = taxable.filter(({ instrumentId }) => instrumentId === id)
      return [...lotsOf(own, end).profits].filter(([tradeId]) => days[own.find((trade) => trade.id === tradeId)!.at]!.startsWith(year)).map(([, profit]) => profit)
    })

    return {
      currency: currency ?? 'PLN',
      from: days[start]!,
      to: days[end]!,
      performance: performanceOf(all, start, end, currency),
      taxToPay: money(Math.max(0, sum(profits)) * taxRate),
      oki: null,
      days: days.slice(start, end + 1).map((date, index) => {
        if (index > 0) withoutEarnings += sum(all.flows.get(start + index) ?? [])
        return { date, value: money(all.values[start + index]!), withoutEarnings: money(withoutEarnings) }
      }),
      accounts: counted.map((accountId) => {
        const series = seriesOf(accountId)
        const paidIn = trades.filter((trade) => trade.accountId === accountId && trade.type === 'DEPOSIT' && days[trade.at]!.startsWith(year))
        return {
          accountId,
          performance: performanceOf(series, start, end, currency),
          // The yearly limits are in PLN, whatever the main currency
          paidInThisYear: pln(sum(paidIn.map(({ amount }) => amount))),
          cash: money(kind ? 0 : cashOf(accountId)[end]!),
          importing: false,
          missingOlderTransactions: false,
          trend: trendOf(series.values, start, end, currency),
          holdings: heldAtEnd(accountId).map((id) => holdingOf(accountId, id, start, end, currency)),
        }
      }),
      kinds: kinds.map((instrumentType) => ({
        instrumentType,
        performance: performanceOf(
          together(accountIds.flatMap((accountId) => heldAtEnd(accountId).filter((id) => instrument(id).type === instrumentType).map((id) => instrumentSeries([accountId], id)))),
          start, end, currency,
        ),
      })),
      cash: money(kind ? 0 : cash),
    }
  }

  const position = (id: string, ids: string[], dates: Dates, currency: string | null): InstrumentPosition => {
    const money = converter(currency)
    const { name, ticker, type } = instrument(id)
    const accountIds = chosen(ids)
    const end = dates.to ? placeOf(dates.to) : lastDay
    const start = Math.min(dates.from ? placeOf(dates.from) : 0, end)
    const series = instrumentSeries(accountIds, id)
    const { quantity, cost, profits } = lotsOf(series.trades, end)
    const value = series.values[end]!
    const realised = sum([...profits.values()])
    const dividends = sum(series.trades.filter((trade) => trade.type === 'DIVIDEND').map(({ amount }) => amount))
    const whole = sum(accountIds.map((accountId) => accountSeries(accountId).values[end]!))
    const price = prices[id]!
    return {
      instrumentId: id,
      name,
      ticker,
      type,
      confirmed: true,
      importing: false,
      heldByAccountIds: accounts.filter((account) => instrumentSeries([account.id], id).values[lastDay]! > 0).map((account) => account.id),
      price: pln(price[end]!),
      priceCurrency: 'PLN',
      priceDate: days[end]!,
      priceSource: 'MARKET',
      priceChangePct: percentOf(price[end]! - price[start]!, price[start]!),
      days: days.slice(start, end + 1).map((date, index) => {
        const then = lotsOf(series.trades, start + index)
        return { date, price: pln(price[start + index]!), averagePrice: then.quantity > 0 ? pln(then.cost / then.quantity) : null }
      }),
      performance: performanceOf(series, start, end, currency),
      position: {
        quantity: shares(quantity),
        value: money(value),
        cost: money(cost),
        profit: money(value - cost),
        profitPct: percentOf(value - cost, cost),
        realisedProfit: money(realised),
        dividends: money(dividends),
        realised: money(realised + dividends),
        totalProfit: money(value - cost + realised + dividends),
        taxThisYear: money(sum(series.trades.filter(({ at }) => days[at]!.startsWith(days[end]!.slice(0, 4))).map(({ tax }) => tax))),
        taxIfSold: money(Math.max(0, value - cost) * taxRate),
        averagePrice: quantity > 0 ? pln(cost / quantity) : null,
        price: pln(price[end]!),
        sharePct: percentOf(value, whole),
        soldWithoutPurchase: '0',
      },
      transactions: series.trades.toReversed().map((trade) => ({
        ...transactionOf(trade, currency),
        exchangeRate: null,
        fee: null,
        tax: trade.tax ? pln(trade.tax) : null,
        taxCurrency: trade.tax ? 'PLN' : null,
        priceChangePct: trade.type === 'DIVIDEND' ? null : percentOf(price[end]! - trade.price, trade.price),
        importId: null,
        saleProfit: profits.has(trade.id) ? money(profits.get(trade.id)!) : null,
      })),
      bond: null,
    }
  }

  const transactionOf = (trade: Trade, currency: string | null): AccountTransaction => {
    const traded = trade.type === 'BUY' || trade.type === 'SELL'
    return {
      id: trade.id,
      accountId: trade.accountId,
      type: trade.type,
      date: days[trade.at]!,
      instrumentId: trade.instrumentId,
      instrumentName: trade.instrumentId ? instrument(trade.instrumentId).name : null,
      ticker: trade.instrumentId ? instrument(trade.instrumentId).ticker : null,
      quantity: traded ? shares(trade.quantity) : null,
      price: traded ? pln(trade.price) : null,
      priceCurrency: traded ? 'PLN' : null,
      amount: pln(trade.amount),
      currency: 'PLN',
      convertedAmount: converter(currency)(trade.amount),
    }
  }

  const transactions = (ids: string[], dates: Dates, currency: string | null) => {
    const accountIds = chosen(ids)
    return trades
      .filter(({ accountId, at }) => accountIds.includes(accountId) && (!dates.from || days[at]! > dates.from) && (!dates.to || days[at]! <= dates.to))
      .toSorted((a, b) => b.at - a.at)
      .map((trade) => transactionOf(trade, currency))
  }

  const income = (ids: string[], year: number, currency: string | null): Income => {
    const money = converter(currency)
    const accountIds = chosen(ids)
    const inYear = (at: number) => days[at]!.startsWith(String(year))
    const own = trades.filter(({ accountId, at }) => accountIds.includes(accountId) && inYear(at))
    const paid = own.filter(({ type }) => type === 'DIVIDEND')
    const end = placeOf(`${year}-12-31`)
    const profitsOf = (accountId: string) =>
      heldBy([accountId]).flatMap((id) => {
        const { trades: moves } = instrumentSeries([accountId], id)
        return [...lotsOf(moves, end).profits].filter(([tradeId]) => inYear(moves.find((trade) => trade.id === tradeId)!.at)).map(([, profit]) => profit)
      })
    const isTaxed = (accountId: string) => accounts.find(({ id }) => id === accountId)!.accountType === 'BROKERAGE'
    const taxed = accountIds.filter(isTaxed)
    const profits = taxed.flatMap(profitsOf)
    const taxedDividends = paid.filter(({ accountId }) => isTaxed(accountId))
    const taken = sum(taxedDividends.map(({ tax }) => tax))
    const payers = [...new Set(paid.map(({ instrumentId }) => instrumentId!))].map((id) => {
      const payouts = paid.filter(({ instrumentId }) => instrumentId === id)
      const held = sum(accountIds.map((accountId) => lotsOf(instrumentSeries([accountId], id).trades, end).quantity))
      return { id, held, amount: sum(payouts.map(({ amount }) => amount)), times: new Set(payouts.map(({ at }) => at)).size }
    })

    return {
      currency: currency ?? 'PLN',
      year,
      firstYear: Number(days[Math.min(...trades.filter(({ accountId }) => accountIds.includes(accountId)).map(({ at }) => at))]!.slice(0, 4)),
      dividends: money(sum(paid.map(({ amount }) => amount))),
      interest: '0.00',
      saleProfit: money(sum(accountIds.flatMap(profitsOf))),
      costs: '0.00',
      months: Array.from({ length: 12 }, (_, index) => {
        const month = `${year}-${String(index + 1).padStart(2, '0')}`
        return { month, dividends: money(sum(paid.filter(({ at }) => days[at]!.startsWith(month)).map(({ amount }) => amount))) }
      }),
      payers: payers
        .toSorted((a, b) => b.amount - a.amount)
        .map(({ id, held, amount, times }) => ({
          instrumentId: id,
          name: instrument(id).name,
          ticker: instrument(id).ticker,
          amount: money(amount),
          times,
          quantity: shares(held),
          valuePct: percentOf(amount, held * prices[id]![end]!),
        })),
      tax:
        taxed.length === 0
          ? null
          : {
              saleGains: money(sum(profits.filter((profit) => profit > 0))),
              saleLosses: money(sum(profits.filter((profit) => profit < 0))),
              dividends: money(sum(taxedDividends.map(({ amount, tax }) => amount + tax))),
              taken: money(taken),
              // Brokers already took the whole tax on dividends
              toPay: money(Math.max(0, sum(profits)) * taxRate),
            },
    }
  }

  /** What an instrument was of its account, in percent, at the end of a day */
  const shareOn = (accountId: string, id: string, at: number) =>
    (instrumentSeries([accountId], id).values[at]! / accountSeries(accountId).values[at]!) * 100

  return { accounts, trades, portfolio, position, transactions, income, shareOn }
}

export type Investments = ReturnType<typeof investmentsOf>
