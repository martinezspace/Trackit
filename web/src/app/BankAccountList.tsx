import { Landmark } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate } from 'react-router'
import { useBankAccounts, useBankSummary } from '@/api/banking'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'

const row = 'flex items-center rounded-r-lg transition-colors hover:bg-accent'
const chosenRow = 'bg-accent shadow-[inset_3px_0_var(--primary)]'

const today = () => new Date().toLocaleDateString('sv')

/** The open bank accounts with today's balance in the main currency. The name shows only that one, the checkbox adds more. */
export const BankAccountList = ({ onChoose }: { onChoose?: () => void }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const format = useFormat()
  const accounts = openInOrder(useBankAccounts().data ?? [])
  const onPage = useLocation().pathname.startsWith('/banking')
  const { chosen: chosenHere, all: allHere, linkTo, linkToToggled } = useChosenAccounts(accounts.map(({ id }) => id))
  const chosen = onPage ? chosenHere : accounts.map(({ id }) => id)
  const all = onPage ? allHere : true
  // From another page, the list leads to Banking
  const to = (ids: string[]) => (onPage ? linkTo(ids) : linkTo(ids, '/banking'))
  // Only balances: a period of one day has no flows worth fetching
  const day = today()
  const balances = useBankSummary([], day, day).data
  const balanceOf = (accountId: string) =>
    balances?.accounts.find((each) => each.accountId === accountId)?.balance ?? null
  const total = accounts.length
    ? accounts.reduce<number | null>((sum, { id }) => {
        const balance = balanceOf(id)
        return sum === null || balance === null ? null : sum + Number(balance)
      }, 0)
    : null

  return (
    <div className="grid grid-cols-1 gap-0.5">
      {accounts.length > 1 && (
        <Link
          className={`${row} min-h-11 justify-between pr-11 pl-3 ${onPage && all ? chosenRow : ''}`}
          to={to([])}
          aria-current={onPage && all ? 'true' : undefined}
          onClick={onChoose}
        >
          <span className="font-medium">{t('accounts.all')}</span>
          <span className="text-sm text-muted-foreground">{format.money(balances ? total : null, 0)}</span>
        </Link>
      )}
      <ul className="grid grid-cols-1 gap-0.5">
        {accounts.map((account) => {
          const name = bankAccountName(account)
          const isChosen = onPage && chosen.includes(account.id) && (!all || accounts.length === 1)
          return (
            <li key={account.id} className={`${row} ${isChosen ? chosenRow : ''}`}>
              <Link
                className="flex min-h-11 min-w-0 flex-1 items-center gap-2.5 pl-3"
                to={to([account.id])}
                aria-current={isChosen ? 'true' : undefined}
                onClick={onChoose}
              >
                <span className="grid size-6 shrink-0 place-items-center rounded-md bg-muted text-muted-foreground">
                  <Landmark size={14} aria-hidden />
                </span>
                <span className="flex-1 truncate font-medium">{name}</span>
                <span className="text-sm text-muted-foreground">{format.money(balanceOf(account.id), 0)}</span>
              </Link>
              {accounts.length > 1 ? (
                <label className="grid size-11 cursor-pointer place-items-center">
                  <input
                    type="checkbox"
                    className="size-4.5 cursor-pointer accent-muted-foreground"
                    checked={chosen.includes(account.id)}
                    aria-label={t('accounts.include', { account: name })}
                    onChange={() =>
                      navigate(onPage ? linkToToggled(account.id) : to(chosen.filter((id) => id !== account.id)), {
                        preventScrollReset: true,
                      })
                    }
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
        to="/banking/connect"
        onClick={onChoose}
      >
        {t('banking.addAccount')}
      </Link>
    </div>
  )
}
