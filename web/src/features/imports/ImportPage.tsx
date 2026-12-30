import { TriangleAlert } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useAccounts, useCloseAccount } from '@/api/accounts'
import { ApiError } from '@/api/client'
import { isRunning, useImport, useUndoImport, type Import } from '@/api/imports'
import { useIsEmpty } from '@/api/portfolio'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { QueryState } from '@/components/QueryState'
import { TradePrompt } from '@/components/TradePrompt'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { backendText } from '@/i18n/backend'
import { brokers } from '@/lib/brokers'
import { ImportIssues } from './ImportIssues'

/** What one import did, from the moment the file is sent. */
export const ImportPage = () => {
  const { t } = useTranslation()
  const { accountId = '', importId = '' } = useParams()
  const query = useImport(accountId, importId)
  const account = useAccounts().data?.find(({ id }) => id === accountId)
  const back = { to: `/investments/accounts/${accountId}`, text: account?.displayName ?? t('nav.investments') }

  if (query.error instanceof ApiError && query.error.status < 500) {
    return (
      <Page title={t('page.notFoundTitle')} back={{ to: '/investments', text: t('nav.investments') }}>
        <p>{t('import.notFound')}</p>
      </Page>
    )
  }
  if (!query.data) {
    return (
      <Page title={t('import.title')} back={back}>
        <QueryState query={query}>{() => null}</QueryState>
      </Page>
    )
  }
  return <ImportResult each={query.data} accountName={back.text} />
}

const ImportResult = ({ each, accountName }: { each: Import; accountName: string }) => {
  const { t, i18n } = useTranslation()
  const accountPage = `/investments/accounts/${each.accountId}`
  const importPage = `/investments/import?account=${each.accountId}`
  const broker = brokers.find(({ format }) => format === each.brokerFormat)?.name ?? ''
  const matched = each.brokerFormat === 'OTHER'

  const title = () => {
    if (isRunning(each)) return t('import.reading')
    if (each.status === 'FAILED') return t('import.failedTitle')
    if (each.status === 'CANCELLED') return t('import.undoneTitle')
    return each.newCount ? t('import.done', { count: each.newCount }) : t('import.nothingNew')
  }

  return (
    <Page
      title={title()}
      subtitle={each.status === 'COMPLETED' ? t('import.addedTo', { file: each.filename, account: accountName }) : each.filename}
      back={{ to: accountPage, text: accountName }}
    >
      {/* Read out when it changes, because nothing is clicked when the import finishes */}
      <output className="sr-only">{title()}</output>

      {isRunning(each) && (
        <div className="grid gap-3 rounded-xl bg-card p-5 desktop:p-6">
          <div className="h-1.5 overflow-hidden rounded-full bg-muted">
            <div className="h-full w-2/5 animate-pulse rounded-full bg-primary" />
          </div>
          <p className="text-muted-foreground">{t('import.readingHint')}</p>
          <UndoButton
            each={each}
            label={t('import.stop')}
            title={t('import.stopTitle')}
            text={t('import.stopText')}
            className="justify-self-start"
          />
        </div>
      )}
      {each.status === 'FAILED' && (
        <div className="grid gap-3 rounded-xl bg-card p-5 desktop:p-6">
          <p>{backendText(each.failureReason ?? '', i18n.language)}</p>
          {/* Each row is saved on its own, so what was saved before it stopped counts until it's taken out */}
          {each.savedSoFar ? (
            <>
              <p className="text-muted-foreground">{t('import.savedSoFar', { count: each.savedSoFar })}</p>
              <UndoButton
                each={each}
                label={t('import.takeOut', { count: each.savedSoFar })}
                title={t('import.takeOutTitle')}
                text={t('import.takeOutText')}
                className="justify-self-start"
              />
            </>
          ) : null}
        </div>
      )}
      {each.status === 'CANCELLED' && <p className="rounded-xl bg-card p-5 desktop:p-6">{t('import.undone')}</p>}
      {each.status === 'COMPLETED' && (
        <>
          <Warnings each={each} broker={broker} matched={matched} />
          <CloseEmpty accountId={each.accountId} />
          <Counts each={each} />
          {each.newCount ? (
            <>
              <TradePrompt />
              <LogoCredit />
            </>
          ) : null}
          {each.skippedCount || each.failedCount || each.unknownCount || each.mismatchCount ? (
            <ImportIssues accountId={each.accountId} importId={each.id} broker={broker} />
          ) : null}
        </>
      )}

      {!isRunning(each) && (
        <div className="flex flex-wrap gap-2.5">
          {each.status === 'FAILED' ? (
            <ButtonLink to={importPage}>{t('import.tryAgain')}</ButtonLink>
          ) : (
            <>
              <ButtonLink to={accountPage}>{t('import.finish')}</ButtonLink>
              <ButtonLink variant="outline" to={importPage}>
                {t('import.another')}
              </ButtonLink>
            </>
          )}
          {each.status === 'COMPLETED' && each.newCount ? (
            <UndoButton each={each} label={t('import.undo')} title={t('import.undoTitle')} text={t('import.undoText')} />
          ) : null}
        </div>
      )}
    </Page>
  )
}

