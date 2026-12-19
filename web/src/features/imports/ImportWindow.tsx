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
import { findBroker } from '@/lib/brokers'

/** Choosing an account and its file. `?account=` in the address chooses the account in advance. */
export const ImportWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const accounts = useAccounts()

  return (
    <Window title={t('import.title')} description={t('import.intro')} onClose={() => navigate('/investments')}>
      <QueryState query={accounts}>{(loaded) => <ImportForm accounts={loaded} />}</QueryState>
    </Window>
  )
}

const ImportForm = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [search] = useSearchParams()
  const upload = useUploadFile()

  const importable = accounts.filter((account) => findBroker(account.brokerName))
  const [chosenId, setChosenId] = useState(
    () => search.get('account') ?? (importable.length === 1 ? importable[0]?.id : undefined),
  )
  const account = importable.find(({ id }) => id === chosenId)
  const broker = account && findBroker(account.brokerName)

  if (importable.length === 0) return <Navigate to="/investments/accounts/new" replace />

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
          onFile={(file) =>
            upload.mutate(
              { accountId: account.id, format: broker.format, file },
              { onSuccess: ({ id }) => navigate(`/investments/accounts/${account.id}/imports/${id}`, { replace: true }) },
            )
          }
        />
      ) : (
        <p className="text-muted-foreground">{t('import.chooseAccountFirst')}</p>
      )}
      <ErrorMessage error={upload.error} />
    </div>
  )
}
