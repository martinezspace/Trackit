import { ChevronDown, Lock, Users } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useProfile, useShareAccount, useStopSharingAccount, useUpdateSharing, type Sharing } from '@/api/social'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Hint } from '@/components/Hint'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useMainCurrency } from '@/lib/mainCurrency'
import type { AccountPanel } from './numbers'

export type SharedNumber = Exclude<keyof Sharing, 'portfolioInPosts'>

/** Followers, or only the user. Pressing it asks who should. */
const Badge = ({ name, shared, onClick }: { name: string; shared: boolean; onClick: () => void }) => {
  const { t } = useTranslation()
  const who = t(shared ? 'profile.followersSee' : 'profile.onlyYou')
  return (
    <button
      type="button"
      className="group -mx-2 -my-1.5 inline-flex min-h-11 items-center gap-1.5 justify-self-start rounded-lg px-2 text-sm text-muted-foreground transition-colors hover:bg-accent hover:text-foreground desktop:min-h-8"
      aria-label={t('profile.whoSeesNow', { name, who })}
      onClick={onClick}
    >
      {shared ? <Users className="text-primary" size={15} aria-hidden /> : <Lock size={15} aria-hidden />}
      {who}
      <ChevronDown className="-ml-0.5 opacity-60" size={14} aria-hidden />
    </button>
  )
}

/** Who sees one of the numbers */
export const NumberBadge = ({ item, name, shared }: { item: SharedNumber; name: string; shared: boolean }) => {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const update = useUpdateSharing()
  const isAmount = item === 'netWorth' || item === 'amountSaved'
  const currency = useMainCurrency()

  return (
    <>
      <Badge name={name} shared={shared} onClick={() => setOpen(true)} />
      {open && (
        <Window title={t(`profile.whoSees.${item}`)} onClose={() => setOpen(false)}>
          <Choices
            shared={update.isPending ? (update.variables[item] ?? shared) : shared}
            disabled={update.isPending}
            onChange={(chosen) => update.mutate({ [item]: chosen })}
          />
          <Hint icon={isAmount ? Users : Lock}>{t(isAmount ? 'profile.itsAnAmount' : 'profile.onlyPercent', { currency })}</Hint>
          <ErrorMessage error={update.error} />
          <WindowActions>
            <Button onClick={() => setOpen(false)}>{t('profile.done')}</Button>
          </WindowActions>
        </Window>
      )}
    </>
  )
}

/** Who sees one of the investment accounts, and what they call it */
export const AccountBadge = ({ account }: { account: AccountPanel }) => {
  const [open, setOpen] = useState(false)
  return (
    <>
      <Badge name={account.ownName!} shared={account.shared} onClick={() => setOpen(true)} />
      {open && <AccountWindow account={account} onClose={() => setOpen(false)} />}
    </>
  )
}

const AccountWindow = ({ account, onClose }: { account: AccountPanel; onClose: () => void }) => {
  const { t } = useTranslation()
  const profile = useProfile().data
  const saved = profile?.accounts.find(({ accountId }) => accountId === account.id)?.publicName ?? ''
  const [shared, setShared] = useState(account.shared)
  const [name, setName] = useState(saved)
  const share = useShareAccount()
  const stop = useStopSharingAccount()
  const changed = shared !== account.shared || (shared && name.trim() !== saved)

  const save = () => {
    if (!changed) onClose()
    else if (shared) share.mutate({ accountId: account.id, publicName: name.trim() || null }, { onSuccess: onClose })
    else stop.mutate(account.id, { onSuccess: onClose })
  }

  return (
    <Window title={t('profile.whoSeesAccount', { name: account.ownName })} onClose={onClose}>
      <form
        className="grid gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          save()
        }}
      >
        <Choices shared={shared} onChange={setShared} />
        {shared && (
          <Field label={t('profile.publicName')} hint={t('profile.publicNameHint', { name: account.kindAndBroker })}>
            {(ids) => (
              <Input {...ids} maxLength={40} placeholder={account.kindAndBroker} value={name} onChange={(event) => setName(event.target.value)} />
            )}
          </Field>
        )}
        <Hint icon={Lock}>{t('profile.accountHint')}</Hint>
        <ErrorMessage error={share.error ?? stop.error} />
        <WindowActions onCancel={onClose}>
          <Button type="submit" disabled={share.isPending || stop.isPending}>
            {t('profile.save')}
          </Button>
        </WindowActions>
      </form>
    </Window>
  )
}

type ChoicesProps = { shared: boolean; onChange: (shared: boolean) => void; disabled?: boolean }

const Choices = ({ shared, onChange, disabled }: ChoicesProps): ReactNode => {
  const { t } = useTranslation()
  const followers = useProfile().data?.followers ?? 0
  return (
    <fieldset className="grid gap-2.5" disabled={disabled}>
      <legend className="sr-only">{t('profile.whoCanSee')}</legend>
      <ChoiceTile
        name="who"
        checked={shared}
        onChange={() => onChange(true)}
        title={t('profile.followersSee')}
        subtitle={t('profile.peopleYouAccepted', { count: followers })}
      />
      <ChoiceTile name="who" checked={!shared} onChange={() => onChange(false)} title={t('profile.onlyYou')} subtitle={t('profile.disappears')} />
    </fieldset>
  )
}
