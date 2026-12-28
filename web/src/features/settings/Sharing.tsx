import { Eye } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useAccounts, type Account } from '@/api/accounts'
import { usePeople, usePersonAction, useProfile, useShareAccount, useStopSharingAccount, useUpdateSharing, type SharedAccount } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Switch } from '@/components/Switch'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { publicNameOf } from '@/lib/accountNames'
import { useMainCurrency } from '@/lib/mainCurrency'
import { sharingItems } from '@/lib/sharing'
import { row } from './row'

/** What followers see, and who is blocked */
export const Sharing = () => (
  <>
    <SharingPanel />
    <BlockedPeople />
  </>
)

/** What followers see, one switch each, saved as soon as it's flipped. Needs a profile first. */
const SharingPanel = () => {
  const { t } = useTranslation()
  const currency = useMainCurrency()
  const profile = useProfile()
  const update = useUpdateSharing()

  return (
    <Panel
      title={t('settings.whatFollowersSee')}
      action={
        profile.data && (
          <ButtonLink variant="ghost" className="text-primary" to="/profile?view=follower">
            <Eye aria-hidden />
            {t('profile.viewAsFollower')}
          </ButtonLink>
        )
      }
    >
      <QueryState query={profile}>
        {(found) =>
          found ? (
            <>
              <ul className="divide-y">
                {sharingItems.map((item) => (
                  <li key={item} className={`${row} py-1`}>
                    <span className="grid">
                      {t(`settings.share.${item}`)}
                      <span className="text-sm font-normal text-muted-foreground">
                        {t(`settings.share.${item}Hint`, { currency })}
                      </span>
                    </span>
                    <Switch
                      label={t(`settings.share.${item}`)}
                      checked={found.sharing[item]}
                      disabled={update.isPending}
                      onChange={(checked) => update.mutate({ [item]: checked })}
                    />
                  </li>
                ))}
              </ul>
              <ErrorMessage error={update.error} />
              <SharedAccounts shared={found.accounts} />
              <p className="text-sm text-muted-foreground">{t('settings.neverShared')}</p>
            </>
          ) : (
            <div className="grid gap-3">
              <p className="text-muted-foreground">{t('settings.makeProfileFirst')}</p>
              <ButtonLink className="justify-self-start" to="/profile">
                {t('profile.makeTitle')}
              </ButtonLink>
            </div>
          )
        }
      </QueryState>
    </Panel>
  )
}

/**
 * Each open investment account, shared with followers or not. A new one isn't until the user says so. Followers know
 * a shared one by the public name it's given here, else by its kind and broker, never by the user's own name for it.
 */
const SharedAccounts = ({ shared }: { shared: SharedAccount[] }) => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  return (
    <div className="mt-2 grid gap-1 border-t pt-4">
      <h3 className="font-semibold">{t('settings.sharedAccounts')}</h3>
      <p className="text-sm text-muted-foreground">{t('settings.sharedAccountsHint')}</p>
      <QueryState query={accounts}>
        {(found) =>
          found.length ? (
            <ul className="divide-y" aria-label={t('settings.sharedAccounts')}>
              {found.map((account) => (
                <SharedAccountRow
                  key={account.id}
                  account={account}
                  shared={shared.find(({ accountId }) => accountId === account.id)}
                />
              ))}
            </ul>
          ) : (
            <p className="text-muted-foreground">{t('settings.noInvestmentAccounts')}</p>
          )
        }
      </QueryState>
    </div>
  )
}

const SharedAccountRow = ({ account, shared }: { account: Account; shared?: SharedAccount }) => {
  const { t } = useTranslation()
  const share = useShareAccount()
  const stop = useStopSharingAccount()
  const saved = shared?.publicName ?? ''
  const [name, setName] = useState(saved)
  const kindAndBroker = publicNameOf(t, { accountType: account.accountType, broker: account.brokerName })
  const busy = share.isPending || stop.isPending

  return (
    <li className="grid gap-2 pb-3">
      <div className={row}>
        <span className="grid">
          {account.displayName}
          <span className="text-sm font-normal text-muted-foreground">
            {shared ? t('settings.seenAs', { name: saved || kindAndBroker }) : t('settings.notShared')}
          </span>
        </span>
        <Switch
          label={t('settings.shareAccount', { name: account.displayName })}
          checked={!!shared}
          disabled={busy}
          onChange={(checked) =>
            checked ? share.mutate({ accountId: account.id, publicName: name.trim() || null }) : stop.mutate(account.id)
          }
        />
      </div>
      {shared && (
        <form
          className="flex flex-wrap items-center gap-2"
          onSubmit={(event) => {
            event.preventDefault()
            share.mutate({ accountId: account.id, publicName: name.trim() || null })
          }}
        >
          <Input
            className="min-w-0 flex-1"
            maxLength={40}
            aria-label={t('settings.publicName', { name: account.displayName })}
            placeholder={kindAndBroker}
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
          {name.trim() !== saved && (
            <Button type="submit" variant="outline" disabled={busy}>
              {t('settings.save')}
            </Button>
          )}
        </form>
      )}
      <ErrorMessage error={share.error ?? stop.error} />
    </li>
  )
}

/** Blocking hides people both ways, so this is the only place they're listed. Shown only when there are some. */
const BlockedPeople = () => {
  const { t } = useTranslation()
  const blocked = usePeople('blocked').data ?? []
  const unblock = usePersonAction()
  if (!blocked.length) return null

  return (
    <Panel title={t('settings.blocked')}>
      <p className="text-sm text-muted-foreground">{t('settings.blockedHint')}</p>
      <ul className="divide-y">
        {blocked.map((person) => (
          <li key={person.userId} className={`${row} py-1`}>
            <span className="grid min-w-0">
              <span className="truncate font-semibold">{person.displayName}</span>
              <span className="text-sm text-muted-foreground">@{person.handle}</span>
            </span>
            <Button
              variant="outline"
              disabled={unblock.isPending}
              onClick={() => unblock.mutate({ action: 'unblock', person })}
              aria-label={t('settings.unblockPerson', { name: person.displayName })}
            >
              {t('settings.unblock')}
            </Button>
          </li>
        ))}
      </ul>
      <ErrorMessage error={unblock.error} />
    </Panel>
  )
}
