import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useImportStatement, useStatementIssues, type StatementAccountChoice, type StatementImport } from '@/api/banking'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { FileDrop } from '@/components/FileDrop'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { Button } from '@/components/ui/button'
import { backendText } from '@/i18n/backend'
import { banks } from '@/lib/banks'
import { useCloseWindow } from '@/lib/useLeave'
import { MatchStatement } from './MatchStatement'

/** Choosing a statement file, and what came of it. A file is read while the window waits, because they're small. */
export const StatementWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const upload = useImportStatement()
  const [matched, setMatched] = useState<StatementImport>()
  const imports = matched ? [matched] : (upload.data?.imports ?? [])
  const choices = upload.data?.whichAccount ?? []
  const accountIds = imports.flatMap(({ accountId }) => accountId ?? [])
  const startAgain = () => {
    setMatched(undefined)
    upload.reset()
  }
  const { close } = useCloseWindow('/banking')
  // To what was just added, when something was
  const finish = () => (accountIds.length > 0 ? navigate(`/banking?accounts=${accountIds.join(',')}`, { replace: true }) : close())

  return (
    <Window title={t('banking.importTitle')} description={t('banking.importIntro')} onClose={finish}>
      <div className="grid gap-5">
        {imports.length > 0 ? (
          <>
            {imports.map((result) => (
              <Result key={result.id} result={result} />
            ))}
            <WindowActions onCancel={startAgain} cancel={t('import.another')}>
              <Button onClick={finish}>{t('import.finish')}</Button>
            </WindowActions>
          </>
        ) : upload.data?.unknownBank && upload.variables ? (
          <MatchStatement file={upload.variables.file} onImported={setMatched} onOtherFile={startAgain} />
        ) : choices.length > 0 && upload.variables ? (
          <WhichAccount
            file={upload.variables.file.name}
            choices={choices}
            onOtherFile={startAgain}
            onChoose={(accountId) =>
              upload.mutate({ file: upload.variables!.file, ...(accountId ? { accountId } : { newAccount: true }) })
            }
          />
        ) : (
          <>
            <FileDrop
              hint={t('banking.importHint')}
              files=".csv,.xlsx,.xls"
              sending={upload.isPending}
              onFile={(file) => upload.mutate({ file })}
            />
            <ul className="flex flex-wrap gap-x-4 gap-y-2" aria-label={t('banking.importBanks')}>
              {banks.map(({ name, ...looks }) => (
                <li key={name} className="flex items-center gap-2 text-sm font-medium">
                  <CompanyLogo {...looks} small />
                  {name}
                </li>
              ))}
            </ul>
            <p className="-mt-2 text-sm text-muted-foreground">{t('banking.importOthers')}</p>
            <ElbstreamCredit />
          </>
        )}
        <ErrorMessage error={upload.error} />
      </div>
    </Window>
  )
}

type WhichAccountProps = { file: string; choices: StatementAccountChoice[]; onChoose: (accountId?: string) => void; onOtherFile: () => void }

/** The file doesn't say which account it's from, and it could be one of these or a new one. */
const WhichAccount = ({ file, choices, onChoose, onOtherFile }: WhichAccountProps) => {
  const { t } = useTranslation()
  const [chosen, setChosen] = useState<string>()

  return (
    <>
      <fieldset>
        <legend className="font-semibold">{t('banking.whichAccount')}</legend>
        <p className="mt-1 mb-3 text-muted-foreground">{t('banking.whichAccountHint', { file })}</p>
        <div className="grid gap-2.5 desktop:grid-cols-2">
          {choices.map(({ id, name }) => (
            <ChoiceTile key={id} name="account" title={name} checked={chosen === id} onChange={() => setChosen(id)} />
          ))}
          <ChoiceTile
            name="account"
            icon={<Plus className="size-5 shrink-0 text-muted-foreground" aria-hidden />}
            title={t('banking.newAccount')}
            checked={chosen === 'new'}
            onChange={() => setChosen('new')}
          />
        </div>
      </fieldset>
      <WindowActions onCancel={onOtherFile} cancel={t('import.tryAgain')}>
        <Button disabled={!chosen} onClick={() => onChoose(chosen === 'new' ? undefined : chosen)}>
          {t('banking.importHere')}
        </Button>
      </WindowActions>
    </>
  )
}

const Result = ({ result }: { result: StatementImport }) => {
  const { t, i18n } = useTranslation()
  const issues = (result.failedCount ?? 0) + (result.mismatchCount ?? 0)

  if (result.status === 'FAILED') {
    return (
      <p className="font-medium text-destructive" role="alert">
        {t('banking.failed', { file: result.filename })}{' '}
        {result.failureReason && backendText(result.failureReason, i18n.language)}
      </p>
    )
  }
  return (
    <section aria-label={t('banking.result')}>
      <p className="mb-2 font-semibold">{t('banking.addedTo', { file: result.filename, account: result.accountName })}</p>
      <Facts>
        <Fact name={t('import.new')}>{result.newCount}</Fact>
        <Fact name={t('import.duplicate')} hint={t('banking.duplicateHint')}>
          {result.duplicateCount}
        </Fact>
        {Boolean(result.pendingCount) && (
          // In a file the user matched, they chose what to leave out
          <Fact
            name={t(result.format === 'OTHER' ? 'import.skipped' : 'banking.pending')}
            hint={result.format === 'OTHER' ? undefined : t('banking.pendingHint')}
          >
            {result.pendingCount}
          </Fact>
        )}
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
