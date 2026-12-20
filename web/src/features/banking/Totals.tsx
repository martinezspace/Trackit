import { useTranslation } from 'react-i18next'
import type { SummaryFlow } from '@/api/banking'
import { useFormat } from '@/lib/format'
import type { BankPeriod } from './month'
import { changeOf, totalsOf } from './summary'
import { usePeriodBeforeName } from './usePeriodBeforeName'

type Props = { flows: SummaryFlow[]; before: SummaryFlow[] | undefined; period: BankPeriod }

const Tile = ({ name, value, tone, note }: { name: string; value: string; tone?: string; note?: string }) => (
  <div className="grid content-start gap-1 rounded-xl bg-card px-4 py-3.5 desktop:px-5 desktop:py-4">
    <dt className="text-sm text-muted-foreground">{name}</dt>
    <dd className={`text-2xl font-medium tracking-tight tabular-nums ${tone ?? ''}`}>{value}</dd>
    {note && <dd className="text-sm text-muted-foreground">{note}</dd>}
  </div>
)

/** Income, spending, what was saved and what went into investments in the period, next to the one before. */
export const Totals = ({ flows, before, period }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const now = totalsOf(flows)
  const then = before && totalsOf(before)
  const previous = usePeriodBeforeName(period)
  const spentChange = then ? changeOf(then.spent, now.spent) : null

  return (
    <dl className="grid grid-cols-2 gap-3.5 desktop:grid-cols-4 desktop:gap-5" aria-label={t('banking.totals')}>
      <Tile
        name={t('banking.income')}
        value={format.money(now.income)}
        note={then && t('banking.inPeriod', { amount: format.money(then.income, 0), period: previous })}
      />
      <Tile
        name={t('banking.spent')}
        value={format.money(now.spent)}
        note={
          !then
            ? undefined
            : spentChange === null
              ? t('banking.inPeriod', { amount: format.money(then.spent, 0), period: previous })
              : t('banking.versus', { change: format.percentChange(spentChange * 100), period: previous })
        }
      />
      <Tile
        name={t('banking.saved')}
        value={format.money(now.saved)}
        tone={now.saved === null ? undefined : now.saved >= 0 ? 'text-profit' : 'text-loss'}
        note={now.rate === null ? undefined : t('banking.savingsRateOf', { rate: format.share(now.rate) })}
      />
      <Tile name={t('banking.invested')} value={format.money(now.invested)} note={t('banking.investedNote')} />
    </dl>
  )
}
