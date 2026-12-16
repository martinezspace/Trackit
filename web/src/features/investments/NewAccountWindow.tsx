import { Building2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useCreateAccount, type AccountType } from '@/api/accounts'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { brokers, findBroker } from '@/lib/brokers'

const types: AccountType[] = ['BROKERAGE', 'IKE', 'IKZE', 'PPK', 'OTHER']
const currencies = ['PLN', 'EUR', 'USD', 'GBP', 'CHF', 'CZK']
const other = 'other'

export const NewAccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const createAccount = useCreateAccount()

  const [choice, setChoice] = useState<string>()
  const [otherName, setOtherName] = useState('')
  const [chosenType, setChosenType] = useState<AccountType>('BROKERAGE')
  const [currency, setCurrency] = useState('PLN')
  const [name, setName] = useState('')

  const broker = choice === undefined ? undefined : findBroker(choice)
  const brokerName = broker?.name ?? otherName.trim()
  const type = broker?.onlyType ?? chosenType
  const usualName = type === 'BROKERAGE' || type === 'OTHER' ? brokerName : `${brokerName} ${type}`

  const save = (event: FormEvent) => {
    event.preventDefault()
    createAccount.mutate(
      { brokerName, accountType: type, currency, displayName: (name.trim() || usualName).slice(0, 100) },
      // A new account is empty, so the next step is its first file
      { onSuccess: ({ id }) => navigate(broker ? `/investments/import?account=${id}` : '/investments', { replace: true }) },
    )
  }

  return (
    <Window title={t('accounts.add')} onClose={() => navigate('/investments')}>
      <form className="grid gap-5" onSubmit={save}>
        <fieldset>
          <legend className="mb-2 text-sm font-semibold">{t('accounts.broker')}</legend>
          <div className="grid gap-2.5 desktop:grid-cols-2">
            {brokers.map(({ name: each }) => (
              <ChoiceTile
                key={each}
                name="broker"
                required
                icon={<BrokerLogo name={each} />}
                title={each}
                checked={choice === each}
                onChange={() => setChoice(each)}
              />
            ))}
            <ChoiceTile
              name="broker"
              required
              icon={<Building2 className="m-2 shrink-0 text-muted-foreground" size={20} aria-hidden />}
              title={t('accounts.otherBroker')}
              checked={choice === other}
              onChange={() => setChoice(other)}
            />
          </div>
        </fieldset>

        {choice && (
          <>
            {choice === other && (
              <Field label={t('accounts.brokerName')} hint={t('accounts.noImport')}>
                {(ids) => (
                  <Input
                    {...ids}
                    required
                    // Not only spaces
                    pattern=".*\S.*"
                    maxLength={100}
                    value={otherName}
                    onChange={(event) => setOtherName(event.target.value)}
                  />
                )}
              </Field>
            )}
            <div className="grid grid-cols-2 gap-3">
              {!broker?.onlyType && (
                <Field label={t('accounts.accountType')}>
                  {(ids) => (
                    <NativeSelect
                      {...ids}
                      className="w-full"
                      value={type}
                      onChange={(event) => setChosenType(event.target.value as AccountType)}
                    >
                      {types.map((each) => (
                        <NativeSelectOption key={each} value={each}>
                          {t(`accounts.type.${each}`)}
                        </NativeSelectOption>
                      ))}
                    </NativeSelect>
                  )}
                </Field>
              )}
              <Field label={t('accounts.currency')}>
                {(ids) => (
                  <NativeSelect
                    {...ids}
                    className="w-full"
                    value={currency}
                    onChange={(event) => setCurrency(event.target.value)}
                  >
                    {currencies.map((each) => (
                      <NativeSelectOption key={each} value={each}>
                        {each}
                      </NativeSelectOption>
                    ))}
                  </NativeSelect>
                )}
              </Field>
            </div>
            <Field label={t('accounts.name')} hint={t('accounts.nameHint')}>
              {(ids) => (
                <Input
                  {...ids}
                  maxLength={100}
                  placeholder={usualName}
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                />
              )}
            </Field>
          </>
        )}

        <ErrorMessage error={createAccount.error} />
        <Button type="submit" disabled={!choice || createAccount.isPending}>
          {t(createAccount.isPending ? 'accounts.saving' : 'accounts.save')}
        </Button>
      </form>
    </Window>
  )
}
