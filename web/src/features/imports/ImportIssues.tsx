import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useImportIssues, type ImportIssue } from '@/api/imports'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { backendText } from '@/i18n/backend'
import { instrumentPage } from '@/lib/choices'

/** The rows that weren't imported, with rows that share a reason written together. */
export const ImportIssues = ({ accountId, importId, broker }: { accountId: string; importId: string; broker: string }) => {
  const { t } = useTranslation()
  const issues = useImportIssues(accountId, importId)

  return (
    <QueryState query={issues}>
      {(loaded) => {
        const failed = loaded.filter(({ kind }) => kind === 'FAILED')
        const skipped = loaded.filter(({ kind }) => kind === 'SKIPPED')
        const unknown = loaded.filter(({ kind }) => kind === 'UNKNOWN')
        const mismatched = loaded.filter(({ kind }) => kind === 'MISMATCH')
        const left = [
          // Each one may be a transaction that's missing or something to fix, so every row is listed
          { title: t('import.unknownRows'), issues: unknown, listed: Infinity },
          { title: t('import.failedRows'), issues: failed, listed: Infinity },
          { title: t('import.skippedRows'), issues: skipped, listed: 10 },
        ].filter(({ issues: each }) => each.length > 0)
        return (
          <div className={`cells ${left.length > 0 && mismatched.length > 0 ? 'beside:grid-cols-[17fr_10fr]' : ''}`}>
            {left.length > 0 && (
              <div className="divide-y">
                {left.map(({ title, issues: each, listed }) => (
                  <Panel key={title} title={title} className="desktop:pl-7">
                    <Reasons issues={each} listed={listed} />
                  </Panel>
                ))}
              </div>
            )}
            {mismatched.length > 0 && (
              <Panel title={t('import.mismatchRows', { broker })} className={left.length > 0 ? '' : 'desktop:px-7'}>
                <Mismatches issues={mismatched.toSorted(byName)} accountId={accountId} />
              </Panel>
            )}
          </div>
        )
      }}
    </QueryState>
  )
}

// Known shares by name, then the ones TrackOwn has no record of
const byName = (a: ImportIssue, b: ImportIssue) =>
  a.instrumentName === null || b.instrumentName === null
    ? Number(a.instrumentName === null) - Number(b.instrumentName === null)
    : a.instrumentName.localeCompare(b.instrumentName)

/** Shares held differently than the broker lists, each linking to its page in this account. */
const Mismatches = ({ issues, accountId }: { issues: ImportIssue[]; accountId: string }) => {
  const { t, i18n } = useTranslation()
  return (
    <ul className="divide-y">
      {issues.map(({ rowNumber, reason, instrumentId, instrumentName }) => (
        <li key={instrumentId ?? rowNumber} className="py-2.5">
          {instrumentId ? (
            <Link
              className="font-semibold underline-offset-4 hover:underline"
              to={`${instrumentPage(instrumentId)}?accounts=${accountId}`}
            >
              {instrumentName}
            </Link>
          ) : (
            <p className="font-semibold">{t('import.listedRow', { row: rowNumber })}</p>
          )}
          <p className="text-sm text-muted-foreground">{backendText(reason, i18n.language)}</p>
        </li>
      ))}
    </ul>
  )
}

const Reasons = ({ issues, listed }: { issues: ImportIssue[]; listed: number }) => {
  const { t, i18n } = useTranslation()

  const rowsByReason = new Map<string, number[]>()
  for (const { reason, rowNumber } of issues) {
    rowsByReason.set(reason, [...(rowsByReason.get(reason) ?? []), rowNumber])
  }

  const describe = (numbers: number[]) => {
    const shown = numbers.slice(0, listed)
    const rows = t('import.rows', { count: shown.length, rows: shown.join(', ') })
    const left = numbers.length - shown.length
    return left > 0 ? t('import.moreRows', { count: left, rows }) : rows
  }

  return (
    <ul className="divide-y">
      {[...rowsByReason].map(([reason, numbers]) => (
        <li key={reason} className="py-2.5">
          <p className="font-medium">{backendText(reason, i18n.language)}</p>
          <p className="text-sm text-muted-foreground">{describe(numbers)}</p>
        </li>
      ))}
    </ul>
  )
}
