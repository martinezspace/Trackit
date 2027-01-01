import { LoaderCircle } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { backendText } from '@/i18n/backend'

export type MatchResultRow = { rowNumber: number; title: string; about: string; amount: string }

type Props = {
  /** What's still to be matched, in words. Until then there's nothing to show. */
  missing: string[]
  count: number
  rows: MatchResultRow[]
  issueCount: number
  issues: { rowNumber: number; reason: string }[]
  /** Whether a change is being tried */
  updating: boolean
  /** Remarks about the whole file */
  children?: ReactNode
}

/** What would be added from a file with its columns matched as they are now, before anything is saved. */
export const MatchResult = ({ missing, count, rows, issueCount, issues, updating, children }: Props) => {
  const { t, i18n } = useTranslation()

  return (
    <section className="grid gap-3 rounded-xl bg-secondary p-4" aria-label={t('match.result')} aria-busy={updating}>
      <h3 className="flex items-center gap-2 font-semibold">
        {t('match.result')}
        {updating && <LoaderCircle className="animate-spin text-muted-foreground" size={16} aria-hidden />}
      </h3>
      {missing.length > 0 ? (
        <p>{t('match.missing', { what: new Intl.ListFormat(i18n.language).format(missing) })}</p>
      ) : (
        <>
          {count === 0 && <p>{t('match.nothing')}</p>}
          {rows.length > 0 && (
            <ul className="divide-y">
              {rows.map((row) => (
                <li key={row.rowNumber} className="flex items-baseline justify-between gap-4 py-2">
                  <span className="min-w-0">
                    <span className="block font-medium break-words">{row.title}</span>
                    <span className="block text-sm text-muted-foreground">{row.about}</span>
                  </span>
                  <span className="shrink-0 font-medium">{row.amount}</span>
                </li>
              ))}
            </ul>
          )}
          {count > rows.length && <p className="text-sm text-muted-foreground">{t('match.more', { count: count - rows.length })}</p>}
          {children}
          {issueCount > 0 && (
            <div>
              <p className="font-medium">{t('match.issues', { count: issueCount })}</p>
              <ul className="mt-1 grid gap-1 text-sm text-muted-foreground">
                {issues.map(({ rowNumber, reason }) => (
                  <li key={rowNumber}>
                    {t('match.issue', { row: rowNumber, reason: backendText(reason, i18n.language) })}
                  </li>
                ))}
                {issueCount > issues.length && <li>{t('match.more', { count: issueCount - issues.length })}</li>}
              </ul>
            </div>
          )}
        </>
      )}
    </section>
  )
}
