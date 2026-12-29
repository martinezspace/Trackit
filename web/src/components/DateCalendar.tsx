import { parseISO, subYears } from 'date-fns'
import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { enGB, pl } from 'react-day-picker/locale'
import { Calendar } from '@/components/ui/calendar'
import { toDay } from '@/lib/period'

type Props = { value: string; min?: string; max: string; onChoose: (day: string) => void }

/** Choosing one day. Its month and year can be picked from a list. */
export const DateCalendar = ({ value, min, max, onChoose }: Props) => {
  const { i18n } = useTranslation()
  const last = parseISO(max)
  const first = min ? parseISO(min) : subYears(last, 30)
  const chosen = value ? parseISO(value) : undefined

  // The arrow keys go from the chosen day, or today, as soon as it's open. That's a frame later, when it has its place.
  const calendar = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const frame = requestAnimationFrame(() => calendar.current?.querySelector<HTMLElement>('td button[tabindex="0"]')?.focus())
    return () => cancelAnimationFrame(frame)
  }, [])

  return (
    <div ref={calendar}>
      <Calendar
        mode="single"
        locale={i18n.language === 'pl' ? pl : enGB}
        captionLayout="dropdown"
        reverseYears
        startMonth={first}
        endMonth={last}
        defaultMonth={chosen ?? last}
        disabled={{ before: first, after: last }}
        showOutsideDays={false}
        // A click on the day that's already chosen keeps it
        required
        selected={chosen}
        onSelect={(day) => onChoose(toDay(day))}
      />
    </div>
  )
}
