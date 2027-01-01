import { TriangleAlert } from 'lucide-react'
import { useState, type ReactNode } from 'react'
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
import { WindowActions } from '@/components/WindowActions'
import { backendText } from '@/i18n/backend'
import { brokers } from '@/lib/brokers'
import { useFormat } from '@/lib/format'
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
        <p className="px-4 py-5 desktop:px-7">{t('import.notFound')}</p>
      </Page>
    )
  }
  if (!query.data) {
    return (
      <Page title={t('import.title')} back={back}>
        <div className="px-4 py-5 desktop:px-7">
          <QueryState query={query}>{() => null}</QueryState>
        </div>
      </Page>
    )
  }
  return <ImportResult each={query.data} accountName={back.text} />
}

const ImportResult = ({ each, accountName }: { each: Import; accountName: string }) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const accountPage = `/investments/accounts/${each.accountId}`
  const importPage = `/investments/import?account=${each.accountId}`
  const broker = brokers.find((known) => known.format === each.brokerFormat)?.name ?? ''
  const matched = each.brokerFormat === 'OTHER'
  const isDone = each.status === 'COMPLETED'

  const outcome = () => {
    if (isRunning(each)) return t('import.reading')
    if (each.status === 'FAILED') return t('import.failedTitle')
    if (each.status === 'CANCELLED') return t('import.undoneTitle')
    return each.newCount ? t('import.done', { count: each.newCount }) : t('import.nothingNew')
  }

  return (
    <Page
      title={each.filename}
      subtitle={
        <>
          {/* Read out when it changes, because nothing is clicked when the import finishes */}
          <output>{outcome()}</output>
          {isDone && `, ${t('import.addedTo', { account: accountName, date: format.dateTime(each.createdAt) })}`}
        </>
      }
      back={{ to: accountPage, text: accountName }}
      actions={
        <>
          {isRunning(each) && <UndoButton each={each} label={t('import.stop')} title={t('import.stopTitle')} text={t('import.stopText')} />}
          {isDone && each.newCount ? (
            <UndoButton each={each} label={t('import.undo')} title={t('import.undoTitle')} text={t('import.undoText')} />
          ) : null}
          {!isRunning(each) && (
            <ButtonLink className={isDone ? 'max-desktop:hidden' : ''} variant={isDone ? 'outline' : 'default'} to={importPage}>
              {t(each.status === 'FAILED' ? 'import.tryAgain' : 'import.another')}
            </ButtonLink>
          )}
          {isDone && <ButtonLink to={accountPage}>{t('import.finish')}</ButtonLink>}
        </>
      }
      facts={
        isDone
          ? [
              { name: t('import.new'), value: each.newCount },
              { name: t('import.duplicate'), value: each.duplicateCount },
              { name: t('import.skipped'), value: each.skippedCount },
              { name: t('import.failed'), value: each.failedCount, tone: each.failedCount ? 'text-loss' : undefined },
            ]
          : undefined
      }
    >
      {isRunning(each) && (
        <Strip>
          <div className="h-1 overflow-hidden rounded-full bg-muted">
            <div className="h-full w-2/5 animate-pulse rounded-full bg-primary" />
          </div>
          <p className="text-soft">{t('import.readingHint')}</p>
        </Strip>
      )}
      {each.status === 'FAILED' && (
        <Strip>
          <p>{backendText(each.failureReason ?? '', i18n.language)}</p>
          {/* Each row is saved on its own, so what was saved before it stopped counts until it's taken out */}
          {each.savedSoFar ? (
            <>
              <p className="text-soft">{t('import.savedSoFar', { count: each.savedSoFar })}</p>
              <UndoButton
                each={each}
                label={t('import.takeOut', { count: each.savedSoFar })}
                title={t('import.takeOutTitle')}
                text={t('import.takeOutText')}
                className="justify-self-start"
              />
            </>
          ) : null}
        </Strip>
      )}
      {each.status === 'CANCELLED' && (
        <Strip>
          <p>{t('import.undone')}</p>
        </Strip>
      )}
      {isDone && (
        <>
          <Warnings each={each} broker={broker} matched={matched} />
          <CloseEmpty accountId={each.accountId} />
          {each.newCount ? <TradePrompt /> : null}
          {each.skippedCount || each.failedCount || each.unknownCount || each.mismatchCount ? (
            <ImportIssues accountId={each.accountId} importId={each.id} broker={broker} />
          ) : null}
          {each.newCount ? <LogoCredit /> : null}
        </>
      )}
    </Page>
  )
}

const Strip = ({ children }: { children: ReactNode }) => (
  <div className="grid gap-3 border-b px-4 py-5 desktop:px-7">{children}</div>
)

/** What may have gone wrong without the import failing: the broker changed its file, or something was misread. */
const Warnings = ({ each, broker, matched }: { each: Import; broker: string; matched: boolean }) => {
  const { t } = useTranslation()
  const warnings = [
    ...(each.unknownCount ? [matched ? t('import.unknownMatched', { count: each.unknownCount }) : t('import.unknownWarning', { count: each.unknownCount, broker })] : []),
    ...(each.mismatchCount ? [t('import.mismatchWarning', { count: each.mismatchCount, broker })] : []),
  ]
  if (warnings.length === 0) return null
  return (
    <ul className="divide-y border-b bg-secondary px-4 desktop:px-7">
      {warnings.map((warning) => (
        <li key={warning} className="flex items-start gap-3 py-3">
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
    <section className="grid gap-2 border-b px-4 py-5 desktop:px-7" aria-labelledby="close-empty">
      <h2 id="close-empty" className="text-lg font-semibold">
        {t('import.emptyTitle', { account: account.displayName })}
      </h2>
      <p className="max-w-[80ch] text-soft">{t('import.emptyText')}</p>
      <ErrorMessage error={close.error} />
      <Button
        variant="outline"
        className="mt-1 justify-self-start"
        disabled={close.isPending}
        onClick={() => void closeAndLeave()}
      >
        {t('accounts.close')}
      </Button>
    </section>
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
          <WindowActions onCancel={() => setAsking(false)} cancel={t('import.keep')}>
            <Button variant="destructive" disabled={undo.isPending} onClick={() => undo.mutate()}>
              {t(undo.isPending ? 'import.undoing' : 'import.undoConfirm')}
            </Button>
          </WindowActions>
        </Window>
      )}
    </>
  )
}
