import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useParams } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import { useGoals, useRemoveGoal, useSaveGoal, type Goal, type GoalKind } from '@/api/goals'
import { AmountInput } from '@/components/AmountInput'
import { ChoiceTile } from '@/components/ChoiceTile'
import { DateInput } from '@/components/DateInput'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOptGroup, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { useMainCurrency } from '@/lib/mainCurrency'
import { today } from '@/lib/netWorth'
import { goalIcons, useGoalName } from './goal'

const kinds: GoalKind[] = ['NAMED', 'EMERGENCY_FUND', 'MONTHLY_SAVINGS', 'NET_WORTH']
// There's only one answer to these
const onlyOne: GoalKind[] = ['EMERGENCY_FUND', 'MONTHLY_SAVINGS']

const useClose = () => {
  const navigate = useNavigate()
  const { search } = useLocation()
  return () => navigate({ pathname: '/', search }, { replace: true, preventScrollReset: true })
}

export const NewGoalWindow = () => {
  const { t } = useTranslation()
  const close = useClose()
  const goals = useGoals()
  const [chosen, setChosen] = useState<GoalKind>('NAMED')

  return (
    <Window title={t('goals.add')} description={t('goals.about')} onClose={close}>
      <QueryState query={goals}>
        {(existing) => (
          <div className="grid gap-5">
            <fieldset>
              <legend className="mb-2 text-sm font-semibold">{t('goals.kind')}</legend>
              <div className="grid gap-2.5 desktop:grid-cols-2">
                {kinds
                  .filter((kind) => !onlyOne.includes(kind) || !existing.some((goal) => goal.kind === kind))
                  .map((kind) => {
                    const Icon = goalIcons[kind]
                    return (
                      <ChoiceTile
                        key={kind}
                        name="kind"
                        icon={<Icon size={20} className="shrink-0 text-primary" aria-hidden />}
                        title={t(`goals.kinds.${kind}`)}
                        subtitle={t(`goals.kindsAbout.${kind}`)}
                        checked={chosen === kind}
                        onChange={() => setChosen(kind)}
                      />
                    )
                  })}
              </div>
            </fieldset>
            {/* What was typed for one kind says nothing about another */}
            <GoalForm key={chosen} kind={chosen} onDone={close} />
          </div>
        )}
      </QueryState>
    </Window>
  )
}

export const GoalWindow = () => {
  const { t } = useTranslation()
  const close = useClose()
  const { goalId } = useParams()
  const goals = useGoals()
  const goal = goals.data?.find(({ id }) => id === goalId)
  const nameOf = useGoalName()

  return (
    <Window title={goal ? nameOf(goal) : t('goals.title')} onClose={close}>
      <QueryState query={goals}>
        {() =>
          goal ? (
            <div className="grid gap-6">
              <GoalForm key={goal.id} kind={goal.kind} goal={goal} onDone={close} />
              <Remove goal={goal} onDone={close} />
            </div>
          ) : (
            <p>{t('goals.gone')}</p>
          )
        }
      </QueryState>
    </Window>
  )
}

const typedIn = 'TYPED'

// Without the zeros the backend writes
const shown = (amount: string | null | undefined) => (amount ? String(Number(amount)) : '')

type FormProps = { kind: GoalKind; goal?: Goal; onDone: () => void }

