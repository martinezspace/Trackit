import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useChangeProperty, useProperties, useRemoveProperty, type Property } from '@/api/assets'
import { AmountInput } from '@/components/AmountInput'
import { DateInput } from '@/components/DateInput'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { today } from '@/lib/netWorth'
import { AddressPicker } from './AddressPicker'
import { earliestDay } from './property'

/** Its name, address and share, the day it was sold, and removing it. */
export const EditPropertyWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { propertyId } = useParams()
  const properties = useProperties()
  const property = properties.data?.find(({ id }) => id === propertyId)
  const back = () => navigate(`/assets/${propertyId}`, { replace: true, preventScrollReset: true })

  return (
    <Window title={t('assets.edit')} onClose={back}>
      <QueryState query={properties}>
        {() =>
          property ? (
            <div className="grid gap-6">
              <Edit property={property} onDone={back} />
              <Remove property={property} />
            </div>
          ) : (
            <p>{t('assets.notFound')}</p>
          )
        }
      </QueryState>
    </Window>
  )
}

const Edit = ({ property, onDone }: { property: Property; onDone: () => void }) => {
  const { t } = useTranslation()
  const change = useChangeProperty(property.id)
  const [name, setName] = useState(property.name)
  const [place, setPlace] = useState(property.place)
  const [area, setArea] = useState(property.area ?? '')
  const [share, setShare] = useState(property.sharePct)
  const [soldOn, setSoldOn] = useState(property.soldOn ?? '')
  const isFlat = property.type === 'FLAT'

  const save = (event: FormEvent) => {
    event.preventDefault()
    change.mutate(
      {
        name,
        sharePct: Number(share),
        ...(place && { place }),
        ...(area && { area: Number(area) }),
        ...(soldOn && { soldOn }),
      },
      { onSuccess: onDone },
    )
  }

  return (
    <form className="grid gap-5" onSubmit={save}>
      <Field label={t('assets.name')}>
        {(ids) => <Input {...ids} required maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />}
      </Field>
      {isFlat && (
        <>
          <AddressPicker place={place} onChange={setPlace} />
          <Field label={t('assets.area')} hint={t('assets.areaHint')}>
            {(ids) => <AmountInput {...ids} max={10_000_000} value={area} onChange={setArea} />}
          </Field>
        </>
      )}
      <Field label={t('assets.share')} hint={t('assets.shareHint')}>
        {(ids) => <AmountInput {...ids} required max={100} value={share} onChange={setShare} />}
      </Field>
      <Field label={t('assets.sold')} hint={t('assets.soldHint')}>
        {(ids) => <DateInput {...ids} min={earliestDay} max={today()} value={soldOn} onChange={setSoldOn} />}
      </Field>
      <ErrorMessage error={change.error} />
      <Button type="submit" disabled={change.isPending}>
        {t(change.isPending ? 'assets.saving' : 'assets.save')}
      </Button>
    </form>
  )
}

const Remove = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const remove = useRemoveProperty()

  return (
    <section className="grid gap-2.5 border-t pt-5" aria-labelledby="remove-property">
      <h3 id="remove-property" className="font-semibold">
        {t('assets.removeTitle')}
      </h3>
      <p className="text-sm text-muted-foreground">{t('assets.removeHint')}</p>
      <ErrorMessage error={remove.error} />
      <Button
        variant="destructive"
        disabled={remove.isPending}
        onClick={() => remove.mutate(property.id, { onSuccess: () => navigate('/assets', { replace: true }) })}
      >
        {t('assets.remove')}
      </Button>
    </section>
  )
}
