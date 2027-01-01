import { Plus, Upload } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate } from 'react-router'
import { pageWithAccounts, useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'

export type AccountRow = {
  id: string
  name: string
  logo: ReactNode
  value: string | null
  /** What's wrong with it, said with a dot after its name */
  problem?: string
}

type Props = {
  section: 'investments' | 'banking'
  accounts: AccountRow[]
  total: string | null
  /** Given where the list opens over the page and closes when one is chosen. It's bigger there, for a finger. */
  onChoose?: () => void
}

const addresses = {
  investments: { add: '/investments/accounts/new', addText: 'accounts.add', import: '/investments/import' },
  banking: { add: '/banking/connect', addText: 'banking.addAccount', import: '/banking/import' },
} as const

/**
 * A section's accounts with what they're worth today. The ticked ones are what the page shows. Choosing one shows only
 * that account, and its checkbox adds it to the others or takes it away. The menu has no room for logos too.
 */
export const AccountRows = ({ section, accounts, total, onChoose }: Props) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const format = useFormat()
  const page = `/${section}`
  const onPage = pageWithAccounts(useLocation().pathname)?.startsWith(page) ?? false
  const { chosen: chosenHere, all: allHere, linkTo, linkToToggled } = useChosenAccounts(accounts.map(({ id }) => id))
  const all = onPage ? allHere : true
  const chosen = onPage ? chosenHere : accounts.map(({ id }) => id)
  // From another page, the list leads to its own section
  const to = (ids: string[]) => (onPage ? linkTo(ids) : linkTo(ids, page))
  const inMenu = !onChoose

  const row = `group/row relative flex min-w-0 items-center rounded-lg transition-colors hover:bg-accent has-aria-[current]:bg-secondary has-aria-[current]:font-semibold ${inMenu ? 'min-h-10' : 'min-h-13'}`
  const link = 'flex min-w-0 flex-1 items-center gap-2 self-stretch px-2'
  const amount = 'ml-auto pl-2 text-sm font-normal text-muted-foreground'
  const action = `flex items-center gap-2.5 rounded-lg px-2.5 font-medium text-primary hover:bg-accent ${inMenu ? 'min-h-10' : 'min-h-12'}`

  return (
    <div className="grid grid-cols-1 gap-0.5">
      {accounts.length > 1 && (
        <div className={row}>
          <Link className={`${link} ${inMenu ? 'pl-2' : 'pl-3.5'}`} to={to([])} aria-current={onPage && all ? 'true' : undefined} onClick={onChoose}>
            <span className="truncate">{t('accounts.all')}</span> <span className={amount}>{format.money(total, 0)}</span>
          </Link>
        </div>
      )}
      <ul className="grid grid-cols-1 gap-0.5">
        {accounts.map(({ id, name, logo, value, problem }) => {
          const isChosen = onPage && chosen.includes(id) && (!all || accounts.length === 1)
          return (
            <li key={id} className={row}>
              {accounts.length > 1 && (
                <label className={`grid shrink-0 cursor-pointer place-items-center self-stretch ${inMenu ? 'w-8' : 'w-11'}`}>
                  <input
                    type="checkbox"
                    className={`cursor-pointer accent-primary ${inMenu ? 'size-4' : 'size-4.5'}`}
                    checked={chosen.includes(id)}
                    aria-label={t('accounts.include', { account: name })}
                    onChange={() =>
                      navigate(onPage ? linkToToggled(id) : to(chosen.filter((each) => each !== id)), {
                        preventScrollReset: true,
                      })
                    }
                  />
                </label>
              )}
              <Link
                className={`${link} ${accounts.length > 1 ? 'pl-0' : ''} ${chosen.includes(id) ? '' : 'text-muted-foreground'}`}
                to={to([id])}
                aria-current={isChosen ? 'true' : undefined}
                onClick={onChoose}
              >
                {!inMenu && logo}
                <span className="truncate" title={inMenu ? name : undefined}>
                  {name}
                </span>
                {problem && (
                  <span className="size-2 shrink-0 rounded-full bg-primary" title={problem}>
                    <span className="sr-only">, {problem}</span>
                  </span>
                )}{' '}
                <span className={amount}>{format.money(value, 0)}</span>
              </Link>
            </li>
          )
        })}
      </ul>
      <Link className={action} to={addresses[section].add} onClick={onChoose}>
        <Plus className="shrink-0" size={17} aria-hidden />
        {t(addresses[section].addText)}
      </Link>
      {/* Bigger screens have it as a button above the page */}
      {!inMenu && accounts.length > 0 && (
        <Link className={`${action} desktop:hidden`} to={addresses[section].import} onClick={onChoose}>
          <Upload className="shrink-0" size={17} aria-hidden />
          {t('nav.import')}
        </Link>
      )}
    </div>
  )
}
