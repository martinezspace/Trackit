import { Trash2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import {
  useAddPropertyValue,
  useEstimateProperty,
  useProperties,
  useRemovePropertyValue,
  type Property,
  type PropertyEstimate,
} from '@/api/assets'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { today } from '@/lib/netWorth'
import { AmountInput } from './AmountInput'
import { earliestDay, isOverAYearAgo, useValueSource } from './property'

const registerPage = 'https://www.geoportal.gov.pl/pl/dane/rejestr-cen-nieruchomosci-rcn/'

/** One property: what it's worth, where that comes from, and typing in another value. */
export const PropertyWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { propertyId } = useParams()
  const properties = useProperties()
  const property = properties.data?.find(({ id }) => id === propertyId)

  return (
    <Window
      title={property?.name ?? t('assets.property')}
      description={property?.place?.address}
      onClose={() => navigate('/assets', { replace: true, preventScrollReset: true })}
    >
      <QueryState query={properties}>
        {() => (property ? <Details property={property} /> : <p>{t('assets.notFound')}</p>)}
      </QueryState>
    </Window>
  )
}

const Details = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const sourceOf = useValueSource()
  const { id, soldOn, value, values, sharePct, estimated, estimate } = property
  const share = Number(sharePct) < 100 && t('assets.yourShare', { share: format.decimal(Number(sharePct)) })

  return (
    <div className="grid gap-6">
      <div className="grid gap-3">
        <div>
          {values.length > 0 && !soldOn && (
            <p className="text-4xl font-light tracking-tight">
              {format.money(value, 0)} <span className="text-base text-muted-foreground">{currency}</span>
            </p>
          )}
          <p className="text-muted-foreground">{[sourceOf(property), share].filter(Boolean).join(', ')}</p>
        </div>
        {!soldOn && estimated && estimate && <Basis estimate={estimate} currency={currency} />}
        {!soldOn && <Estimating property={property} />}
        <ButtonLink className="justify-self-start" variant="secondary" to={`/assets/${id}/edit`} replace preventScrollReset>
          {t('assets.edit')}
        </ButtonLink>
      </div>
      {!soldOn && <OwnValue property={property} />}
      <Values property={property} />
    </div>
  )
}

/** What the estimate is worth: how much prices differ, and how many sales it's from. */
const Basis = ({ estimate, currency }: { estimate: PropertyEstimate; currency: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { low, high, sales, distance, newestSale } = estimate
  const amount = (of: string | null) => `${format.money(of, 0)} ${currency}`
  const far = distance < 1000 ? t('assets.metres', { count: distance }) : t('assets.kilometres', { count: Math.ceil(distance / 1000) })

  return (
    <div className="grid gap-2">
      <p>{t('assets.range', { low: amount(low), high: amount(high) })}</p>
      <p>{t('assets.basedOn', { count: sales, distance: far, day: format.date(newestSale) })}</p>
      {isOverAYearAgo(newestSale) && <p>{t('assets.late')}</p>}
      <p className="text-sm text-muted-foreground">
        {t('assets.cantKnow')} {t('assets.source')}{' '}
        <a className="underline hover:text-foreground" href={registerPage} target="_blank" rel="noreferrer">
          Rejestr Cen Nieruchomości
        </a>
        .
      </p>
    </div>
  )
}

/** Getting an estimate where there's none, or why there isn't. */
const Estimating = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const estimate = useEstimateProperty()
  const { id, type, estimated, canBeEstimated, checkedOn } = property

  if (type !== 'FLAT') return null
  if (!canBeEstimated) {
    return (
      <p className="text-sm">
        {t('assets.needsAddress')}{' '}
        <ButtonLink className="h-auto p-0 text-sm" variant="link" to={`/assets/${id}/edit`} replace preventScrollReset>
          {t('assets.addAddress')}
        </ButtonLink>
      </p>
    )
  }
  const tooFew = estimated && checkedOn !== null && !property.estimate
  if (tooFew) return <p>{t('assets.tooFew')}</p>
  // It's repeated by itself every month
  if (estimated && checkedOn !== null) return null
  return (
    <div className="grid justify-items-start gap-2.5">
      {estimated && <p>{t('assets.notYet')}</p>}
      <ErrorMessage error={estimate.error} />
      <Button variant={estimated ? 'default' : 'secondary'} disabled={estimate.isPending} onClick={() => estimate.mutate(id)}>
        {t(estimate.isPending ? 'assets.estimating' : estimated ? 'assets.tryAgain' : 'assets.estimateNow')}
      </Button>
    </div>
  )
}

const OwnValue = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const add = useAddPropertyValue(property.id)
  const [date, setDate] = useState(today)
  const [value, setValue] = useState('')

  const save = (event: FormEvent) => {
    event.preventDefault()
    add.mutate({ date, value: Number(value) }, { onSuccess: () => setValue('') })
  }

  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="own-value">
      <h3 id="own-value" className="font-semibold">
        {t('assets.ownTitle')}
      </h3>
      <p className="text-sm text-muted-foreground">
        {t(property.estimated ? 'assets.ownHint' : 'assets.ownHintPlain')}
        {Number(property.sharePct) < 100 && ` ${t('assets.whole')}`}
      </p>
      <form className="grid gap-4" onSubmit={save}>
        <div className="grid grid-cols-2 gap-3">
          <Field label={t('assets.day')}>
            {(ids) => (
              <Input {...ids} type="date" required min={earliestDay} max={today()} value={date} onChange={(event) => setDate(event.target.value)} />
            )}
          </Field>
          <Field label={t('assets.value')}>{(ids) => <AmountInput {...ids} required value={value} onChange={setValue} />}</Field>
        </div>
        <ErrorMessage error={add.error} />
        <Button type="submit" variant="outline" disabled={add.isPending}>
          {t(add.isPending ? 'assets.saving' : 'assets.save')}
        </Button>
      </form>
    </section>
  )
}

const Values = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const remove = useRemovePropertyValue(property.id)
  const { values, estimated, sharePct } = property
  if (values.length === 0) return null

  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="values">
      <h3 id="values" className="font-semibold">
        {t(Number(sharePct) < 100 ? 'assets.historyWhole' : 'assets.history')}
      </h3>
      <ErrorMessage error={remove.error} />
      <ul className="divide-y">
        {values.map(({ date, value, source }) => (
          <li key={date} className="flex min-h-12 items-center gap-3">
            <span className="min-w-0 flex-1">
              {format.date(date)} <span className="text-sm text-muted-foreground">{t(`assets.sources.${source}`)}</span>
            </span>
            <span className="font-semibold">{format.money(value, 0)}</span>
            {/* Something has to say what it's worth, and the next estimate would only bring this one back */}
            {(estimated ? source !== 'ESTIMATE' : values.length > 1) && (
              <Button
                variant="ghost"
                size="icon"
                aria-label={t('assets.removeValue', { day: format.date(date) })}
                disabled={remove.isPending}
                onClick={() => remove.mutate(date)}
              >
                <Trash2 aria-hidden />
              </Button>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
