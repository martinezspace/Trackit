import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useBonds, useRedeemBonds, useRemoveBonds, type BondPurchase } from '@/api/bonds'
import { ActionRow } from '@/components/ActionRow'
import { ButtonLink } from '@/components/ButtonLink'
import { DateInput } from '@/components/DateInput'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { SumLine } from '@/components/SumLine'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useRateText } from '@/lib/bonds'
import { instrumentPage } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'

/** Bonds bought together: what they're worth, giving some back early, and removing them. */
export const BondWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { accountId, purchaseId } = useParams()
  const bonds = useBonds(accountId!)
  const purchase = bonds.data?.find(({ id }) => id === purchaseId)
  const back = () => navigate(`/investments/accounts/${accountId}`, { replace: true, preventScrollReset: true })

  return (
    <Window title={purchase?.series ?? t('bonds.title')} onClose={back}>
      <QueryState query={bonds}>
        {() => (purchase ? <Details purchase={purchase} onDone={back} /> : <p>{t('bonds.notFound')}</p>)}
      </QueryState>
    </Window>
  )
}

type Props = { purchase: BondPurchase; onDone: () => void }

const Details = ({ purchase, onDone }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rateText = useRateText()
  const { instrumentId, boughtOn, maturesOn, quantity, held, ratePct, value } = purchase

  return (
    <div className="grid gap-4">
      <dl className="divide-y">
        <SumLine plain name={t('bonds.quantityBought')}>
          {format.quantity(String(quantity))}
        </SumLine>
        {held !== quantity && (
          <SumLine plain name={t('bonds.held')}>
            {format.quantity(String(held))}
          </SumLine>
        )}
        <SumLine plain name={t('bonds.boughtOn')}>
          {format.date(boughtOn)}
        </SumLine>
        <SumLine plain name={t('bonds.due')}>
          {format.date(maturesOn)}
        </SumLine>
        {held > 0 && (
          <SumLine plain name={t('bonds.rateNow')}>
            {rateText(ratePct)}
          </SumLine>
        )}
        {held > 0 && (
          <SumLine plain name={t('bonds.worth')}>
            {format.money(value)}
          </SumLine>
        )}
      </dl>
      <div className="divide-y border-t">
        {held > 0 && <Redeem purchase={purchase} onDone={onDone} />}
        <Remove purchase={purchase} onDone={onDone} />
      </div>
      <WindowActions>
        <ButtonLink to={instrumentPage(instrumentId)}>{t('bonds.seeMore')}</ButtonLink>
      </WindowActions>
    </div>
  )
}

const Redeem = ({ purchase, onDone }: Props) => {
  const { t } = useTranslation()
  const redeem = useRedeemBonds(purchase.id)
  const [asking, setAsking] = useState(false)
  const [date, setDate] = useState(today)
  const [quantity, setQuantity] = useState(String(purchase.held))

  const save = (event: FormEvent) => {
    event.preventDefault()
    redeem.mutate({ date, quantity: Number(quantity) }, { onSuccess: onDone })
  }

  return (
    <ActionRow
      title={t('bonds.redeemTitle')}
      hint={t('bonds.redeemHint')}
      action={
        !asking && (
          <Button variant="outline" onClick={() => setAsking(true)}>
            {t('bonds.redeemOpen')}
          </Button>
        )
      }
    >
      {asking && (
        <form className="grid gap-4" onSubmit={save}>
          <div className="grid grid-cols-2 gap-3">
            <Field label={t('bonds.redeemedOn')}>
              {(ids) => <DateInput {...ids} required min={purchase.boughtOn} max={today()} value={date} onChange={setDate} />}
            </Field>
            <Field label={t('bonds.quantity')}>
              {(ids) => (
                <Input
                  {...ids}
                  type="number"
                  inputMode="numeric"
                  required
                  min={1}
                  max={purchase.held}
                  value={quantity}
                  onChange={(event) => setQuantity(event.target.value)}
                />
              )}
            </Field>
          </div>
          <ErrorMessage error={redeem.error} />
          <Button type="submit" variant="outline" disabled={redeem.isPending}>
            {t(redeem.isPending ? 'accounts.saving' : 'bonds.redeem')}
          </Button>
        </form>
      )}
    </ActionRow>
  )
}

const Remove = ({ purchase, onDone }: Props) => {
  const { t } = useTranslation()
  const remove = useRemoveBonds()

  return (
    <ActionRow
      title={t('bonds.removeTitle')}
      hint={t('bonds.removeHint')}
      action={
        <Button variant="destructive" disabled={remove.isPending} onClick={() => remove.mutate(purchase.id, { onSuccess: onDone })}>
          {t('bonds.remove')}
        </Button>
      }
    >
      <ErrorMessage error={remove.error} />
    </ActionRow>
  )
}
