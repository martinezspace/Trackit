import { ChevronDown } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { useChosenAccounts } from '@/lib/choices'
import { AccountList } from './AccountList'

/** On a phone, the account list opens from the top bar. */
export const AccountChooser = () => {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const accounts = useAccounts().data ?? []
  const { chosen, all } = useChosenAccounts(accounts.map(({ id }) => id))
  const only = chosen.length === 1 ? accounts.find(({ id }) => id === chosen[0]) : undefined

  const text = () => {
    if (only) return only.displayName
    return all ? t('accounts.all') : t('accounts.some', { count: chosen.length })
  }

  return (
    <>
      <Button variant="outline" className="max-w-56 px-3" onClick={() => setOpen(true)}>
        <span className="truncate">{text()}</span>
        <ChevronDown aria-hidden />
      </Button>
      {open && (
        <Window title={t('accounts.list')} onClose={() => setOpen(false)}>
          <AccountList onChoose={() => setOpen(false)} />
        </Window>
      )}
    </>
  )
}
