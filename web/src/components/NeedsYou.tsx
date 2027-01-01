import { CircleAlert, Gauge, Landmark, Loader, ReceiptText, Tag, Users, Wallet, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useEveryAccount } from '@/api/accounts'
import {
  useBankAccounts,
  useBankTransactions,
  useConnectBank,
  useConnections,
  useSharedExpenses,
  useSyncConnection,
  type BankConnection,
} from '@/api/banking'
import { useBudget, useHouseholdBudget } from '@/api/budget'
import { useInstruments } from '@/api/instruments'
import type { Portfolio } from '@/api/portfolio'
import { backendText } from '@/i18n/backend'
import { problemOf, type ConnectionProblem } from '@/lib/bankConnections'
import { inOrder, statusOf, type BudgetRow } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { instrumentPage } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { withHousehold } from '@/lib/household'
import { useAccountsNotHere } from '@/lib/useAccountsNotHere'
import { ErrorMessage } from './ErrorMessage'
import { Panel } from './Panel'

type Need = { key: string; Icon: LucideIcon; text: string; hint?: ReactNode; action?: ReactNode }

const actionLook = 'inline-flex min-h-11 shrink-0 items-center font-semibold text-primary hover:underline disabled:opacity-60 desktop:min-h-9'

const Go = ({ to, children }: { to: string; children: string }) => (
  <Link className={actionLook} to={to}>
    {children}
  </Link>
)

/**
 * Everything the user has to do or know about, in one list: what makes numbers wrong first, then what's left to sort
 * or answer, then limits. Nothing else on any page asks for attention, apart from a small mark on what it's about.
 */
export const NeedsYou = ({ portfolio }: { portfolio: Portfolio | undefined }) => {
  const banks = useBankNeeds()
  const accounts = useAccountNeeds(portfolio)
  const answers = useAnswerNeeds(portfolio)
  const limits = useLimitNeeds()
  const { t } = useTranslation()
  return <NeedList title={t('needs.title')} needs={[...banks, ...accounts, ...answers, ...limits]} />
}

/** The same for what the user and their partner have together */
export const NeedsBoth = () => {
  const { t } = useTranslation()
  const budget = useHouseholdBudget().data
  const needs = useLimitTexts(useHouseholdRows(budget), budget?.to, budget?.currency, withHousehold('/banking/budget', true))
  return <NeedList title={t('needs.titleBoth')} needs={needs} />
}

const NeedList = ({ title, needs }: { title: string; needs: Need[] }) => {
  const { t } = useTranslation()
  return (
    <Panel title={title} action={needs.length > 0 && <span className="text-muted-foreground">{needs.length}</span>} tour="needs">
      {needs.length === 0 ? (
        <p className="py-1.5 text-muted-foreground">{t('needs.nothing')}</p>
      ) : (
        <ul className="divide-y">
          {needs.map(({ key, Icon, text, hint, action }) => (
            <li key={key} className="flex min-h-13 items-center gap-3 py-2" aria-label={text}>
              <span className="grid w-6 shrink-0 place-items-center text-primary">
                <Icon size={18} aria-hidden />
              </span>
              <div className="grid min-w-0 flex-1 leading-snug">
                <p className="font-medium text-balance break-words">{text}</p>
                {hint && <div className="text-sm break-words text-muted-foreground">{hint}</div>}
              </div>
              {action}
            </li>
          ))}
        </ul>
      )}
    </Panel>
  )
}

/** Banks whose accounts stopped updating or are about to, because every number after that is wrong. */
const useBankNeeds = (): Need[] => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const accounts = useBankAccounts().data ?? []
  const connections = useConnections().data ?? []
  const dateOf = (dateTime: string | null) => (dateTime ? format.date(dateTime.slice(0, 10)) : '–')

  return (
    connections
      // An old connection matters only while an open account is still read with it
      .filter(({ id }) => accounts.some(({ connectionId, active }) => active && connectionId === id))
      .flatMap((connection): Need[] => {
        const problem = problemOf(connection)
        if (!problem) return []
        const { id, bankName: bank, consentExpiresAt, lastSyncedAt, lastError } = connection
        const text = {
          ended: t('banking.accessEnded', { bank }),
          stale: t('banking.bankStale', { bank, date: dateOf(lastSyncedAt) }),
          ending: t('banking.accessEnding', { bank, date: dateOf(consentExpiresAt) }),
        }[problem]
        const hint = {
          ended: t('banking.accessEndedHint', { date: dateOf(lastSyncedAt) }),
          stale: lastError
            ? t('banking.bankSaid', { reason: backendText(lastError, i18n.language) })
            : t('banking.bankStaleHint'),
          ending: t('needs.renewHint'),
        }[problem]
        return [{ key: `bank-${id}`, Icon: Landmark, text, hint, action: <FixBank connection={connection} problem={problem} /> }]
      })
  )
}

