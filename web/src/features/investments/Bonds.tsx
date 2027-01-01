import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Account } from '@/api/accounts'
import { useBonds, type BondPurchase } from '@/api/bonds'
import { ButtonLink } from '@/components/ButtonLink'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { useRateText } from '@/lib/bonds'
import { useFormat } from '@/lib/format'

type Props = {
  account: Account
  /** The colours of the circle's slices, by the instrument */
  colours?: Map<string, string>
}

/** The treasury bonds bought on an account, each with a window of its own. */
export const Bonds = ({ account, colours }: Props) => {
  const { t } = useTranslation()
  const bonds = useBonds(account.id)
  const [shown, setShown] = useState<'held' | 'paidBack'>('held')

  return (
    <section className="border-b px-4 pt-3 pb-5 desktop:px-7" aria-label={t('bonds.list')} data-tour="holdings">
      <QueryState query={bonds}>
        {(loaded) => {
          if (loaded.length === 0) {
            return (
              <div className="grid justify-items-start gap-3 py-3">
                <p className="max-w-[60ch] text-soft">{t('bonds.empty')}</p>
                {account.active && (
                  <ButtonLink to={`/investments/accounts/${account.id}/bonds/new`}>
                    <Plus aria-hidden />
                    {t('bonds.add')}
                  </ButtonLink>
                )}
              </div>
            )
          }
          const held = loaded.filter((each) => each.held > 0)
          const paidBack = loaded.filter((each) => each.held === 0)
          const chosen = held.length === 0 ? paidBack : paidBack.length === 0 || shown === 'held' ? held : paidBack
          return (
            <>
              {held.length > 0 && paidBack.length > 0 && (
                <SegmentedControl
                  label={t('bonds.list')}
                  options={[
                    { value: 'held', text: t('bonds.held') },
                    { value: 'paidBack', text: t('bonds.paidBack') },
                  ]}
                  value={shown}
                  onChange={setShown}
                />
              )}
              <table className="w-full border-separate border-spacing-0">
                <thead className="text-sm text-muted-foreground max-desktop:sr-only [&_th]:border-b [&_th]:font-normal">
                  <tr className="h-10">
                    <th className="text-left" scope="col">
                      {t('bonds.title')}
                    </th>
                    <th className="w-30 text-right" scope="col">
                      {t('bonds.rateNow')}
                    </th>
                    <th className="w-32 text-right" scope="col">
                      {t('bonds.boughtOn')}
                    </th>
                    <th className="w-32 text-right" scope="col">
                      {t('bonds.due')}
                    </th>
                    <th className="w-32 text-right" scope="col">
                      {t('investments.value')}
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {chosen.map((each) => (
                    <Purchase key={each.id} accountId={account.id} purchase={each} colour={colours?.get(each.instrumentId)} />
                  ))}
                </tbody>
              </table>
            </>
          )
        }}
      </QueryState>
    </section>
  )
}

const Purchase = ({ accountId, purchase, colour }: { accountId: string; purchase: BondPurchase; colour?: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rateText = useRateText()
  const { id, series, boughtOn, maturesOn, quantity, held, value, ratePct } = purchase
  const isOver = held === 0

  return (
    <tr className="relative transition-colors hover:bg-accent [&>td]:h-13 [&>td]:border-b [&>td]:py-1.5">
      <td className="leading-snug">
        <span className="flex items-center gap-3">
          {colour && <span className="h-6.5 w-1 shrink-0 rounded-sm" style={{ background: colour }} aria-hidden />}
          <span>
            <Link
              className="font-medium after:absolute after:inset-0"
              to={`/investments/accounts/${accountId}/bonds/${id}`}
              preventScrollReset
            >
              {series}
              {!format.hidden && ` × ${format.quantity(String(held || quantity))}`}
            </Link>
            <span className="block text-sm text-muted-foreground desktop:hidden">
              {t('bonds.boughtAndDue', { bought: format.date(boughtOn), due: format.date(maturesOn) })}
            </span>
          </span>
        </span>
      </td>
      <td className="text-right text-muted-foreground max-desktop:hidden">{!isOver && rateText(ratePct)}</td>
      <td className="text-right text-muted-foreground max-desktop:hidden">{format.date(boughtOn)}</td>
      <td className="text-right text-muted-foreground max-desktop:hidden">{format.date(maturesOn)}</td>
      <td className="pl-3 text-right leading-snug whitespace-nowrap">
        {isOver ? (
          <span className="text-sm text-muted-foreground">{t('bonds.paidBack')}</span>
        ) : (
          <>
            <span className="block font-semibold">{format.money(value)}</span>
            <span className="block text-sm text-muted-foreground desktop:hidden">{rateText(ratePct)}</span>
          </>
        )}
      </td>
    </tr>
  )
}
