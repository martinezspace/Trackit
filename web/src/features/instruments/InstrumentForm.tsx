import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useConfirmInstrument, useUndoMerge, type Instrument, type InstrumentType } from '@/api/instruments'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { InstrumentTile } from '@/components/InstrumentTile'
import { Button } from '@/components/ui/button'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { countriesIn } from '@/lib/countries'

// Treasury bonds aren't a choice: they're added with their series, on an account of their own
const types: InstrumentType[] = ['STOCK', 'ETF', 'BOND', 'FUND', 'OTHER']
const different = 'different'

type Related = Instrument['merged'][number]
const describe = ({ ticker, isin }: Related) => [ticker, isin].filter(Boolean).join(', ')

type Props = {
  instrument: Instrument
  /** All of the user's instruments */
  all: Instrument[]
  /** Ids of those the user just compared it with */
  compared?: string[]
  /** Gets the id that stays, which is another one after a merge */
  onSaved: (id: string) => void
  onSkip?: () => void
}

/** What an instrument is, and whether it's the same share as another one. Give it the instrument's id as key. */
export const InstrumentForm = ({ instrument, all, compared = [], onSaved, onSkip }: Props) => {
  const { t, i18n } = useTranslation()
  const confirm = useConfirmInstrument()
  const undoMerge = useUndoMerge()
  const [type, setType] = useState(instrument.type)
  const [country, setCountry] = useState(instrument.country ?? '')
  // Only what the user chose is saved, not our guess. It goes by the kind, so another kind is a new question.
  const [okiAnswer, setOkiAnswer] = useState<boolean>()
  const okiTaxFree = okiAnswer ?? (type === instrument.type ? instrument.okiTaxFree : null)
  const { name, confirmed, possibleDuplicates, keptSeparate, merged } = instrument
  // Confirming it answered this question with a no, which can still be changed
  const [same, setSame] = useState(confirmed ? different : undefined)
  const duplicates = [...possibleDuplicates, ...keptSeparate].filter(({ id }) => !compared.includes(id))

  const save = (event: FormEvent) => {
    event.preventDefault()
    const sameAs = all.find(({ id }) => id === same)
    confirm.mutate(
      { instrument, type, country: country || null, okiTaxFree: okiAnswer ?? null, sameAs },
      { onSuccess: onSaved },
    )
  }

  return (
    <form className="grid gap-5" onSubmit={save}>
      <div className="flex items-center gap-3">
        <InstrumentTile id={instrument.id} name={name} />
        <div className="min-w-0">
          <p className="font-semibold break-words">{name}</p>
          <p className="text-sm text-muted-foreground">{describe(instrument)}</p>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3">
        <Field label={t('instruments.whatIsIt')}>
          {(ids) => (
            <NativeSelect
              {...ids}
              className="w-full"
              value={type}
              onChange={(event) => setType(event.target.value as InstrumentType)}
            >
              {types.map((each) => (
                <NativeSelectOption key={each} value={each}>
                  {t(`instruments.kinds.${each}`)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
        <Field label={t('instruments.country')}>
          {(ids) => (
            <NativeSelect {...ids} className="w-full" value={country} onChange={(event) => setCountry(event.target.value)}>
              <NativeSelectOption value="">{t('instruments.unknownCountry')}</NativeSelectOption>
              {countriesIn(i18n.language).map(({ code, name: countryName }) => (
                <NativeSelectOption key={code} value={code}>
                  {countryName}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
      </div>

      {instrument.onOki && (
        <Field label={t('instruments.okiTaxFree')} hint={t('instruments.okiTaxFreeHint')}>
          {(ids) => (
            <NativeSelect
              {...ids}
              className="w-full"
              value={okiTaxFree === null ? '' : String(okiTaxFree)}
              onChange={(event) => setOkiAnswer(event.target.value === 'true')}
            >
              {okiTaxFree === null && <NativeSelectOption value="">{t('instruments.okiUnknown')}</NativeSelectOption>}
              <NativeSelectOption value="true">{t('instruments.okiYes')}</NativeSelectOption>
              <NativeSelectOption value="false">{t('instruments.okiNo')}</NativeSelectOption>
            </NativeSelect>
          )}
        </Field>
      )}

      {duplicates.length > 0 && (
        <fieldset>
          <legend className="text-sm font-semibold">{t('instruments.sameQuestion')}</legend>
          <p className="mb-2 text-sm text-muted-foreground">{t('instruments.sameHint')}</p>
          <div className="grid gap-2.5">
            {duplicates.map((other) => (
              <ChoiceTile
                key={other.id}
                name="same"
                required
                icon={<InstrumentTile id={other.id} name={other.name} />}
                title={t('instruments.same', { name: other.name })}
                subtitle={describe(other)}
                checked={same === other.id}
                onChange={() => setSame(other.id)}
              />
            ))}
            <ChoiceTile
              name="same"
              required
              icon={null}
              title={t('instruments.different')}
              checked={same === different}
              onChange={() => setSame(different)}
            />
          </div>
        </fieldset>
      )}

      {merged.length > 0 && (
        <section>
          <h3 className="text-sm font-semibold">{t('instruments.merged')}</h3>
          <ul>
            {merged.map((other) => (
              <li key={other.id} className="flex items-center justify-between gap-3">
                <span className="min-w-0">
                  {other.name} <span className="text-sm text-muted-foreground">{describe(other)}</span>
                </span>
                <Button variant="ghost" disabled={undoMerge.isPending} onClick={() => undoMerge.mutate(other.id)}>
                  {t('instruments.separate')}
                </Button>
              </li>
            ))}
          </ul>
        </section>
      )}

      <ErrorMessage error={confirm.error ?? undoMerge.error} />
      <div className="flex flex-wrap gap-2.5">
        <Button className="flex-1" type="submit" disabled={confirm.isPending}>
          {t(confirmed ? 'instruments.save' : 'instruments.confirm')}
        </Button>
        {onSkip && (
          <Button variant="outline" onClick={onSkip}>
            {t('instruments.skip')}
          </Button>
        )}
      </div>
    </form>
  )
}