const FixBank = ({ connection, problem }: { connection: BankConnection; problem: ConnectionProblem }) => {
  const { t } = useTranslation()
  const sync = useSyncConnection()
  const renew = useConnectBank()
  const renewing = renew.isPending || renew.isSuccess
  return (
    <div className="grid justify-items-end">
      {problem === 'stale' ? (
        <button type="button" className={actionLook} disabled={sync.isPending} onClick={() => sync.mutate(connection.id)}>
          {t(sync.isPending ? 'banking.updating' : 'banking.updateNow')}
        </button>
      ) : (
        <button type="button" className={actionLook} disabled={renewing} onClick={() => renew.mutate(connection.bankName)}>
          {t(renewing ? 'banking.goingToBank' : 'needs.renew')}
        </button>
      )}
      <ErrorMessage error={sync.error ?? renew.error} />
    </div>
  )
}

/** Accounts whose amounts aren't there yet, or don't add up: more was sold or paid out than came in. */
const useAccountNeeds = (portfolio: Portfolio | undefined): Need[] => {
  const { t } = useTranslation()
  const every = useEveryAccount().data ?? []
  return (portfolio?.accounts ?? []).flatMap(({ accountId, importing, missingOlderTransactions }): Need[] => {
    const account = every.find(({ id }) => id === accountId)?.displayName ?? ''
    if (importing) return [{ key: `importing-${accountId}`, Icon: Loader, text: t('investments.importing', { account }) }]
    if (!missingOlderTransactions) return []
    return [
      {
        key: `gap-${accountId}`,
        Icon: CircleAlert,
        text: t('needs.gap', { account }),
        hint: t('needs.gapHint'),
        action: <Go to={`/investments/accounts/${accountId}`}>{t('needs.check')}</Go>,
      },
    ]
  })
}

/** What only the user knows: a category, who paid back, whose account it is, what an instrument is */
const useAnswerNeeds = (portfolio: Portfolio | undefined): Need[] => {
  const { t } = useTranslation()
  const format = useFormat()
  const uncategorised = useBankTransactions({ accountIds: [], uncategorised: true }, 1).data?.pages[0]?.totalElements ?? 0
  const shared = useSharedExpenses().data?.[0]
  const others = useAccountsNotHere()?.length ?? 0
  const toConfirm = (useInstruments().data ?? []).filter(({ confirmed }) => !confirmed)
  // The ones that aren't confirmed yet are asked about there
  const undecided = (portfolio?.oki?.undecided ?? []).filter(({ instrumentId }) => !toConfirm.some(({ id }) => id === instrumentId))

  const needs: Need[] = []
  if (uncategorised > 0) {
    needs.push({
      key: 'categories',
      Icon: Tag,
      text: t('needs.uncategorised', { count: uncategorised }),
      hint: t('needs.uncategorisedHint'),
      action: <Go to="/banking/sort">{t('needs.sort')}</Go>,
    })
  }
  if (toConfirm.length > 0) {
    needs.push({
      key: 'instruments',
      Icon: ReceiptText,
      text: t('needs.instruments', { count: toConfirm.length }),
      hint: t('needs.instrumentsHint'),
      action: <Go to="/investments/check">{t('needs.check')}</Go>,
    })
  }
  for (const { instrumentId, name } of undecided) {
    needs.push({
      key: `oki-${instrumentId}`,
      Icon: ReceiptText,
      text: t('needs.oki', { name }),
      hint: t('needs.okiHint'),
      action: <Go to={`${instrumentPage(instrumentId)}/edit`}>{t('needs.answer')}</Go>,
    })
  }
  if (others > 0) {
    needs.push({
      key: 'others',
      Icon: Wallet,
      text: t('banking.others', { count: others }),
      hint: t('needs.othersHint'),
      action: <Go to="/banking/other-accounts">{t('needs.look')}</Go>,
    })
  }
  if (shared) {
    needs.push({
      key: `shared-${shared.id}`,
      Icon: Users,
      text: t('banking.shared', { count: shared.people, title: shared.title ?? t('banking.transaction') }),
      hint: `${format.money(shared.amount)} ${shared.currency}, ${format.date(shared.bookingDate)}`,
      action: <Go to={`/banking/transactions/${shared.id}/paid-back`}>{t('needs.answer')}</Go>,
    })
  }
  return needs
}

const useLimitNeeds = () => {
  const budget = useBudget().data
  return useLimitTexts(useBudgetRows(budget), budget?.to, budget?.currency, '/banking/budget')
}

/** Limits that are used up, or will be when the rest of the period goes as usual. It's about today, whatever the page shows. */
const useLimitTexts = (
  rows: BudgetRow[],
  to: string | null | undefined,
  currency: string | null | undefined,
  link: string,
): Need[] => {
  const { t } = useTranslation()
  const format = useFormat()
  if (!to) return []
  const money = (amount: number) => `${format.money(amount)} ${currency}`
  return inOrder(rows).flatMap((row): Need[] => {
    const status = statusOf(row)
    if (status !== 'over' && status !== 'heading' && status !== 'close') return []
    const { key, name, limit, spent, usuallyLeft } = row
    const left = limit! - spent!
    return [
      {
        key: `limit-${key}`,
        Icon: Gauge,
        text: t(`needs.limit.${status}`, { name }),
        hint:
          status === 'over'
            ? t('needs.limitOver', { amount: money(-left) })
            : status === 'heading'
              ? t('needs.limitHeading', { left: money(left), until: format.dayAndMonth(to), usual: money(usuallyLeft!) })
              : t('needs.limitClose', { left: money(left), until: format.dayAndMonth(to) }),
        action: <Go to={link}>{t('needs.see')}</Go>,
      },
    ]
  })
}
