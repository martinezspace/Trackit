import { useState, type KeyboardEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useAddressSearch, type Place } from '@/api/assets'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

type Props = { place: Place | null; onChange: (place: Place | null) => void }

/** Finds an address, so that TrackIt knows where the flat is. The only one that fits is chosen by itself. */
export const AddressPicker = ({ place, onChange }: Props) => {
  const { t } = useTranslation()
  const search = useAddressSearch()
  const [town, setTown] = useState('')
  const [street, setStreet] = useState('')
  const canSearch = town.trim() !== '' && street.trim() !== '' && !search.isPending

  const find = () =>
    search.mutate({ town, street }, { onSuccess: (found) => found.length === 1 && onChange(found[0]!) })

  // It's inside the property's form, which Enter would send
  const findOnEnter = (event: KeyboardEvent) => {
    if (event.key !== 'Enter') return
    event.preventDefault()
    if (canSearch) find()
  }

  if (place) {
    return (
      <div className="grid gap-1.5">
        <p className="text-sm font-semibold">{t('assets.address')}</p>
        <div className="flex items-center justify-between gap-3 rounded-lg border py-1.5 pr-1.5 pl-3.5">
          <p className="min-w-0 break-words">{place.address}</p>
          <Button
            variant="ghost"
            onClick={() => {
              search.reset()
              onChange(null)
            }}
          >
            {t('assets.changeAddress')}
          </Button>
        </div>
      </div>
    )
  }

  return (
    <div className="grid gap-3">
      <div className="grid items-start gap-3 desktop:grid-cols-2">
        <Field label={t('assets.town')}>
          {(ids) => (
            <Input {...ids} maxLength={100} autoComplete="off" value={town} onChange={(event) => setTown(event.target.value)} onKeyDown={findOnEnter} />
          )}
        </Field>
        <Field label={t('assets.street')} hint={t('assets.streetHint')}>
          {(ids) => (
            <Input {...ids} maxLength={150} autoComplete="off" value={street} onChange={(event) => setStreet(event.target.value)} onKeyDown={findOnEnter} />
          )}
        </Field>
      </div>
      <Button className="justify-self-start" variant="secondary" disabled={!canSearch} onClick={find}>
        {t(search.isPending ? 'assets.finding' : 'assets.find')}
      </Button>
      <ErrorMessage error={search.error} />
      {search.data?.length === 0 && <output>{t('assets.noAddress')}</output>}
      {search.data && search.data.length > 1 && (
        <section className="grid gap-1.5" aria-label={t('assets.whichAddress')}>
          <p className="text-sm font-semibold">{t('assets.whichAddress')}</p>
          <ul className="max-h-64 divide-y overflow-y-auto rounded-lg border">
            {search.data.map((each) => (
              <li key={`${each.north} ${each.east}`}>
                <button type="button" className="min-h-11 w-full px-3.5 py-2 text-left transition-colors hover:bg-accent" onClick={() => onChange(each)}>
                  {each.address}
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}
      <p className="text-sm text-muted-foreground">{t('assets.addressHint')}</p>
    </div>
  )
}
