import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { Sharing } from '@/api/social'
import { HoldingShares } from '@/components/HoldingShares'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { toneOf, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useReturnOf } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import type { AccountPanel, Returns } from './numbers'
import { AccountBadge, NumberBadge, type SharedNumber } from './WhoSees'

/** The numbers of a profile for a period, the user's own or someone's they follow. Null where unknown. */
export type ShownNumbers = {
  /** The days covered, for naming the period */
  days: { date: string }[]
  to: string
  /** From 0 to 1 */
  savingsRate: number | null
  amountSaved: number | null
  netWorth: number | null
  /** In percent */
  netWorthGrowth: number | null
  /** Of the shared accounts together */
  performance?: Returns | null
  /** Each investment account, the shared ones first */
  accounts: AccountPanel[]
}

type Props = {
  /** Missing while loading */
  numbers: ShownNumbers | undefined
  sharing: Sharing
  /** The user's own, where each says who sees it and can be changed, or only what's shared */
  view: 'own' | 'follower'
  /** Whose numbers they are, for screen readers */
  title: string
  /** Said when nothing is shared */
  nothingShared: string
}

type Card = { item: SharedNumber; name: string; value: ReactNode; tone?: string; detail: string }

/**
 * Each number with the period, and each investment account's holdings as shares. A follower sees only what's shared.
 */
export const NumbersView = ({ numbers, sharing, view, title, nothingShared }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const returnOf = useReturnOf()
  const periodName = usePeriodName(numbers?.days ?? [])
  const asFollower = view === 'follower'
  const performance = numbers?.performance ? returnOf(numbers.performance) : null
  const anyShared = numbers?.accounts.some(({ shared }) => shared) ?? false

  const cards: Card[] = numbers
    ? [
        {
          item: 'savingsRate',
          name: t('profile.savingsRate'),
          value: numbers.savingsRate === null ? '–' : format.share(numbers.savingsRate),
          detail: periodName,
        },
        {
          item: 'performance',
          name: t('profile.performance'),
          value: format.percentChange(performance),
          tone: toneOf(performance),
          detail: anyShared ? periodName : t('profile.noAccountShared'),
        },
        {
          item: 'netWorthGrowth',
          name: t('profile.netWorthGrowth'),
          value: format.percentChange(numbers.netWorthGrowth),
          detail: t('profile.netWorthGrowthDetail'),
        },
        {
          item: 'netWorth',
          name: t('profile.netWorth'),
          value: format.money(numbers.netWorth, 0),
          detail: currency,
        },
        {
          item: 'amountSaved',
          name: t('profile.amountSaved'),
          value: format.money(numbers.amountSaved, 0),
          detail: `${currency}, ${periodName.toLocaleLowerCase()}`,
        },
      ]
    : []
  const shown = asFollower ? cards.filter(({ item }) => sharing[item]) : cards
  const accounts = (numbers?.accounts ?? []).filter(({ shared }) => !asFollower || shared)

  return (
    <>
      <div className="flex items-center border-b px-4 py-2 desktop:px-7">
        <PeriodPicker />
      </div>
      {!numbers ? (
        <p className="border-b px-4 py-5 text-muted-foreground desktop:px-7">{t('profile.loading')}</p>
      ) : shown.length === 0 && accounts.length === 0 ? (
        <p className="border-b px-4 py-5 text-muted-foreground desktop:px-7">{nothingShared}</p>
      ) : (
        <>
          {shown.length > 0 && (
            // Every cell draws its left and top line, and the row hides the ones at its edges
            <div className="overflow-hidden border-b">
              <ul className={`-mt-px -ml-px grid ${columns[shown.length]}`} aria-label={title}>
                {shown.map(({ item, name, value, tone = '', detail }) => (
                  <li
                    key={item}
                    className="grid min-w-0 content-start gap-0.5 border-t border-l px-4 py-4 max-beside:last:odd:col-span-full desktop:px-7 desktop:py-5"
                  >
                    <span className="text-sm text-soft">{name}</span>
                    <span className={`text-[1.6rem] leading-tight font-medium tracking-tight desktop:text-3xl ${tone}`}>{value}</span>
                    <span className="text-sm text-muted-foreground">{detail}</span>
                    {!asFollower && <NumberBadge item={item} name={name} shared={sharing[item]} />}
                  </li>
                ))}
              </ul>
            </div>
          )}
          {accounts.length > 0 && (
            <div className="cells-flow desktop:*:basis-[calc(50%-1px)]">
              {accounts.map((account) => (
                <Account
                  key={account.id}
                  account={account}
                  asFollower={asFollower}
                  periodName={periodName}
                  returnsShared={sharing.performance}
                />
              ))}
            </div>
          )}
        </>
      )}
    </>
  )
}

const columns: Record<number, string> = {
  1: '',
  2: 'grid-cols-2',
  3: 'grid-cols-2 desktop:grid-cols-3',
  4: 'grid-cols-2 beside:grid-cols-4',
  5: 'grid-cols-2 beside:grid-cols-5',
}

type AccountProps = {
  account: AccountPanel
  asFollower: boolean
  periodName: string
  /** Followers see an account's return only when returns are shared */
  returnsShared: boolean
}

/**
 * One investment account: its return for the period and what it holds. Followers know it by its public name, and the
 * user by their own, with who sees it.
 */
const Account = ({ account, asFollower, periodName, returnsShared }: AccountProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  const performance = account.performance ? returnOf(account.performance) : null
  const showReturn = performance !== null && (!asFollower || returnsShared)
  const title = asFollower ? account.publicName : (account.ownName ?? account.publicName)
  const seenAs = !asFollower && account.shared && account.publicName !== account.ownName && t('profile.shownAs', { name: account.publicName })

  return (
    <Panel title={title} action={!asFollower && <AccountBadge account={account} />}>
      {(showReturn || seenAs) && (
        <p className="-mt-2 flex flex-wrap items-baseline gap-x-2">
          {showReturn && <span className={`text-lg font-semibold ${toneOf(performance)}`}>{format.percentChange(performance)}</span>}
          <span className="text-sm text-muted-foreground">
            {[showReturn && periodName.toLocaleLowerCase(), seenAs].filter(Boolean).join(', ')}
          </span>
        </p>
      )}
      {account.holdings === null ? (
        <p className="text-muted-foreground">{t('profile.holdingsUnknown')}</p>
      ) : account.holdings.length ? (
        <HoldingShares holdings={account.holdings} label={title} />
      ) : (
        <p className="text-muted-foreground">{t('profile.noHoldings')}</p>
      )}
    </Panel>
  )
}