const GoalForm = ({ kind, goal, onDone }: FormProps) => {
  const { t } = useTranslation()
  const currency = useMainCurrency()
  const save = useSaveGoal(goal?.id)
  const [name, setName] = useState(goal?.name ?? '')
  const [target, setTarget] = useState(shown(goal?.target))
  const [months, setMonths] = useState(String(goal?.months ?? 6))
  const [dueOn, setDueOn] = useState(goal?.dueOn ?? '')
  const [place, setPlace] = useState(goal?.accountId ? `${goal.accountSource} ${goal.accountId}` : typedIn)
  const [saved, setSaved] = useState(shown(goal?.saved))
  const named = kind === 'NAMED'
  const fund = kind === 'EMERGENCY_FUND'
  // The backend sent it without a rate, and saving would lose it
  const isUnknown = goal !== undefined && !fund && goal.target === null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const [source, accountId] = place.split(' ')
    save.mutate(
      {
        kind,
        currency,
        ...(named && { name, dueOn: dueOn || null }),
        ...(fund ? { months: Number(months) } : { target: Number(target) }),
        ...((named || fund) &&
          (accountId ? { accountId, accountSource: source as 'BANK' | 'INVESTMENT' } : { saved: Number(saved || 0) })),
      },
      { onSuccess: onDone },
    )
  }

  return (
    <form className="grid gap-5" onSubmit={submit}>
      {named && (
        <Field label={t('goals.name')}>
          {(ids) => (
            <Input {...ids} required maxLength={100} placeholder={t('goals.nameExample')} value={name} onChange={(event) => setName(event.target.value)} />
          )}
        </Field>
      )}
      {fund ? (
        <Field label={t('goals.months')} hint={t('goals.monthsHint')}>
          {(ids) => <Input {...ids} type="number" inputMode="numeric" required min={1} max={60} value={months} onChange={(event) => setMonths(event.target.value)} />}
        </Field>
      ) : (
        <Field label={t(`goals.target.${kind}`, { currency })} hint={kind === 'MONTHLY_SAVINGS' ? t('goals.savingsHint') : undefined}>
          {(ids) => <AmountInput {...ids} required value={target} onChange={setTarget} />}
        </Field>
      )}
      {named && (
        <Field label={t('goals.dueOn')} hint={t('goals.dueOnHint')}>
          {(ids) => <DateInput {...ids} min={today()} max="2100-12-31" value={dueOn} onChange={setDueOn} />}
        </Field>
      )}
      {(named || fund) && (
        <>
          <Place place={place} onChange={setPlace} />
          {place === typedIn && (
            <Field label={t('goals.saved', { currency })}>
              {(ids) => <AmountInput {...ids} min={0} placeholder="0" value={saved} onChange={setSaved} />}
            </Field>
          )}
        </>
      )}
      {isUnknown && (
        <p className="font-medium text-destructive" role="alert">
          {t('goals.noRates')}
        </p>
      )}
      <ErrorMessage error={save.error} />
      <Button type="submit" disabled={save.isPending || isUnknown}>
        {t(save.isPending ? 'goals.saving' : goal ? 'goals.save' : 'goals.add')}
      </Button>
    </form>
  )
}

/** Where the money for it is: an account whose whole balance counts, or an amount the user keeps up to date */
const Place = ({ place, onChange }: { place: string; onChange: (place: string) => void }) => {
  const { t } = useTranslation()
  const banks = openInOrder(useBankAccounts().data ?? []).filter(({ accountType }) => accountType !== 'CREDIT')
  const investments = useAccounts().data ?? []
  const listed = [...banks.map(({ id }) => `BANK ${id}`), ...investments.map(({ id }) => `INVESTMENT ${id}`), typedIn]

  return (
    <Field label={t('goals.place')} hint={place === typedIn ? undefined : t('goals.placeHint')}>
      {(ids) => (
        <NativeSelect {...ids} value={place} onChange={(event) => onChange(event.target.value)}>
          <NativeSelectOption value={typedIn}>{t('goals.typeIt')}</NativeSelectOption>
          {banks.length > 0 && (
            <NativeSelectOptGroup label={t('nav.banking')}>
              {banks.map((account) => (
                <NativeSelectOption key={account.id} value={`BANK ${account.id}`}>
                  {bankAccountName(account)}
                </NativeSelectOption>
              ))}
            </NativeSelectOptGroup>
          )}
          {investments.length > 0 && (
            <NativeSelectOptGroup label={t('nav.investments')}>
              {investments.map((account) => (
                <NativeSelectOption key={account.id} value={`INVESTMENT ${account.id}`}>
                  {account.displayName}
                </NativeSelectOption>
              ))}
            </NativeSelectOptGroup>
          )}
          {/* Closed since, or not loaded yet */}
          {!listed.includes(place) && <NativeSelectOption value={place}>{t('goals.otherPlace')}</NativeSelectOption>}
        </NativeSelect>
      )}
    </Field>
  )
}

const Remove = ({ goal, onDone }: { goal: Goal; onDone: () => void }) => {
  const { t } = useTranslation()
  const remove = useRemoveGoal()
  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="remove-goal">
      <h3 id="remove-goal" className="font-semibold">
        {t('goals.removeTitle')}
      </h3>
      <p className="text-sm text-muted-foreground">{t('goals.removeHint')}</p>
      <ErrorMessage error={remove.error} />
      <Button variant="destructive" disabled={remove.isPending} onClick={() => remove.mutate(goal.id, { onSuccess: onDone })}>
        {t('goals.remove')}
      </Button>
    </section>
  )
}
