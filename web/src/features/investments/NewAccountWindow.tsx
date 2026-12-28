import { Building2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useCreateAccount, type AccountType } from '@/api/accounts'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { accountTypes, yearlyLimit } from '@/lib/accountTypes'
import { brokersFor, findBroker } from '@/lib/brokers'
import { useFormat } from '@/lib/format'

const currencies = ['PLN', 'EUR', 'USD', 'GBP', 'CHF', 'CZK']
const other = 'other'

/** The kind of account first, because it decides which brokers' files TrackIt can read and what the limits are. */
export const NewAccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const createAccount = useCreateAccount()

  const [type, setType] = useState<AccountType>()
  const [choice, setChoice] = useState<string>()
  const [otherName, setOtherName] = useState('')
  const [currency, setCurrency] = useState('PLN')
  const [name, setName] = useState('')

  const brokers = type ? brokersFor(type) : []
  const broker = choice === undefined ? undefined : findBroker(choice)
  const brokerName = broker?.name ?? otherName.trim()
  const usualName = type === 'BROKERAGE' || type === 'OTHER' || !type ? brokerName : `${brokerName} ${t(`accounts.type.${type}`)}`

  const chooseType = (next: AccountType) => {
    setType(next)
    // A broker that can't read this kind of account isn't a choice any more
    if (choice !== other && !brokersFor(next).some(({ name: each }) => each === choice)) setChoice(undefined)
  }

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (!type) return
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
          <legend className="mb-2 text-sm font-semibold">{t('accounts.typeQuestion')}</legend>
          <div className="grid gap-2.5 desktop:grid-cols-2">
            {accountTypes.map((each) => (
              <TypeTile key={each} type={each} checked={type === each} onChange={() => chooseType(each)} />
            ))}
          </div>
        </fieldset>

        {type && (
          <fieldset>
            <legend className="mb-2 text-sm font-semibold">{t('accounts.broker')}</legend>
            {brokers.length === 0 && <p className="mb-2.5 text-sm text-muted-foreground">{t('accounts.noBrokerForType')}</p>}
            <div className="grid gap-2.5 desktop:grid-cols-2">
              {brokers.map(({ name: each, letters, colour, symbol, mark }) => (
                <ChoiceTile
                  key={each}
                  name="broker"
                  required
                  icon={<CompanyLogo letters={letters} colour={colour} symbol={symbol} mark={mark} />}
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
            {brokers.length > 0 && (
              <div className="mt-2.5">
                <ElbstreamCredit />
              </div>
            )}
          </fieldset>
        )}

        {type && choice && (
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
        <Button type="submit" disabled={!type || !choice || createAccount.isPending}>
          {t(createAccount.isPending ? 'accounts.saving' : 'accounts.save')}
        </Button>
      </form>
    </Window>
  )
}

type TypeTileProps = { type: AccountType; checked: boolean; onChange: () => void }

const TypeTile = ({ type, checked, onChange }: TypeTileProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [year] = useState(() => new Date().getFullYear())
  const limit = yearlyLimit(type, year)
  // Limits are public, so they show even when the user's amounts are hidden
  const zloty = (amount: number) => format.price(amount, 'PLN')
  const limitText =
    limit &&
    (limit.forBusiness
      ? t('accounts.limitForBusiness', { year, limit: zloty(limit.limit), forBusiness: zloty(limit.forBusiness) })
      : t('accounts.limit', { year, limit: zloty(limit.limit) }))

  return (
    <ChoiceTile
      name="type"
      required
      icon={null}
      title={t(`accounts.type.${type}`)}
      subtitle={[t(`accounts.about.${type}`), limitText].filter(Boolean).join('. ')}
      checked={checked}
      onChange={onChange}
    />
  )
}
