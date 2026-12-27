import { ChevronRight, Eye, Landmark, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { useBankAccounts, useCategories, useDeleteCategory, useRenameCategory, type Category } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import { bankAccountName } from '@/lib/bankAccounts'
import { BrokerLogo } from '@/components/BrokerLogo'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { SegmentedControl } from '@/components/SegmentedControl'
import { setLanguage, type Language } from '@/i18n'
import { mainCurrencies, setMainCurrency, useMainCurrency } from '@/lib/mainCurrency'
import {
  setDividendsInReturns,
  setTimeWeightedReturns,
  useDividendsInReturns,
  useTimeWeightedReturns,
} from '@/lib/returns'
import { setTheme, useTheme } from '@/lib/theme'
import { useFormat } from '@/lib/format'
import { setAmountsHidden, useAmountsHidden } from '@/lib/hiddenAmounts'
import { Switch } from '@/components/Switch'
import { currentTestUser, switchTestUser, testUsers } from '@/lib/devUser'
import {
  useHousehold,
  useProfile,
  usePeople,
  usePersonAction,
  useShareAccount,
  useStopSharingAccount,
  useUpdateSharing,
  type HouseholdSharing,
  type Person,
  type SharedAccount,
} from '@/api/social'
import { useDownloadData } from '@/api/myData'
import { logOut, useLoggedIn, usesLogin } from '@/lib/login'
import { publicNameOf } from '@/lib/accountNames'
import { sharingItems } from '@/lib/sharing'
import { useShareWithPartner } from '@/api/household'
import { HouseholdChoices } from '@/components/HouseholdChoices'
import { ButtonLink } from '@/components/ButtonLink'
import { QueryState } from '@/components/QueryState'
import { PersonButton, PersonRow } from '@/components/people'

const row = 'flex min-h-13.5 items-center justify-between gap-3.5 font-semibold'

export const SettingsPage = () => {
  const { t, i18n } = useTranslation()
  const theme = useTheme()
  const withDividends = useDividendsInReturns()
  const timeWeighted = useTimeWeightedReturns()
  const currency = useMainCurrency()
  const hidden = useAmountsHidden()

  return (
    <Page title={t('nav.settings')}>
      <div className="grid max-w-[860px] gap-4">
        <SharingPanel />
        <HouseholdPanel />
        <Panel title={t('settings.appearance')}>
          <div className={row}>
            <span>{t('settings.theme')}</span>
            <SegmentedControl
              label={t('settings.theme')}
              options={[
                { value: 'dark', text: t('settings.dark') },
                { value: 'light', text: t('settings.light') },
              ]}
              value={theme}
              onChange={setTheme}
            />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span className="grid">
              {t('settings.hideAmounts')}
              <span className="text-sm font-normal text-muted-foreground">{t('settings.hideAmountsHint')}</span>
            </span>
            <Switch label={t('settings.hideAmounts')} checked={hidden} onChange={setAmountsHidden} />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span>{t('settings.language')}</span>
            <SegmentedControl<Language>
              label={t('settings.language')}
              // Each language is written in itself, so you can find yours from the wrong one
              options={[
                { value: 'pl', text: 'Polski' },
                { value: 'en', text: 'English' },
              ]}
              value={i18n.language === 'pl' ? 'pl' : 'en'}
              onChange={setLanguage}
            />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span>{t('settings.currency')}</span>
            <SegmentedControl
              label={t('settings.currency')}
              options={mainCurrencies.map((value) => ({ value, text: value }))}
              value={currency}
              onChange={setMainCurrency}
            />
          </div>
          <p className="text-sm text-muted-foreground">{t('settings.currencyHint')}</p>
        </Panel>
        <Panel title={t('settings.returns')}>
          <div className={row}>
            <span>{t('settings.returnKind')}</span>
            <SegmentedControl
              label={t('settings.returnKind')}
              options={[
                { value: 'money', text: t('settings.putInReturns') },
                { value: 'time', text: t('settings.timeWeightedReturns') },
              ]}
              value={timeWeighted ? 'time' : 'money'}
              onChange={(value) => setTimeWeightedReturns(value === 'time')}
            />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span>{t('settings.dividendsInReturns')}</span>
            <SegmentedControl
              label={t('settings.dividendsInReturns')}
              options={[
                { value: 'no', text: t('settings.priceOnly') },
                { value: 'yes', text: t('settings.withDividends') },
              ]}
              value={withDividends ? 'yes' : 'no'}
              onChange={(value) => setDividendsInReturns(value === 'yes')}
            />
          </div>
          <p className="text-sm text-muted-foreground">{t('settings.returnsHint')}</p>
        </Panel>
        <Accounts />
        <BankAccounts />
        <Categories />
        <BlockedPeople />
        {import.meta.env.DEV && !usesLogin() && <TestUser />}
        {usesLogin() && <YourLogin />}
        <YourData />
      </div>
      <Outlet />
    </Page>
  )
}

/** Every investment account, also closed ones, which leave the menu. Each opens the window to rename, close or delete it. */
const Accounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useEveryAccount().data ?? []
  if (accounts.length === 0) return null

  return (
    <Panel title={t('settings.accounts')}>
      <ul className="-mx-3 divide-y">
        {accounts.map((account) => (
          <li key={account.id} className="py-0.5">
            <Link
              className="flex min-h-14 items-center gap-3 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
              to={`/investments/accounts/${account.id}/edit`}
            >
              <BrokerLogo name={account.brokerName} />
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">{account.displayName}</span>
                <span className="block text-sm text-muted-foreground">
                  {account.active
                    ? [account.brokerName, t(`accounts.type.${account.accountType}`)].join(', ')
                    : t('accounts.closedOnShort', { date: account.closedOn ? format.date(account.closedOn) : '' })}
                </span>
              </span>
              <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
      <p className="text-sm text-muted-foreground">{t('settings.accountsHint')}</p>
    </Panel>
  )
}

/** Every bank account, also closed ones. Each opens the window to rename, close, reopen or delete it. */
const BankAccounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useBankAccounts().data ?? []
  if (accounts.length === 0) return null

  return (
    <Panel title={t('settings.bankAccounts')}>
      <ul className="-mx-3 divide-y">
        {accounts.map((account) => (
          <li key={account.id} className="py-0.5">
            <Link
              className="flex min-h-14 items-center gap-3 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
              to={`/banking/accounts/${account.id}/edit?from=settings`}
            >
              <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-muted text-muted-foreground">
                <Landmark size={16} aria-hidden />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">{bankAccountName(account)}</span>
                <span className="block text-sm text-muted-foreground">
                  {account.active
                    ? [t(account.accountType === 'CREDIT' ? 'banking.card' : 'banking.current'), account.currency].join(', ')
                    : t('accounts.closedOnShort', { date: account.closedOn ? format.date(account.closedOn) : '' })}
                </span>
              </span>
              <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
      <p className="text-sm text-muted-foreground">{t('settings.bankAccountsHint')}</p>
    </Panel>
  )
}

/** The user's own categories, to rename or delete. They're made where a transaction's category is chosen. */
const Categories = () => {
  const { t } = useTranslation()
  const own = (useCategories().data ?? []).filter(({ code }) => !code)
  if (!useBankAccounts().data?.length) return null

  return (
    <Panel title={t('settings.categories')}>
      {own.length ? (
        <ul className="-mx-3 divide-y">
          {own.map((category) => (
            <OwnCategory key={category.id} category={category} />
          ))}
        </ul>
      ) : (
        <p className="text-muted-foreground">{t('settings.noCategories')}</p>
      )}
      <p className="text-sm text-muted-foreground">{t('settings.categoriesHint')}</p>
    </Panel>
  )
}

const OwnCategory = ({ category }: { category: Category }) => {
  const { t } = useTranslation()
  const [name, setName] = useState(category.name)
  const rename = useRenameCategory()
  const remove = useDeleteCategory()
  const changed = name.trim() !== '' && name.trim() !== category.name

  return (
    <li className="grid gap-1.5 px-3 py-2.5">
      <form
        className="flex flex-wrap items-center gap-2"
        onSubmit={(event) => {
          event.preventDefault()
          if (changed) rename.mutate({ id: category.id, name: name.trim() })
        }}
      >
        <Input
          className="min-w-0 flex-1"
          maxLength={100}
          aria-label={t('settings.renameCategory', { name: category.name })}
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
        <span className="text-sm text-muted-foreground">
          {t(category.type === 'CREDIT' ? 'settings.incomeCategory' : 'settings.spendingCategory')}
        </span>
        {changed && (
          <Button type="submit" variant="outline" disabled={rename.isPending}>
            {t('settings.save')}
          </Button>
        )}
        <Button
          type="button"
          variant="ghost"
          disabled={remove.isPending}
          aria-label={t('settings.deleteCategory', { name: category.name })}
          onClick={() => remove.mutate(category.id)}
        >
          <Trash2 size={17} aria-hidden />
        </Button>
      </form>
      <ErrorMessage error={rename.error ?? remove.error} />
    </li>
  )
}

/** What followers see, one switch each, saved as soon as it's flipped. Needs a profile first. */
const SharingPanel = () => {
  const { t } = useTranslation()
  const currency = useMainCurrency()
  const profile = useProfile()
  const update = useUpdateSharing()

  return (
    <Panel
      id="sharing"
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

/** Who the user shares a household with, or how to start. Invitations are answered on the person's page. */
const HouseholdPanel = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const profile = useProfile()
  const household = useHousehold()
  // Nobody can be invited without one, and the panel above says how to make it
  if (!profile.data) return null

  return (
    <Panel id="household" title={t('household.title')}>
      <QueryState query={household}>
        {({ partner, since, invited, invitations, sharing }) => (
          <>
            {partner && since && (
              <ul>
                <PersonRow person={partner}>
                  <span className="text-muted-foreground">{t('household.since', { date: format.date(since) })}</span>
                  <ButtonLink variant="outline" to={`/people/${partner.handle}/household`}>
                    {t('household.end')}
                  </ButtonLink>
                </PersonRow>
              </ul>
            )}
            {invited && (
              <ul>
                <PersonRow person={invited}>
                  <span className="text-muted-foreground">{t('household.waiting')}</span>
                  <PersonButton person={invited} action="removeInvitation" text={t('household.withdraw')} />
                </PersonRow>
              </ul>
            )}
            {(partner ?? invited) && <SharedWith person={(partner ?? invited)!} waiting={!partner} sharing={sharing} />}
            {invitations.length > 0 && (
              <ul className="divide-y" aria-label={t('household.invitations')}>
                {invitations.map((person) => (
                  <PersonRow key={person.userId} person={person}>
                    <span className="text-muted-foreground">{t('household.invitedYou')}</span>
                    <ButtonLink to={`/people/${person.handle}/household`}>{t('household.answer')}</ButtonLink>
                  </PersonRow>
                ))}
              </ul>
            )}
            {!partner && !invited && !invitations.length && (
              <>
                <p className="text-muted-foreground">{t('household.intro')}</p>
                <ButtonLink variant="outline" className="justify-self-start" to="/profile/find">
                  {t('people.find')}
                </ButtonLink>
              </>
            )}
          </>
        )}
      </QueryState>
    </Panel>
  )
}

/** What the partner sees, or the one invited will once they accept. Saved as soon as it's changed. */
const SharedWith = ({ person, waiting, sharing }: { person: Person; waiting: boolean; sharing: HouseholdSharing }) => {
  const { t } = useTranslation()
  const share = useShareWithPartner()
  const name = person.displayName
  return (
    <section className="grid grid-cols-1 gap-3 border-t pt-4" aria-labelledby="shared-with">
      <h3 id="shared-with" className="font-semibold">
        {t(waiting ? 'household.theySee' : 'household.theySeeNow', { name })}
      </h3>
      <ErrorMessage error={share.error} />
      <HouseholdChoices
        name={name}
        value={share.isPending ? share.variables.sharing : sharing}
        disabled={share.isPending}
        onChange={(changed) => share.mutate({ personId: person.userId, sharing: changed })}
      />
    </section>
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

const YourLogin = () => {
  const { t } = useTranslation()
  const email = useLoggedIn()?.profile.email
  const [error, setError] = useState<Error | null>(null)
  return (
    <Panel title={t('login.yours')}>
      <div className={row}>
        <span className="min-w-0 break-words">{email}</span>
        <Button variant="outline" onClick={() => logOut().catch((failed: Error) => setError(failed))}>
          {t('login.logOut')}
        </Button>
      </div>
      <ErrorMessage error={error} />
    </Panel>
  )
}

/** Everything TrackIt keeps about the user: a copy of it, and deleting it with the login */
const YourData = () => {
  const { t } = useTranslation()
  const download = useDownloadData()
  return (
    <Panel id="data" title={t('data.title')}>
      <div className={row}>
        <span className="grid">
          {t('data.download')}
          <span className="text-sm font-normal text-muted-foreground">{t('data.downloadHint')}</span>
        </span>
        <Button variant="outline" disabled={download.isPending} onClick={() => download.mutate()}>
          {t(download.isPending ? 'data.collecting' : 'data.downloadButton')}
        </Button>
      </div>
      <ErrorMessage error={download.error} />
      <div className={`${row} border-t pt-2.5`}>
        <span className="grid">
          {t('data.delete')}
          <span className="text-sm font-normal text-muted-foreground">{t('data.deleteHint')}</span>
        </span>
        <ButtonLink variant="outline" to="/settings/delete" preventScrollReset>
          {t('data.deleteButton')}
        </ButtonLink>
      </div>
    </Panel>
  )
}

/** Only on your own machine: act as one of the made-up people, to try social features from their side */
const TestUser = () => {
  const { t } = useTranslation()
  return (
    <Panel title={t('settings.testUser')}>
      <div className={row}>
        <span>{t('settings.actAs')}</span>
        <SegmentedControl
          label={t('settings.actAs')}
          options={testUsers.map(({ id, name }) => ({ value: id, text: name === 'You' ? t('settings.you') : name }))}
          value={currentTestUser()}
          onChange={switchTestUser}
        />
      </div>
      <p className="text-sm text-muted-foreground">{t('settings.testUserHint')}</p>
    </Panel>
  )
}
