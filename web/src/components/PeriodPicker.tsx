import { CalendarDays } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { usePeriod } from '@/lib/choices'
import { presets } from '@/lib/period'

const DateRangeCalendar = lazy(() =>
  import('./DateRangeCalendar').then(({ DateRangeCalendar }) => ({ default: DateRangeCalendar })),
)

export const PeriodPicker = () => {
  const { t } = useTranslation()
  const { period, setPeriod } = usePeriod()
  const [choosing, setChoosing] = useState(false)
  const dates = typeof period === 'string' ? undefined : period

  return (
    <div className="flex max-w-full min-w-0 items-center gap-0.5 desktop:gap-1">
      <SegmentedControl
        label={t('period.label')}
        options={presets.map((preset) => ({ value: preset, text: t(`period.short.${preset}`) }))}
        value={typeof period === 'string' ? period : undefined}
        onChange={setPeriod}
      />
      <Popover open={choosing} onOpenChange={setChoosing}>
        <PopoverTrigger
          render={
            <Button
              variant="ghost"
              size="icon"
              className={dates ? 'bg-foreground text-background' : 'text-foreground/75'}
              aria-label={t('period.custom')}
            />
          }
        >
          <CalendarDays aria-hidden />
        </PopoverTrigger>
        <PopoverContent className="w-auto" align="end">
          <Suspense fallback={<p>{t('loading')}</p>}>
            <DateRangeCalendar
              current={dates}
              onChoose={(chosen) => {
                setPeriod(chosen)
                setChoosing(false)
              }}
            />
          </Suspense>
        </PopoverContent>
      </Popover>
    </div>
  )
}
