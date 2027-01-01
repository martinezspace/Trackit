import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { useAccounts, type Account } from '@/api/accounts'
import { useUploadFile } from '@/api/imports'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ChoiceTile, tile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { FileDrop } from '@/components/FileDrop'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { holdsBonds } from '@/lib/bonds'
import { findBroker } from '@/lib/brokers'
import type { ColumnMatch } from '@/lib/matching'
import { useCloseWindow } from '@/lib/useLeave'
import { MatchFile } from './MatchFile'

/** Choosing an account and its file. `?account=` in the address chooses the account in advance. */
export const ImportWindow = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const { close } = useCloseWindow('/investments')

  return (
    <Window title={t('import.title')} description={t('import.intro')} onClose={close}>
      <QueryState query={accounts}>{(loaded) => <ImportForm accounts={loaded} />}</QueryState>
    </Window>
  )
}

const ImportForm = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [search] = useSearchParams()
  const upload = useUploadFile()

  const importable = accounts.filter((account) => !holdsBonds(account))
  const [chosenId, setChosenId] = useState(
    () => search.get('account') ?? (importable.length === 1 ? importable[0]?.id : undefined),
  )
  const account = importable.find(({ id }) => id === chosenId)
  // Any other broker's file is read by the columns the user matches
  const broker = account && (findBroker(account.brokerName) ?? { format: 'OTHER' as const, files: '.csv,.xlsx,.xls' })
  const [unknown, setUnknown] = useState<File>()

  if (importable.length === 0) return <Navigate to="/investments/accounts/new" replace />

  const send = (file: File, match?: ColumnMatch) => {
    if (!account || !broker) return
    upload.mutate(
      { accountId: account.id, format: broker.format, file, match },
      { onSuccess: ({ id }) => navigate(`/investments/accounts/${account.id}/imports/${id}`, { replace: true }) },
    )
  }

  if (account && unknown) {
    return (
      <div className="grid gap-5">
        <MatchFile
          account={account}
          file={unknown}
          sending={upload.isPending}
          onImport={(match) => send(unknown, match)}
          onOtherFile={() => {
            setUnknown(undefined)
            upload.reset()
          }}
        />
        <ErrorMessage error={upload.error} />
      </div>
    )
  }

  return (
    <div className="grid gap-5">
      <fieldset disabled={upload.isPending}>
        <legend className="mb-2 text-sm font-semibold">{t('import.account')}</legend>
        <div className="grid gap-2.5 desktop:grid-cols-2">
          {importable.map((each) => (
            <ChoiceTile
              key={each.id}
              name="account"
              icon={<BrokerLogo name={each.brokerName} />}
              title={each.displayName}
              subtitle={`${t(`accounts.type.${each.accountType}`)}, ${each.currency}`}
              checked={each.id === chosenId}
              onChange={() => {
                setChosenId(each.id)
                upload.reset()
              }}
            />
          ))}
          <Link className={tile} to="/investments/accounts/new">
            <Plus className="m-2 shrink-0 text-muted-foreground" size={20} aria-hidden />
            <span className="font-semibold">{t('import.newAccount')}</span>
          </Link>
        </div>
      </fieldset>

      {account && broker ? (
        <FileDrop
          // Starts again without the previous account's error
          key={account.id}
          hint={t(`import.hint.${broker.format}` as 'import.hint.XTB_STANDARD')}
          files={broker.files}
          sending={upload.isPending}
          onFile={(file) => (broker.format === 'OTHER' ? setUnknown(file) : send(file))}
        />
      ) : (
        <p className="text-muted-foreground">{t('import.chooseAccountFirst')}</p>
      )}
      <ErrorMessage error={upload.error} />
    </div>
  )
}
