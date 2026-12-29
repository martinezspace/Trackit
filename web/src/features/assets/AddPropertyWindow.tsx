import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useAddProperty, type Place, type Property } from '@/api/assets'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { today } from '@/lib/netWorth'
import { AddressPicker } from './AddressPicker'
import { AmountInput } from './AmountInput'
import { earliestDay, propertyTypes } from './property'
import { PropertyIcon } from './PropertyIcon'

/** Adds a flat, house or land. A flat can be estimated, and anything else needs what the user says it's worth. */
export const AddPropertyWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const add = useAddProperty()

  const [type, setType] = useState<Property['type']>('FLAT')
  const [name, setName] = useState<string>()
  const [typesValue, setTypesValue] = useState(false)
  const [place, setPlace] = useState<Place | null>(null)
  const [area, setArea] = useState('')
  const [value, setValue] = useState('')
  const [boughtOn, setBoughtOn] = useState('')
  const [boughtFor, setBoughtFor] = useState('')
  const [share, setShare] = useState('100')
  const [needsPlace, setNeedsPlace] = useState(false)

  const estimated = type === 'FLAT' && !typesValue
  // The name follows the type until it's changed
  const shownName = name ?? t(`assets.types.${type}`)

  const save = (event: FormEvent) => {
    event.preventDefault()
    setNeedsPlace(estimated && !place)
    if (estimated && !place) return
    add.mutate(
      {
        type,
        name: shownName,
        sharePct: Number(share),
        ...(estimated ? { place: place!, area: Number(area) } : { value: Number(value) }),
        ...(boughtOn && boughtFor && { boughtOn, boughtFor: Number(boughtFor) }),
      },
      { onSuccess: (id) => navigate(`/assets/${id}`, { replace: true, preventScrollReset: true }) },
    )
  }

  return (
    <Window
      title={t('assets.add')}
      description={t('assets.addHint')}
      onClose={() => navigate('/assets', { replace: true, preventScrollReset: true })}
    >
      <form className="grid gap-5" onSubmit={save}>
        <fieldset>
          <legend className="mb-2 text-sm font-semibold">{t('assets.type')}</legend>
          <div className="grid gap-2.5 desktop:grid-cols-2">
            {propertyTypes.map((each) => (
              <ChoiceTile
                key={each}
                name="type"
                icon={<PropertyIcon type={each} />}
                title={t(`assets.types.${each}`)}
                subtitle={t(`assets.typesAbout.${each}`)}
                checked={type === each}
                onChange={() => setType(each)}
              />
            ))}
          </div>
        </fieldset>

        {type === 'FLAT' && (
          <fieldset>
            <legend className="mb-2 text-sm font-semibold">{t('assets.how')}</legend>
            <div className="grid gap-2.5 desktop:grid-cols-2">
              <ChoiceTile
                name="how"
                icon={null}
                title={t('assets.estimateIt')}
                subtitle={t('assets.estimateItAbout')}
                checked={!typesValue}
                onChange={() => setTypesValue(false)}
              />
              <ChoiceTile
                name="how"
                icon={null}
                title={t('assets.typeIt')}
                subtitle={t('assets.typeItAbout')}
                checked={typesValue}
                onChange={() => setTypesValue(true)}
              />
            </div>
          </fieldset>
        )}

        {estimated ? (
          <>
            <AddressPicker place={place} onChange={setPlace} />
            <Field label={t('assets.area')} hint={t('assets.areaHint')}>
              {(ids) => <AmountInput {...ids} required max={10_000_000} value={area} onChange={setArea} />}
            </Field>
          </>
        ) : (
          <Field label={t('assets.worth')} hint={t('assets.whole')}>
            {(ids) => <AmountInput {...ids} required value={value} onChange={setValue} />}
          </Field>
        )}

        <Field label={t('assets.name')}>
          {(ids) => <Input {...ids} required maxLength={100} value={shownName} onChange={(event) => setName(event.target.value)} />}
        </Field>

        <fieldset className="grid gap-2">
          <legend className="mb-1 text-sm font-semibold">{t('assets.bought')}</legend>
          <p className="text-sm text-muted-foreground">{t('assets.boughtHint')}</p>
          <div className="grid grid-cols-2 gap-3">
            <Field label={t('assets.boughtOn')}>
              {(ids) => (
                <Input
                  {...ids}
                  type="date"
                  required={boughtFor !== ''}
                  min={earliestDay}
                  max={today()}
                  value={boughtOn}
                  onChange={(event) => setBoughtOn(event.target.value)}
                />
              )}
            </Field>
            <Field label={t('assets.boughtFor')}>
              {(ids) => <AmountInput {...ids} required={boughtOn !== ''} value={boughtFor} onChange={setBoughtFor} />}
            </Field>
          </div>
        </fieldset>

        <Field label={t('assets.share')} hint={t('assets.shareHint')}>
          {(ids) => <AmountInput {...ids} required max={100} value={share} onChange={setShare} />}
        </Field>

        {needsPlace && !place && (
          <p className="font-medium text-destructive" role="alert">
            {t('assets.findFirst')}
          </p>
        )}
        <ErrorMessage error={add.error} />
        <Button type="submit" disabled={add.isPending}>
          {add.isPending ? t(estimated ? 'assets.estimating' : 'assets.saving') : t('assets.add')}
        </Button>
      </form>
    </Window>
  )
}
