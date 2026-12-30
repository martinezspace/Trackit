import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { Account } from '@/api/accounts'
import { useImportPreview, type ImportPreview } from '@/api/imports'
import { ErrorMessage } from '@/components/ErrorMessage'
import { MatchColumns } from '@/components/MatchColumns'
import { MatchResult } from '@/components/MatchResult'
import { Button } from '@/components/ui/button'
import { unknown, useFormat } from '@/lib/format'
import { brokerFields, brokerKinds, matchOf, type ColumnMatch } from '@/lib/matching'

type Props = {
  account: Account
  file: File
  sending: boolean
  onImport: (match: ColumnMatch) => void
  onOtherFile: () => void
}

/** A file from a broker TrackIt doesn't know: the user says what its columns are, and sees what comes of it. */
export const MatchFile = ({ account, file, sending, onImport, onOtherFile }: Props) => {
  const { t } = useTranslation()
  const [match, setMatch] = useState<ColumnMatch>()
  const preview = useImportPreview(account.id, file, match)
  const loaded = preview.data

  return (
    <div className="grid gap-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="min-w-0 font-semibold break-words">{file.name}</p>
        <Button variant="outline" disabled={sending} onClick={onOtherFile}>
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
          <p className="text-muted-foreground">{t(loaded.file.remembered ? 'match.remembered' : 'match.guessed')}</p>
          <MatchColumns
            file={loaded.file}
            fields={brokerFields.map((value) => ({ value, text: t(`match.broker.${value}`) }))}
            kinds={brokerKinds.map((value) => ({ value, text: t(`match.brokerKind.${value}`) }))}
            onChange={setMatch}
          />
          <Result preview={loaded} updating={preview.isPlaceholderData} />
          <Button
            disabled={sending || preview.isPlaceholderData || loaded.count === 0}
            onClick={() => onImport(matchOf(loaded.file))}
          >
            {sending ? t('import.uploading') : t('match.import', { count: loaded.count })}
          </Button>
        </>
      )}
    </div>
  )
}

const Result = ({ preview, updating }: { preview: ImportPreview; updating: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()

  return (
    <MatchResult
      missing={preview.file.missing.map((what) => t(`match.brokerMissing.${what}` as 'match.brokerMissing.DATE'))}
      count={preview.count}
      rows={preview.rows.map((row) => ({
        rowNumber: row.rowNumber,
        title: [t(`instruments.type.${row.type}`), row.instrument].filter(Boolean).join(': '),
        about: [
          format.date(row.date),
          row.quantity &&
            t('match.trade', {
              quantity: format.quantity(row.quantity),
              price: row.priceCurrency && row.price ? format.price(row.price, row.priceCurrency) : row.price ? format.quantity(row.price) : unknown,
            }),
          row.fee && t('match.fee', { fee: `${format.money(row.fee)} ${row.currency}` }),
        ]
          .filter(Boolean)
          .join(' · '),
        amount: `${format.money(row.amount)} ${row.currency}`,
      }))}
      issueCount={preview.issueCount}
      issues={preview.issues}
      updating={updating}
    >
      {preview.onlyTrades && <p className="text-sm text-muted-foreground">{t('match.onlyTrades')}</p>}
    </MatchResult>
  )
}
