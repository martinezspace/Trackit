import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useImportStatement, useStatementIssues, type StatementImport } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { FileDrop } from '@/components/FileDrop'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { backendText } from '@/i18n/backend'

/** Choosing a statement file, and what came of it. A file is read while the window waits, because they're small. */
export const StatementWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const upload = useImportStatement()
  const accountId = upload.data?.accountId
  const close = () => navigate(accountId ? `/banking?accounts=${accountId}` : '/banking')

  return (
    <Window title={t('banking.importTitle')} description={t('banking.importIntro')} onClose={close}>
      <div className="grid gap-5">
        {upload.data ? (
          <Result result={upload.data} onAnother={() => upload.reset()} onDone={close} />
        ) : (
          <FileDrop
            hint={t('banking.importHint')}
            files=".csv"
            sending={upload.isPending}
            onFile={(file) => upload.mutate(file)}
          />
        )}
        <ErrorMessage error={upload.error} />
      </div>
    </Window>
  )
}

type ResultProps = { result: StatementImport; onAnother: () => void; onDone: () => void }

const Result = ({ result, onAnother, onDone }: ResultProps) => {
  const { t, i18n } = useTranslation()
  const issues = (result.failedCount ?? 0) + (result.mismatchCount ?? 0)

  return (
    <>
      {result.status === 'FAILED' ? (
        <p className="font-medium text-destructive" role="alert">
          {t('banking.failed', { file: result.filename })}{' '}
          {result.failureReason && backendText(result.failureReason, i18n.language)}
        </p>
      ) : (
        <section aria-label={t('banking.result')}>
          <p className="mb-2 font-semibold">{t('banking.addedTo', { file: result.filename, account: result.accountName })}</p>
          <Facts>
            <Fact name={t('import.new')}>{result.newCount}</Fact>
            <Fact name={t('import.duplicate')} hint={t('banking.duplicateHint')}>
              {result.duplicateCount}
            </Fact>
            {Boolean(result.failedCount) && <Fact name={t('banking.unreadable')}>{result.failedCount}</Fact>}
            <Fact name={t('banking.balances')} hint={t('banking.balancesHint')}>
              {result.mismatchCount === null
                ? t('banking.balancesUnchecked')
                : result.mismatchCount === 0
                  ? t('banking.balancesFit')
                  : t('banking.balancesDontFit', { count: result.mismatchCount })}
            </Fact>
          </Facts>
          {issues > 0 && <Issues importId={result.id} />}
        </section>
      )}
      <div className="flex flex-wrap justify-end gap-2">
        <Button variant="outline" onClick={onAnother}>
          {t('import.another')}
        </Button>
        <Button onClick={onDone}>{t('import.finish')}</Button>
      </div>
    </>
  )
}

const Issues = ({ importId }: { importId: string }) => {
  const { t, i18n } = useTranslation()
  const issues = useStatementIssues(importId)

  return (
    <QueryState query={issues}>
      {(loaded) => (
        <ul className="mt-3 grid max-h-60 gap-1.5 overflow-y-auto text-sm" aria-label={t('banking.issues')}>
          {loaded.map(({ rowNumber, reason }) => (
            <li key={rowNumber}>
              <span className="font-semibold">{t('banking.row', { number: rowNumber })}</span>{' '}
              {backendText(reason, i18n.language)}
            </li>
          ))}
        </ul>
      )}
    </QueryState>
  )
}
