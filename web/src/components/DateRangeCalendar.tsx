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

/** Choosing the first day and then the last one. The month and year of each can be picked from a list. */
export const DateRangeCalendar = ({ current, onChoose }: Props) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const isDesktop = useIsDesktop()
  // A new choice always starts from nothing, so the first click is the first day
  const [range, setRange] = useState<DateRange>()

  const [today] = useState(() => new Date())
  const shownUntil = current ? parseISO(current.to) : today

  const choose = (next: DateRange | undefined) => {
    setRange(next)
    if (next?.from && next.to) onChoose({ from: toDay(next.from), to: toDay(next.to) })
  }

  return (
    <div className="grid gap-2">
      <output className="text-center text-muted-foreground">
        {range?.from ? t('period.chooseLast', { day: format.date(toDay(range.from)) }) : t('period.chooseFirst')}
      </output>
      <Calendar
        mode="range"
        locale={i18n.language === 'pl' ? pl : enGB}
        // Both days can't be the same one, because a period compares two
        min={1}
        numberOfMonths={isDesktop ? 2 : 1}
        defaultMonth={isDesktop ? subMonths(shownUntil, 1) : shownUntil}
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
