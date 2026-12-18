import { parseISO, subMonths, subYears } from 'date-fns'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { DateRange } from 'react-day-picker'
import { enGB, pl } from 'react-day-picker/locale'
import { Calendar } from '@/components/ui/calendar'
import { useFormat } from '@/lib/format'
import { toDay, type Dates } from '@/lib/period'
import { useIsDesktop } from '@/lib/useIsDesktop'

type Props = {
  current?: Dates
  onChoose: (dates: Dates) => void
}

/**
 * Choosing the first day and then the last one. The month and year of each can be picked from a list.
 * The period chosen before stays marked and in view, until a click starts a new one.
 */
export const DateRangeCalendar = ({ current, onChoose }: Props) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const isDesktop = useIsDesktop()
  const [range, setRange] = useState<DateRange | undefined>(
    () => current && { from: parseISO(current.from), to: parseISO(current.to) },
  )
  // The first click is always the first day, also when a period was chosen before
  const [started, setStarted] = useState(false)

  const [today] = useState(() => new Date())
  const firstShown = current ? parseISO(current.from) : today

  const choose = (next: DateRange | undefined, day: Date) => {
    const chosen = started ? next : { from: day, to: undefined }
    setStarted(true)
    setRange(chosen)
    if (chosen?.from && chosen.to) onChoose({ from: toDay(chosen.from), to: toDay(chosen.to) })
  }

  return (
    <div className="grid gap-2">
      <output className="text-center text-muted-foreground">
        {started && range?.from
          ? t('period.chooseLast', { day: format.date(toDay(range.from)) })
          : t('period.chooseFirst')}
      </output>
      <Calendar
        mode="range"
        locale={i18n.language === 'pl' ? pl : enGB}
        // Both days can't be the same one, because a period compares two
        min={1}
        numberOfMonths={isDesktop ? 2 : 1}
        // The chosen period starts on the left. Without one, the newest months are shown.
        defaultMonth={current || !isDesktop ? firstShown : subMonths(today, 1)}
        // Months and years can be chosen from a list, so a long period is a few clicks
        captionLayout="dropdown"
        startMonth={subYears(today, 20)}
        endMonth={today}
        disabled={{ after: today }}
        showOutsideDays={false}
        selected={range}
        onSelect={choose}
      />
    </div>
  )
}
