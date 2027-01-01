import { Banknote, Lock, Target, TrendingUp } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useBankAccounts, useBankBalances } from '@/api/banking'
import { useIncome } from '@/api/income'
import { usePortfolio } from '@/api/portfolio'
import { ListRow } from '@/components/ListRow'
import { Panel } from '@/components/Panel'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { monthsInARow, passedOn } from '@/lib/milestones'
import { today, withBanks } from '@/lib/netWorth'

/** What there is to be glad about, only for the user: followers never see it. Nothing until there is something. */
export const Milestones = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const income = useIncome([], Number(today().slice(0, 4))).data
  const portfolio = usePortfolio([], {}).data
  const hasBanks = (useBankAccounts().data ?? []).length > 0
  const first = portfolio?.days[0]?.date ?? today()
  const balances = useBankBalances(first, portfolio?.days.at(-1)?.date ?? today()).data
  // Without the banks' part it would name a wrong number
  const netWorth = portfolio && (!hasBanks || balances) ? withBanks(portfolio, hasBanks ? balances : undefined) : undefined

  const passed = netWorth && passedOn(netWorth.days)
  const inARow = portfolio ? monthsInARow(portfolio.days) : 0
  const dividends = Number(income?.dividends ?? 0)
  const best = income?.months.toSorted((a, b) => Number(b.dividends ?? 0) - Number(a.dividends ?? 0))[0]

  const rows: { icon: ReactNode; name: string; detail?: string }[] = [
    ...(dividends > 0
      ? [{
          icon: <Banknote size={18} aria-hidden />,
          name: t('profile.dividendsThisYear', { amount: format.money(income!.dividends), currency }),
          detail: best && t('profile.mostIn', { month: format.monthAndYear(`${best.month}-01`) }),
        }]
      : []),
    ...(passed
      ? [{ icon: <Target size={18} aria-hidden />, name: t('profile.passed', { amount: format.money(passed.mark, 0), currency }), detail: format.date(passed.date) }]
      : []),
    ...(inARow >= 3
      ? [{
          icon: <TrendingUp size={18} aria-hidden />,
          name: t('profile.inARow', { count: inARow }),
          detail: t('profile.investingSince', { month: format.monthAndYear(first) }),
        }]
      : []),
  ]
  if (!rows.length) return null

  return (
    <Panel
      title={t('profile.milestones')}
      action={
        <span className="inline-flex items-center gap-1.5 text-sm text-muted-foreground">
          <Lock size={15} aria-hidden />
          {t('profile.onlyYou')}
        </span>
      }
    >
      <ul className="divide-y">
        {rows.map(({ icon, name, detail }) => (
          <ListRow
            key={name}
            icon={<span className="grid size-9 shrink-0 place-items-center rounded-full bg-secondary text-soft">{icon}</span>}
            name={name}
            detail={detail}
          />
        ))}
      </ul>
    </Panel>
  )
}
