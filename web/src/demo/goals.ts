import type { Goal, GoalChange } from '@/api/goals'
import { missing, type Answers } from './answers'
import { addDays, days, lastDay } from './days'
import { converter, plnFrom } from './money'
import { say } from './say'

type Kept = Omit<Goal, 'target' | 'saved' | 'currency'> & { target: number | null; saved: number | null }

const goal = (changes: Partial<Kept> & Pick<Kept, 'id' | 'kind'>): Kept => ({
  name: null, target: null, months: null, dueOn: null, accountId: null, accountSource: null, saved: null, ...changes,
})

/** What the visitor saves for. They can change it, and it's forgotten when the tab is closed. */
export const goalAnswers = (): Answers => {
  let goals = [
    goal({ id: 'japan', kind: 'NAMED', name: say('Three weeks in Japan', 'Trzy tygodnie w Japonii'), target: 18_000, saved: 6400, dueOn: addDays(days[lastDay]!, 260) }),
    goal({ id: 'fund', kind: 'EMERGENCY_FUND', months: 6, accountId: 'savings', accountSource: 'BANK' }),
    goal({ id: 'monthly', kind: 'MONTHLY_SAVINGS', target: 3000 }),
    goal({ id: 'worth', kind: 'NET_WORTH', target: 500_000 }),
  ]
  const kept = (id: string, body: Record<string, unknown>) => {
    const { target, saved, currency, ...rest } = body as unknown as GoalChange
    const inPln = (amount: number | null | undefined) => (amount === null || amount === undefined ? null : plnFrom(amount, currency))
    return goal({ ...rest, id, target: inPln(target), saved: inPln(saved) })
  }
  const place = (id: string | undefined) => {
    const found = goals.findIndex((each) => each.id === id)
    if (found < 0) throw missing('Goal')
    return found
  }
  return {
    'GET /goals': ({ query }) => {
      const currency = query.get('currency') ?? 'PLN'
      const money = converter(currency)
      const shown = (amount: number | null) => (amount === null ? null : money(amount))
      return goals.map((each): Goal => ({ ...each, currency, target: shown(each.target), saved: shown(each.saved) }))
    },
    'POST /goals': ({ body }) => {
      goals = [...goals, kept(`goal-${Date.now()}`, body)]
    },
    'PUT /goals/*': ({ path: [id], body }) => {
      goals = goals.with(place(id), kept(id!, body))
    },
    'DELETE /goals/*': ({ path: [id] }) => {
      goals = goals.toSpliced(place(id), 1)
    },
  }
}
