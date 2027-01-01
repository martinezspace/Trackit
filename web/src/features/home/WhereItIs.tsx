import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { Account } from '@/api/accounts'
import type { BankAccount } from '@/api/banking'
import { Panel } from '@/components/Panel'
import { PartList, type LinkedPart } from '@/components/PartList'
import { Button } from '@/components/ui/button'
import { bankAccountName } from '@/lib/bankAccounts'
import { circleColours, restColour } from '@/lib/circleColours'
import { useFormat } from '@/lib/format'
import type { WithAssets } from '@/lib/netWorth'

const mostShown = circleColours.length

type Props = { portfolio: WithAssets; accounts: Account[]; bankAccounts: BankAccount[] }

/**
 * Every account and what's in it, as parts of a circle. Each of the biggest has a colour of its own, the same as on
 * Investments, and the others share one until they're all asked for.
 */
export const WhereItIs = ({ portfolio, accounts, bankAccounts }: Props) => {
  const { t } = useTranslation()
  const [showsAll, setShowsAll] = useState(false)
  const everything = useEverything({ portfolio, accounts, bankAccounts })
  if (everything.length === 0) return null

  const bySize = everything.toSorted((a, b) => b.value - a.value)
  // One more would only be replaced by "the rest"
  const most = bySize.length === mostShown + 1 ? mostShown + 1 : mostShown
  const [biggest, others] = [bySize.slice(0, most), bySize.slice(most)]
  const coloured = withColours(biggest, everything)
  const parts: LinkedPart[] = [
    ...coloured,
    ...(others.length === 0
      ? []
      : showsAll
        ? others.map((part) => ({ ...part, colour: restColour }))
        : [
            {
              id: 'rest',
              name: t('home.rest', { count: others.length }),
              shortName: t('home.rest', { count: others.length }),
              value: others.reduce((sum, { value }) => sum + value, 0),
              colour: restColour,
            },
          ]),
  ]

  return (
    <Panel title={t('home.where')} tour="where">
      <PartList parts={parts} total={portfolio.performance.value} />
      {others.length > 0 && (
        <Button className="justify-self-start" variant="ghost" onClick={() => setShowsAll(!showsAll)}>
          {showsAll ? t('home.showFewer') : t('home.showAll', { count: everything.length })}
        </Button>
      )}
    </Panel>
  )
}

/** In an order that never changes with the amounts, so that colours don't either */
const useEverything = ({ portfolio, accounts, bankAccounts }: Props): LinkedPart[] => {
  const { t } = useTranslation()
  const format = useFormat()
  const banks = portfolio.banks?.balances
  const part = (id: string, name: string, value: string | number | null, to: string): LinkedPart => ({
    id,
    name,
    shortName: name,
    value: Number(value ?? 0),
    colour: '',
    to,
  })

  return [
    ...accounts.flatMap(({ id, displayName, active }) => {
      const numbers = portfolio.accounts.find(({ accountId }) => accountId === id)
      const to = active ? `/investments?accounts=${id}` : `/investments/accounts/${id}`
      return numbers ? [part(id, displayName, numbers.performance.value, to)] : []
    }),
    ...bankAccounts.flatMap((account) => {
      const numbers = banks?.accounts.find(({ accountId }) => accountId === account.id)
      const to = account.active ? `/banking?accounts=${account.id}` : '/settings/accounts'
      return numbers?.counted ? [part(account.id, bankAccountName(account), numbers.balance, to)] : []
    }),
    // A wrong guess is corrected on the transaction that opened it, by choosing another category
    ...(banks?.deposits ?? []).map(({ transactionId, openedOn, amount }) =>
      part(
        transactionId,
        `${t('home.deposit')} ${t('home.depositSince', { day: format.date(openedOn) })}`,
        amount,
        `/banking/transactions/${transactionId}`,
      ),
    ),
    ...(portfolio.assets ? [part('property', t('home.property'), portfolio.assets.end, '/assets')] : []),
  ].filter(({ value }) => value > 0)
}

/** The first accounts keep the colours they have on Investments, and the others get what's left */
const withColours = (shown: LinkedPart[], everything: LinkedPart[]) => {
  const colours = new Map<string, string>()
  const free = [...circleColours]
  for (const { id } of everything.filter((each) => shown.some(({ id }) => id === each.id))) {
    if (id === 'property') {
      colours.set(id, 'var(--chart-property)')
      continue
    }
    const own = circleColours[everything.findIndex((each) => each.id === id)]
    const colour = own && free.includes(own) ? own : free[0]
    if (!colour) continue
    free.splice(free.indexOf(colour), 1)
    colours.set(id, colour)
  }
  return shown.map((part) => ({ ...part, colour: colours.get(part.id) ?? restColour }))
}
