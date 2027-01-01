import { ChevronDown, X } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { pageWithAccounts, useChosenAccounts } from '@/lib/choices'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { useListedAccounts } from '@/lib/useListedAccounts'
import { AccountList } from './AccountList'
import { BankAccountList } from './BankAccountList'
import { Popover, PopoverContent, PopoverTrigger } from './ui/popover'
import { Window } from './Window'

/**
 * Says which accounts the page is about, and opens the list of them. It stands out while that's not all of them, so that
 * nobody takes a part for everything.
 */
export const AccountChooser = ({ section }: { section: 'investments' | 'banking' }) => {
  const { t } = useTranslation()
  const isDesktop = useIsDesktop()
  const [open, setOpen] = useState(false)
  const accounts = useListedAccounts(section)
  const { chosen, all, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  // Such as the budget, which is about all of them whatever is chosen on the pages next to it
  const follows = pageWithAccounts(useLocation().pathname) !== undefined
  if (accounts.length === 0) return null
  if (!follows) return <span className="whitespace-nowrap text-muted-foreground">{t('accounts.all')}</span>

  const only = chosen.length === 1 ? accounts.find(({ id }) => id === chosen[0]) : undefined
  const isPart = !all
  const List = section === 'banking' ? BankAccountList : AccountList
  const text = only?.name ?? (all ? t('accounts.all') : t('accounts.someOf', { shown: chosen.length, all: accounts.length }))
  const button = `flex min-h-11 min-w-0 items-center gap-1.5 rounded-lg font-semibold transition-colors desktop:min-h-9 ${isPart ? 'bg-warm px-2.5 hover:bg-accent' : 'desktop:-mx-2 desktop:px-2 desktop:hover:bg-accent'}`
  const content = (
    <>
      <span className="max-w-40 truncate">{text}</span>
      <ChevronDown className="shrink-0 text-muted-foreground" size={17} aria-hidden />
    </>
  )

  if (!isDesktop) {
    return (
      <>
        <button type="button" className={`${button} text-[1.05rem]`} aria-haspopup="dialog" onClick={() => setOpen(true)}>
          {content}
        </button>
        {open && (
          <Window title={t('accounts.list')} onClose={() => setOpen(false)}>
            <List onChoose={() => setOpen(false)} />
          </Window>
        )}
      </>
    )
  }
  return (
    <div className="flex items-center gap-0.5">
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger className={button} title={t('accounts.list')}>
          {content}
        </PopoverTrigger>
        <PopoverContent className="w-84 p-2" align="start" aria-label={t('accounts.list')}>
          <List onChoose={() => setOpen(false)} />
        </PopoverContent>
      </Popover>
      {isPart && (
        <Link
          className="grid size-9 place-items-center rounded-lg text-muted-foreground transition-colors hover:bg-accent hover:text-foreground"
          to={linkTo([])}
          aria-label={t('accounts.showAll')}
          title={t('accounts.showAll')}
          preventScrollReset
        >
          <X size={17} aria-hidden />
        </Link>
      )}
    </div>
  )
}
