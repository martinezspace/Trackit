import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useBonds, useRedeemBonds, useRemoveBonds, type BondPurchase } from '@/api/bonds'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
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
    <div className="grid gap-6">
      <div className="grid gap-3">
        <Facts>
          <Fact name={t('bonds.quantityBought')}>{format.quantity(String(quantity))}</Fact>
          {held !== quantity && <Fact name={t('bonds.held')}>{format.quantity(String(held))}</Fact>}
          <Fact name={t('bonds.boughtOn')}>{format.date(boughtOn)}</Fact>
          <Fact name={t('bonds.due')}>{format.date(maturesOn)}</Fact>
          {held > 0 && <Fact name={t('bonds.rateNow')}>{rateText(ratePct)}</Fact>}
          {held > 0 && <Fact name={t('bonds.worth')}>{format.money(value)}</Fact>}
        </Facts>
        <ButtonLink variant="secondary" to={instrumentPage(instrumentId)}>
          {t('bonds.seeMore')}
        </ButtonLink>
      </div>
      {held > 0 && <Redeem purchase={purchase} onDone={onDone} />}
      <Remove purchase={purchase} onDone={onDone} />
    </div>
  )
}

const Redeem = ({ purchase, onDone }: Props) => {
  const { t } = useTranslation()
  const redeem = useRedeemBonds(purchase.id)
  const [date, setDate] = useState(today)
  const [quantity, setQuantity] = useState(String(purchase.held))

  const save = (event: FormEvent) => {
    event.preventDefault()
    redeem.mutate({ date, quantity: Number(quantity) }, { onSuccess: onDone })
  }

  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="redeem-bonds">
      <h3 id="redeem-bonds" className="font-semibold">
        {t('bonds.redeemTitle')}
      </h3>
      <p className="text-sm text-muted-foreground">{t('bonds.redeemHint')}</p>
      <form className="grid gap-4" onSubmit={save}>
        <div className="grid grid-cols-2 gap-3">
          <Field label={t('bonds.redeemedOn')}>
            {(ids) => (
              <Input
                {...ids}
                type="date"
                required
                min={purchase.boughtOn}
                max={today()}
                value={date}
                onChange={(event) => setDate(event.target.value)}
              />
            )}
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
    </section>
  )
}

const Remove = ({ purchase, onDone }: Props) => {
  const { t } = useTranslation()
  const remove = useRemoveBonds()

  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="remove-bonds">
      <h3 id="remove-bonds" className="font-semibold">
        {t('bonds.removeTitle')}
      </h3>
      <p className="text-sm text-muted-foreground">{t('bonds.removeHint')}</p>
      <ErrorMessage error={remove.error} />
      <Button variant="destructive" disabled={remove.isPending} onClick={() => remove.mutate(purchase.id, { onSuccess: onDone })}>
        {t('bonds.remove')}
      </Button>
    </section>
  )
}
