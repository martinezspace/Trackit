import { useEffect, useRef, useState } from 'react'
import { flushSync } from 'react-dom'
import { useTranslation } from 'react-i18next'
import { useHouseNumbers, useStreets, useTowns, type Place, type Street, type Town } from '@/api/assets'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { SuggestionInput } from '@/components/SuggestionInput'
import { Button } from '@/components/ui/button'
import { matchNumbers, matchStreets } from './address'

type Props = { place: Place | null; onChange: (place: Place | null) => void }

/** Finds an address, so that TrackOwn knows where the flat is: a town, then its street, then a number. */
export const AddressPicker = ({ place, onChange }: Props) => {
  const { t } = useTranslation()
  // Whoever changes an address goes on typing, but nobody starts in the middle of the form
  const [changing, setChanging] = useState(false)

  const change = useRef<HTMLButtonElement>(null)

  const find = (found: Place) => {
    flushSync(() => onChange(found))
    // The field that was typed in is gone
    change.current?.focus()
  }

  if (!place) return <Search isNext={changing} onFind={find} />
  return (
    <div className="grid gap-1.5">
      <p className="text-sm font-semibold">{t('assets.address')}</p>
      <div className="flex items-center justify-between gap-3 rounded-lg border py-1.5 pr-1.5 pl-3.5">
        <p className="min-w-0 break-words">{place.address}</p>
        <Button
          ref={change}
          variant="ghost"
          onClick={() => {
            setChanging(true)
            onChange(null)
          }}
        >
          {t('assets.changeAddress')}
        </Button>
      </div>
    </div>
  )
}

const Search = ({ isNext, onFind }: { isNext: boolean; onFind: (place: Place) => void }) => {
  const { t } = useTranslation()
  const [town, setTown] = useState<Town | null>(null)
  const [street, setStreet] = useState<Street | null>(null)
  const [typedTown, setTypedTown] = useState('')
  const [typedStreet, setTypedStreet] = useState('')
  const [typedNumber, setTypedNumber] = useState('')

  const settledTown = useSettled(typedTown.trim())
  const towns = useTowns(settledTown)
  const streets = useStreets(town?.id)
  // Villages can have none, and then the number is all there is
  const hasStreets = streets.data?.length !== 0
  const ready = town !== null && (street !== null || !hasStreets)
  const numbers = useHouseNumbers(ready ? { townId: town.id, streetId: street?.id } : undefined)

  const statusOf = (query: { isError: boolean; data?: unknown }, nothing: string) =>
    query.isError ? t('assets.cantSuggest') : query.data ? nothing : t('assets.finding')

  return (
    <div className="grid gap-3">
      <Field label={t('assets.town')}>
        {(ids) => (
          <SuggestionInput
            {...ids}
            isNext={isNext}
            value={town && { ...town, about: town.where }}
            suggestions={typedTown.trim() ? (towns.data ?? []).map((each) => ({ ...each, about: each.where })) : []}
            status={typedTown.trim() ? statusOf(towns, t('assets.noTown')) : t('assets.startTyping')}
            onType={setTypedTown}
            onChoose={(chosen) => {
              setTown(chosen)
              setStreet(null)
              setTypedStreet('')
              setTypedNumber('')
            }}
          />
        )}
      </Field>
      {town && (
        <div className={hasStreets ? 'grid items-start gap-3 desktop:grid-cols-[1fr_7rem]' : 'grid'}>
          {hasStreets && (
            <Field key={town.id} label={t('assets.street')}>
              {(ids) => (
                <SuggestionInput
                  {...ids}
                  isNext
                  value={street}
                  suggestions={matchStreets(streets.data ?? [], typedStreet)}
                  status={statusOf(streets, t('assets.noStreet'))}
                  onType={setTypedStreet}
                  onChoose={(chosen) => {
                    setStreet(chosen)
                    setTypedNumber('')
                  }}
                />
              )}
            </Field>
          )}
          {ready && (
            <Field key={street?.id} label={t('assets.number')}>
              {(ids) => (
                <SuggestionInput
                  {...ids}
                  isNext
                  align={hasStreets ? 'end' : 'start'}
                  value={null}
                  suggestions={matchNumbers(numbers.data ?? [], typedNumber).map(({ number, near, place }) => ({
                    id: number,
                    name: number,
                    place,
                    about: near && t('assets.near', { number: near }),
                  }))}
                  status={statusOf(numbers, t('assets.noNumber'))}
                  onType={setTypedNumber}
                  onChoose={(chosen) => chosen && onFind(chosen.place)}
                />
              )}
            </Field>
          )}
        </div>
      )}
      <ErrorMessage error={towns.error ?? streets.error ?? numbers.error} />
      <p className="text-sm text-muted-foreground">{t('assets.addressHint')}</p>
    </div>
  )
}

/** The text once typing stops for a moment, so that not every letter is asked about. */
const useSettled = (text: string) => {
  const [settled, setSettled] = useState(text)
  useEffect(() => {
    const timer = setTimeout(() => setSettled(text), 150)
    return () => clearTimeout(timer)
  }, [text])
  return settled
}