/** What may have gone wrong without the import failing: the broker changed its file, or something was misread. */
const Warnings = ({ each, broker, matched }: { each: Import; broker: string; matched: boolean }) => {
  const { t } = useTranslation()
  const warnings = [
    ...(each.unknownCount ? [matched ? t('import.unknownMatched', { count: each.unknownCount }) : t('import.unknownWarning', { count: each.unknownCount, broker })] : []),
    ...(each.mismatchCount ? [t('import.mismatchWarning', { count: each.mismatchCount, broker })] : []),
  ]
  if (warnings.length === 0) return null
  return (
    <ul className="grid gap-2">
      {warnings.map((warning) => (
        <li key={warning} className="flex items-start gap-3 rounded-xl bg-card px-4 py-3 desktop:px-6">
          <TriangleAlert className="mt-0.5 shrink-0 text-loss" size={18} aria-hidden />
          <p>{warning}</p>
        </li>
      ))}
    </ul>
  )
}

/** An old account imported only for its history ends up empty, and then there's no need for it in the menu. */
const CloseEmpty = ({ accountId }: { accountId: string }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const account = useAccounts().data?.find(({ id }) => id === accountId)
  const isEmpty = useIsEmpty(accountId)
  const close = useCloseAccount()
  if (!account || !isEmpty) return null

  const closeAndLeave = async () => {
    try {
      // Not in mutate's onSuccess, which isn't called once the closed account has taken this off the page
      await close.mutateAsync(accountId)
      // It says there when it was closed, and can be reopened
      await navigate(`/investments/accounts/${accountId}`)
    } catch {
      // Shown from close.error
    }
  }
  return (
    <section className="grid gap-3 rounded-xl bg-card p-5 desktop:p-6" aria-labelledby="close-empty">
      <h2 id="close-empty" className="font-semibold">
        {t('import.emptyTitle', { account: account.displayName })}
      </h2>
      <p className="text-muted-foreground">{t('import.emptyText')}</p>
      <ErrorMessage error={close.error} />
      <Button
        variant="outline"
        className="justify-self-start"
        disabled={close.isPending}
        onClick={() => void closeAndLeave()}
      >
        {t('accounts.close')}
      </Button>
    </section>
  )
}

const Counts = ({ each }: { each: Import }) => {
  const { t } = useTranslation()
  const counts = [
    { label: t('import.new'), hint: t('import.newHint'), count: each.newCount },
    { label: t('import.duplicate'), hint: t('import.duplicateHint'), count: each.duplicateCount },
    { label: t('import.skipped'), hint: t('import.skippedHint'), count: each.skippedCount },
    // Rare, so it's only there when something did go wrong
    ...(each.failedCount ? [{ label: t('import.failed'), hint: t('import.failedHint'), count: each.failedCount }] : []),
  ]
  return (
    <dl className="grid grid-cols-2 gap-3.5 desktop:auto-cols-fr desktop:grid-flow-col desktop:grid-cols-none desktop:gap-5">
      {counts.map(({ label, hint, count }) => (
        <div key={label} className="rounded-xl bg-card p-4 desktop:px-6 desktop:py-5">
          <dt className="text-muted-foreground">{label}</dt>
          <dd className="text-2xl font-medium">{count}</dd>
          <dd className="text-sm text-muted-foreground">{hint}</dd>
        </div>
      ))}
    </dl>
  )
}

type UndoProps = { each: Import; label: string; title: string; text: string; className?: string }

/** Takes out everything the import saved, after asking. A running one stops too. */
const UndoButton = ({ each, label, title, text, className }: UndoProps) => {
  const { t } = useTranslation()
  const [asking, setAsking] = useState(false)
  const undo = useUndoImport(each.accountId, each.id)

  return (
    <>
      <Button variant="outline" className={className} onClick={() => setAsking(true)}>
        {label}
      </Button>
      {asking && (
        <Window title={title} description={text} onClose={() => setAsking(false)}>
          <ErrorMessage error={undo.error} />
          <div className="flex flex-wrap gap-2.5">
            <Button variant="destructive" disabled={undo.isPending} onClick={() => undo.mutate()}>
              {t(undo.isPending ? 'import.undoing' : 'import.undoConfirm')}
            </Button>
            <Button variant="outline" onClick={() => setAsking(false)}>
              {t('import.keep')}
            </Button>
          </div>
        </Window>
      )}
    </>
  )
}
