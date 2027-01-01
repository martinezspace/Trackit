import { Building2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useCreateAccount, type AccountType } from '@/api/accounts'
import { BrokerLogo } from '@/components/BrokerLogo'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { accountTypes, yearlyLimit } from '@/lib/accountTypes'
import { bondAccountTypes, bondsBroker } from '@/lib/bonds'
import { brokersFor, findBroker } from '@/lib/brokers'
import { currencies } from '@/lib/currencies'
import { useFormat } from '@/lib/format'
import { useCloseWindow } from '@/lib/useLeave'

const other = 'other'

/** The kind of account first, because it decides which brokers' files TrackOwn can read and what the limits are. */
export const NewAccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const createAccount = useCreateAccount()
  const { close } = useCloseWindow('/investments')

  const [type, setType] = useState<AccountType>()
  const [choice, setChoice] = useState<string>()
  const [otherName, setOtherName] = useState('')
  const [currency, setCurrency] = useState('PLN')
  const [name, setName] = useState('')

  const brokers = type ? brokersFor(type) : []
  const broker = choice === undefined ? undefined : findBroker(choice)
  const isForBonds = choice === bondsBroker.name
  const brokerName = isForBonds ? bondsBroker.name : (broker?.name ?? otherName.trim())
  const shownBroker = isForBonds ? t('bonds.title') : brokerName
  const usualName = type === 'BROKERAGE' || type === 'OTHER' || !type ? shownBroker : `${shownBroker} ${t(`accounts.type.${type}`)}`

  const chooseType = (next: AccountType) => {
    setType(next)
    // A broker that can't read this kind of account isn't a choice any more
    const possible = isForBonds ? bondAccountTypes.includes(next) : brokersFor(next).some(({ name: each }) => each === choice)
    if (choice !== other && !possible) setChoice(undefined)
  }

  const nextStep = (id: string) => {
    if (isForBonds) return `/investments/accounts/${id}/bonds/new`
    return `/investments/import?account=${id}`
  }

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (!type) return
    createAccount.mutate(
      { brokerName, accountType: type, currency: isForBonds ? 'PLN' : currency, displayName: (name.trim() || usualName).slice(0, 100) },
      // A new account is empty, so the next step is its first file or its first bonds
      { onSuccess: ({ id }) => navigate(nextStep(id), { replace: true }) },
    )
  }

  return (
    <Window title={t('accounts.add')} onClose={close}>
      <form className="grid gap-5" onSubmit={save}>
        <fieldset>
          <legend className="mb-2 text-sm font-semibold">{t('accounts.typeQuestion')}</legend>
          <div className="grid gap-2">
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
              {bondAccountTypes.includes(type) && (
                <ChoiceTile
                  name="broker"
                  required
                  icon={<BrokerLogo name={bondsBroker.name} />}
                  title={t('bonds.title')}
                  subtitle={t('bonds.about')}
                  checked={isForBonds}
                  onChange={() => setChoice(bondsBroker.name)}
                />
              )}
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
            {!isForBonds && (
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
            )}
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
        <WindowActions onCancel={close}>
          <Button type="submit" disabled={!type || !choice || createAccount.isPending}>
            {t(createAccount.isPending ? 'accounts.saving' : 'accounts.save')}
          </Button>
        </WindowActions>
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
      title={t(`accounts.type.${type}`)}
      subtitle={[t(`accounts.about.${type}`), limitText].filter(Boolean).join('. ')}
      checked={checked}
      onChange={onChange}
    />
  )
}
