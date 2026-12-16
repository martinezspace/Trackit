import { useTranslation } from 'react-i18next'
import { useImportIssues, type ImportIssue } from '@/api/imports'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { backendText } from '@/i18n/backend'

/** The rows that weren't imported, with rows that share a reason written together. */
export const ImportIssues = ({ accountId, importId }: { accountId: string; importId: string }) => {
  const { t } = useTranslation()
  const issues = useImportIssues(accountId, importId)

  return (
    <QueryState query={issues}>
      {(loaded) => {
        const failed = loaded.filter(({ kind }) => kind === 'FAILED')
        const skipped = loaded.filter(({ kind }) => kind === 'SKIPPED')
        return (
          <>
            {failed.length > 0 && (
              <Panel title={t('import.failedRows')}>
                {/* Something the user may have to fix, so every row is listed */}
                <Reasons issues={failed} listed={Infinity} />
              </Panel>
            )}
            {skipped.length > 0 && (
              <Panel title={t('import.skippedRows')}>
                <Reasons issues={skipped} listed={10} />
              </Panel>
            )}
          </>
        )
      }}
    </QueryState>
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
          <p className="font-semibold">{backendText(reason, i18n.language)}</p>
          <p className="text-sm text-muted-foreground">{describe(numbers)}</p>
        </li>
      ))}
    </ul>
  )
}
