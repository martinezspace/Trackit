import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useBankAccounts, useImportMatched, useStatementPreview, type StatementImport, type StatementPreview } from '@/api/banking'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { MatchColumns } from '@/components/MatchColumns'
import { MatchResult } from '@/components/MatchResult'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { currencies } from '@/lib/currencies'
import { useFormat } from '@/lib/format'
import { bankFields, bankKinds, matchOf, type ColumnMatch } from '@/lib/matching'

const newAccount = 'new'

type Props = { file: File; onImported: (result: StatementImport) => void; onOtherFile: () => void }

/** A statement from a bank TrackIt doesn't know: the user says what its columns are and whose it is. */
export const MatchStatement = ({ file, onImported, onOtherFile }: Props) => {
  const { t } = useTranslation()
  const accounts = openInOrder(useBankAccounts().data ?? [])
  const [match, setMatch] = useState<ColumnMatch>()
  const [chosen, setChosen] = useState<string>()
  const [name, setName] = useState('')
  const [currency, setCurrency] = useState<string>()
  const accountId = chosen === newAccount ? undefined : chosen
  const preview = useStatementPreview(file, accountId, match)
  const save = useImportMatched()
  const loaded = preview.data
  const isNew = chosen === newAccount || accounts.length === 0
  const ready = isNew ? name.trim() !== '' : accountId !== undefined
  const itsCurrency = currency ?? loaded?.currency ?? 'PLN'

  return (
    <div className="grid gap-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="min-w-0 font-semibold break-words">{file.name}</p>
        <Button variant="outline" disabled={save.isPending} onClick={onOtherFile}>
          {t('import.tryAgain')}
        </Button>
      </div>
      {preview.isPending && <p className="text-muted-foreground">{t('import.uploading')}</p>}
      <ErrorMessage error={preview.error} />
      {preview.error && match && (
        <Button variant="outline" className="justify-self-start" onClick={() => setMatch(undefined)}>
          {t('match.startOver')}
        </Button>
      )}
      {loaded && (
        <>
          <p className="text-muted-foreground">{t(loaded.file.remembered ? 'match.remembered' : 'match.guessedBank')}</p>
          <MatchColumns
            file={loaded.file}
            fields={bankFields.map((value) => ({ value, text: t(`match.bank.${value}`) }))}
            kinds={bankKinds.map((value) => ({ value, text: t(`match.bankKind.${value}`) }))}
            onChange={setMatch}
          />
          <Result preview={loaded} updating={preview.isPlaceholderData} />

          {accounts.length > 0 && (
            <fieldset>
              <legend className="mb-2 font-semibold">{t('match.whichAccount')}</legend>
              <div className="grid gap-2.5 desktop:grid-cols-2">
                {accounts.map((each) => (
                  <ChoiceTile
                    key={each.id}
                    name="account"
                    icon={null}
                    title={bankAccountName(each)}
                    subtitle={each.currency}
                    checked={chosen === each.id}
                    onChange={() => setChosen(each.id)}
                  />
                ))}
                <ChoiceTile
                  name="account"
                  icon={<Plus className="size-5 shrink-0 text-muted-foreground" aria-hidden />}
                  title={t('banking.newAccount')}
                  checked={chosen === newAccount}
                  onChange={() => setChosen(newAccount)}
                />
              </div>
            </fieldset>
          )}
          {isNew && (
            <div className="grid gap-4 desktop:grid-cols-[1fr_140px]">
              <Field label={t('match.accountName')} hint={t('match.accountNameHint')}>
                {(ids) => <Input {...ids} maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />}
              </Field>
              <Field label={t('accounts.currency')}>
                {(ids) => (
                  <NativeSelect {...ids} className="w-full" value={itsCurrency} onChange={(event) => setCurrency(event.target.value)}>
                    {[...new Set([...currencies, itsCurrency])].map((each) => (
                      <NativeSelectOption key={each} value={each}>
                        {each}
                      </NativeSelectOption>
                    ))}
                  </NativeSelect>
                )}
              </Field>
            </div>
          )}

          <ErrorMessage error={save.error} />
          <Button
            disabled={!ready || save.isPending || preview.isPlaceholderData || loaded.count === 0}
            onClick={() =>
              save.mutate(
                { file, match: matchOf(loaded.file), ...(isNew ? { accountName: name.trim(), currency: itsCurrency } : { accountId }) },
                { onSuccess: onImported },
              )
            }
          >
            {save.isPending ? t('import.uploading') : t('match.import', { count: loaded.count })}
          </Button>
        </>
      )}
    </div>
  )
}

const Result = ({ preview, updating }: { preview: StatementPreview; updating: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()

  return (
    <MatchResult
      missing={preview.file.missing.map((what) => t(`match.bankMissing.${what}` as 'match.bankMissing.DATE'))}
      count={preview.count}
      rows={preview.rows.map((row) => ({
        rowNumber: row.rowNumber,
        title: row.otherParty ?? row.description ?? t('match.noDescription'),
        about: [
          format.date(row.date),
          row.otherParty && row.description,
          row.balance && t('match.balance', { balance: format.money(row.balance) }),
        ]
          .filter(Boolean)
          .join(' · '),
        amount: `${format.change(row.amount)} ${preview.currency}`,
      }))}
      issueCount={preview.issueCount}
      issues={preview.issues}
      updating={updating}
    >
      {preview.leftOut > 0 && <p className="text-sm text-muted-foreground">{t('match.leftOut', { count: preview.leftOut })}</p>}
    </MatchResult>
  )
}
