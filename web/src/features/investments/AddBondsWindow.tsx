import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useBondOffer, useBuyBonds, type BondOffer } from '@/api/bonds'
import { ChoiceTile } from '@/components/ChoiceTile'
import { DateInput } from '@/components/DateInput'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useLaterRateText, useRateText } from '@/lib/bonds'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'

/** Adds treasury bonds to an account. The day comes first, because each month has its own series. */
export const AddBondsWindow = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const accountId = useParams().accountId!
  const buy = useBuyBonds()

  const [boughtOn, setBoughtOn] = useState(today)
  const [kind, setKind] = useState<BondOffer['kind']>()
  const [quantity, setQuantity] = useState('')
  const [exchanged, setExchanged] = useState(false)
  const offer = useBondOffer(boughtOn)
  // The kind stays when the day changes, and its series follows
  const chosen = offer.data?.find((each) => each.kind === kind)
  const back = () => navigate(`/investments/accounts/${accountId}`, { replace: true })

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (!chosen) return
    buy.mutate(
      {
        accountId,
        series: chosen.series,
        boughtOn,
        quantity: Number(quantity),
        exchanged: exchanged && chosen.exchangePrice !== null,
      },
      { onSuccess: back },
    )
  }

  return (
    <Window title={t('bonds.add')} description={t('bonds.addHint')} onClose={back}>
      <form className="grid gap-5" onSubmit={save}>
        <Field label={t('bonds.boughtOn')} hint={t('bonds.boughtOnHint')}>
          {(ids) => (
            <DateInput {...ids} required max={today()} value={boughtOn} onChange={setBoughtOn} />
          )}
        </Field>

        <ErrorMessage error={offer.error} />
        {offer.data && (
          <fieldset>
            <legend className="mb-2 text-sm font-semibold">{t('bonds.which')}</legend>
            {offer.data.every(({ ratePct }) => ratePct === null) && (
              <p className="mb-2.5 text-sm text-muted-foreground">{t('bonds.notPublished')}</p>
            )}
            <div className="grid gap-2.5 desktop:grid-cols-2">
              {offer.data.map((each) => (
                <SeriesTile key={each.kind} offer={each} checked={kind === each.kind} onChange={() => setKind(each.kind)} />
              ))}
            </div>
          </fieldset>
        )}

        {chosen && (
          <>
            <Field label={t('bonds.quantity')} hint={t('bonds.quantityHint')}>
              {(ids) => (
                <Input
                  {...ids}
                  type="number"
                  inputMode="numeric"
                  required
                  min={1}
                  max={1_000_000}
                  value={quantity}
                  onChange={(event) => setQuantity(event.target.value)}
                />
              )}
            </Field>
            {chosen.exchangePrice !== null && Number(chosen.exchangePrice) < 100 && (
              <label className="flex min-h-11 items-center gap-3">
                <input
                  type="checkbox"
                  className="size-5 shrink-0 accent-primary"
                  checked={exchanged}
                  onChange={(event) => setExchanged(event.target.checked)}
                />
                {t('bonds.exchanged', { price: format.price(chosen.exchangePrice, 'PLN') })}
              </label>
            )}
          </>
        )}

        <ErrorMessage error={buy.error} />
        <WindowActions onCancel={back}>
          <Button type="submit" disabled={!chosen || buy.isPending}>
            {t(buy.isPending ? 'accounts.saving' : 'bonds.save')}
          </Button>
        </WindowActions>
      </form>
    </Window>
  )
}

type SeriesTileProps = { offer: BondOffer; checked: boolean; onChange: () => void }

const SeriesTile = ({ offer, checked, onChange }: SeriesTileProps) => {
  const { t } = useTranslation()
  const rateText = useRateText()
  const laterRateText = useLaterRateText()
  const { series, months, ratePct, basedOn } = offer
  const length = months < 12 ? t('bonds.months', { count: months }) : t('bonds.years', { count: months / 12 })
  const interest =
    ratePct === null
      ? null
      : basedOn === 'FIXED'
        ? t('bonds.fixedRate', { rate: rateText(ratePct) })
        : t(`bonds.firstRate.${basedOn}`, { rate: rateText(ratePct), later: laterRateText(offer) })

  return (
    <ChoiceTile
      name="series"
      required
      title={series}
      subtitle={[length, interest].filter(Boolean).join(', ')}
      checked={checked}
      onChange={onChange}
    />
  )
}
