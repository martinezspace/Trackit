import { useTranslation } from 'react-i18next'
import { OptionRow } from '@/components/OptionRow'
import { Palettes } from '@/components/Palettes'
import { Switch } from '@/components/Switch'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { paletteNow, palettes, setOtherPalette, useColours, type Palette } from '@/lib/colours'
import { setLessMotion, useLessMotion } from '@/lib/motion'
import { SettingsTopic } from './SettingsTopic'

/** The colours of the app, other ones for the other part of the day, and how much moves */
export const Colours = () => {
  const { t } = useTranslation()
  const colours = useColours()
  const lessMotion = useLessMotion()
  const now = paletteNow(colours)
  const other = colours.isNight ? colours.day : colours.night
  const hasOther = other !== now
  // The brightest for the day and the darkest for the night, unless that's what is shown already
  const usual: Palette = colours.isNight ? (now === 'day' ? 'dusk' : 'day') : now === 'night' ? 'dusk' : 'night'
  const name = t(colours.isNight ? 'settings.otherByDay' : 'settings.otherByNight')

  return (
    <SettingsTopic topic="colours">
      <Palettes />
      <ul className="divide-y">
        <OptionRow name={name} hint={t(colours.isNight ? 'settings.otherByDayHint' : 'settings.otherByNightHint')}>
          {hasOther && (
            <NativeSelect aria-label={name} value={other} onChange={({ target }) => setOtherPalette(target.value as Palette)}>
              {palettes
                .filter((palette) => palette !== now)
                .map((palette) => (
                  <NativeSelectOption key={palette} value={palette}>
                    {t(`settings.palettes.${palette}.name`)}
                  </NativeSelectOption>
                ))}
            </NativeSelect>
          )}
          <Switch label={name} checked={hasOther} onChange={(on) => setOtherPalette(on ? usual : now)} />
        </OptionRow>
        <OptionRow name={t('settings.lessMotion')} hint={t('settings.lessMotionHint')}>
          <Switch label={t('settings.lessMotion')} checked={lessMotion} onChange={setLessMotion} />
        </OptionRow>
      </ul>
    </SettingsTopic>
  )
}
