import { useTranslation } from 'react-i18next'
import { usePortfolio } from '@/api/portfolio'
import { Bar } from '@/components/Bar'
import { Panel } from '@/components/Panel'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'

type Part = { name: string; share: number }

type Props = { instrumentId: string; accountName: (id: string) => string }

/** How big a part of everything the user invests it is, and of each account that holds it. As of today. */
export const ShareOfAll = ({ instrumentId, accountName }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  // The menu asks for the same
  const portfolio = usePortfolio([], datesOf('1D')).data
  if (!portfolio) return null

  const holding = portfolio.accounts.flatMap(({ accountId, holdings, performance }) => {
    const held = holdings.find((each) => each.instrumentId === instrumentId)?.performance.value
    return held ? [{ accountId, held: Number(held), all: Number(performance.value) }] : []
  })
  const total = Number(portfolio.performance.value)
  if (holding.length === 0 || total <= 0) return null
  const parts: Part[] = [
    { name: t('instruments.ofEverything'), share: holding.reduce((sum, { held }) => sum + held, 0) / total },
    // With one account, both are the same
    ...(portfolio.accounts.length > 1
      ? holding.map(({ accountId, held, all }) => ({ name: t('instruments.ofAccount', { account: accountName(accountId) }), share: held / all }))
      : []),
  ]

  return (
    <Panel title={t('instruments.inInvestments')}>
      <ul className="grid gap-3.5">
        {parts.map(({ name, share }) => (
          <li key={name} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4">
            <span className="mb-1 font-medium break-words">{name}</span>
            <span className="row-span-2 font-semibold">{format.share(share)}</span>
            <Bar share={share} />
          </li>
        ))}
      </ul>
    </Panel>
  )
}
