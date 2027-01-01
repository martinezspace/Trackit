import { Check } from 'lucide-react'
import { useId } from 'react'
import { useTranslation } from 'react-i18next'
import { paletteNow, palettes, setPalette, useColours, type Palette } from '@/lib/colours'

/** The palette's own colours, whichever one the app has now */
export const PaletteSample = ({ palette, className = '' }: { palette: Palette; className?: string }) => (
  <span
    className={`flex shrink-0 items-center justify-center gap-1.75 rounded-lg border bg-sky ${className}`}
    data-palette={palette}
    aria-hidden
  >
    <span className="aspect-square w-1/5 max-w-5 rounded-full bg-(--primary)" />
    <span className="aspect-square w-1/5 max-w-5 rounded-full bg-(--blue)" />
    <span className="aspect-square w-1/5 max-w-5 rounded-full bg-(--foreground)" />
  </span>
)

/** The colours of the whole app, changed as soon as one is picked. */
export const Palettes = ({ small = false }: { small?: boolean }) => {
  const { t } = useTranslation()
  const name = useId()
  const now = paletteNow(useColours())

  return (
    <fieldset className={small ? 'grid gap-1' : 'grid gap-3 desktop:grid-cols-2'}>
      <legend className="sr-only">{t('settings.palette')}</legend>
      {palettes.map((palette) => (
        <label
          key={palette}
          className={`grid cursor-pointer items-center transition-colors hover:bg-accent has-checked:bg-accent has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring ${small ? 'min-h-11 grid-cols-[3.25rem_minmax(0,1fr)_auto] gap-3 rounded-lg px-1.5' : 'grid-cols-[6.5rem_minmax(0,1fr)_auto] gap-4 rounded-xl border p-2.5 pr-4 has-checked:border-primary'}`}
        >
          <input
            type="radio"
            className="sr-only"
            name={name}
            checked={now === palette}
            onChange={() => setPalette(palette)}
          />
          <PaletteSample palette={palette} className={small ? 'h-8 gap-1' : 'h-15.5'} />
          <span className="grid leading-snug">
            <span className="font-semibold">{t(`settings.palettes.${palette}.name`)}</span>
            {!small && <span className="text-sm text-muted-foreground">{t(`settings.palettes.${palette}.hint`)}</span>}
          </span>
          <Check className={`text-primary ${now === palette ? '' : 'invisible'}`} size={19} aria-hidden />
        </label>
      ))}
    </fieldset>
  )
}
