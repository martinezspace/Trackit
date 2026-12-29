import { Plus } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Account } from '@/api/accounts'
import { useBonds, type BondPurchase } from '@/api/bonds'
import { ButtonLink } from '@/components/ButtonLink'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { useRateText } from '@/lib/bonds'
import { useFormat } from '@/lib/format'

/** The treasury bonds bought on an account, each with a window of its own. */
export const Bonds = ({ account }: { account: Account }) => {
  const { t } = useTranslation()
  const bonds = useBonds(account.id)

  return (
    <Panel title={t('bonds.list')}>
      <QueryState query={bonds}>
        {(loaded) =>
          loaded.length === 0 ? (
            <div className="grid justify-items-start gap-3">
              <p className="max-w-[60ch] text-muted-foreground">{t('bonds.empty')}</p>
              {account.active && (
                <ButtonLink to="bonds/new">
                  <Plus aria-hidden />
                  {t('bonds.add')}
                </ButtonLink>
              )}
            </div>
          ) : (
            <ul className="-mx-3 divide-y">
              {loaded.map((each) => (
                <li key={each.id} className="py-0.5">
                  <Purchase purchase={each} />
                </li>
              ))}
            </ul>
          )
        }
      </QueryState>
    </Panel>
  )
}

const Purchase = ({ purchase }: { purchase: BondPurchase }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rateText = useRateText()
  const { id, series, boughtOn, maturesOn, quantity, held, value, ratePct } = purchase

  return (
    <Link
      className="flex min-h-14 items-center justify-between gap-3.5 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
      to={`bonds/${id}`}
      preventScrollReset
    >
      <span className="min-w-0">
        <span className="block font-semibold">
          {series}
          {!format.hidden && ` × ${format.quantity(String(held || quantity))}`}
        </span>
        <span className="block text-sm text-muted-foreground">
          {t('bonds.boughtAndDue', { bought: format.date(boughtOn), due: format.date(maturesOn) })}
        </span>
      </span>
      <span className="shrink-0 text-right">
        {held === 0 ? (
          <span className="text-sm text-muted-foreground">{t('bonds.paidBack')}</span>
        ) : (
          <>
            <span className="block font-semibold">{format.money(value)}</span>
            <span className="block text-sm text-muted-foreground">{rateText(ratePct)}</span>
          </>
        )}
      </span>
    </Link>
  )
}
