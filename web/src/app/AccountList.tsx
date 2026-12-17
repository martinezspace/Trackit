import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { usePortfolio } from '@/api/portfolio'
import { BrokerLogo } from '@/components/BrokerLogo'
import { pageWithAccounts, useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'

const row = 'flex items-center rounded-r-lg transition-colors hover:bg-accent'
const chosenRow = 'bg-accent shadow-[inset_3px_0_var(--primary)]'

/** The investment accounts with what they're worth today. The name shows only that account, the checkbox combines several. */
export const AccountList = ({ onChoose }: { onChoose?: () => void }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const format = useFormat()
  const onPage = pageWithAccounts(useLocation().pathname) !== undefined

  const accounts = useAccounts().data ?? []
  const { chosen, all, linkTo, linkToToggled } = useChosenAccounts(accounts.map(({ id }) => id))
  const today = usePortfolio([], datesOf('1D')).data
  const valueOf = (accountId: string) =>
    today?.accounts.find((each) => each.accountId === accountId)?.performance.value ?? null

  return (
    <div className="grid grid-cols-1 gap-0.5">
      {accounts.length > 1 && (
        <Link
          className={`${row} min-h-11 justify-between pr-11 pl-3 ${onPage && all ? chosenRow : ''}`}
          to={linkTo([])}
          aria-current={onPage && all ? 'true' : undefined}
          onClick={onChoose}
        >
          <span className="font-medium">{t('accounts.all')}</span>
          <span className="text-sm text-muted-foreground">{format.money(today?.performance.value ?? null, 0)}</span>
        </Link>
      )}
      <ul className="grid grid-cols-1 gap-0.5">
        {accounts.map(({ id, displayName, brokerName }) => {
          const isChosen = onPage && chosen.includes(id) && (!all || accounts.length === 1)
          return (
            <li key={id} className={`${row} ${isChosen ? chosenRow : ''}`}>
              <Link
                className="flex min-h-11 min-w-0 flex-1 items-center gap-2.5 pl-3"
                to={linkTo([id])}
                aria-current={isChosen ? 'true' : undefined}
                onClick={onChoose}
              >
                <BrokerLogo name={brokerName} small />
                <span className="flex-1 truncate font-medium">{displayName}</span>
                <span className="text-sm text-muted-foreground">{format.money(valueOf(id), 0)}</span>
              </Link>
              {accounts.length > 1 ? (
                <label className="grid size-11 cursor-pointer place-items-center">
                  <input
                    type="checkbox"
                    className="size-4.5 cursor-pointer accent-muted-foreground"
                    checked={chosen.includes(id)}
                    aria-label={t('accounts.include', { account: displayName })}
                    onChange={() => navigate(linkToToggled(id), { preventScrollReset: true })}
                  />
                </label>
              ) : (
                <span className="w-3" />
              )}
            </li>
          )
        })}
      </ul>
      <Link
        className="flex min-h-11 items-center rounded-lg px-3 font-semibold text-primary hover:underline"
        to="/investments/accounts/new"
        onClick={onChoose}
      >
        {t('accounts.add')}
      </Link>
    </div>
  )
}
