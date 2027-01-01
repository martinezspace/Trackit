import { ChevronDown } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useChosenAccounts } from '@/lib/choices'
import { useListedAccounts } from '@/lib/useListedAccounts'
import { AccountList } from './AccountList'
import { BankAccountList } from './BankAccountList'
import { Window } from './Window'

/** Says which accounts the page is about and opens the list of them, where the menu has no room for it. */
export const AccountChooser = ({ section }: { section: 'investments' | 'banking' }) => {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const accounts = useListedAccounts(section)
  const { chosen, all } = useChosenAccounts(accounts.map(({ id }) => id))
  const only = chosen.length === 1 ? accounts.find(({ id }) => id === chosen[0]) : undefined
  const List = section === 'banking' ? BankAccountList : AccountList
  const text = only?.name ?? (all ? t('accounts.all') : t('accounts.some', { count: chosen.length }))

  return (
    <>
      <button
        type="button"
        className="flex min-h-11 min-w-0 items-center gap-1.5 rounded-lg text-[1.05rem] font-semibold desktop:text-base"
        aria-haspopup="dialog"
        onClick={() => setOpen(true)}
      >
        <span className="max-w-44 truncate">{text}</span>
        <ChevronDown className="shrink-0 text-muted-foreground" size={17} aria-hidden />
      </button>
      {open && (
        <Window title={t('accounts.list')} onClose={() => setOpen(false)}>
          <List onChoose={() => setOpen(false)} />
        </Window>
      )}
    </>
  )
}
