import { CalendarDays } from 'lucide-react'
import { lazy, Suspense, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { useFormat } from '@/lib/format'

// The calendar is big, so it loads when it's first opened
const DateCalendar = lazy(() => import('./DateCalendar').then((file) => ({ default: file.DateCalendar })))

type Props = {
  id: string
  'aria-describedby'?: string
  /** yyyy-MM-dd, or empty */
  value: string
  required?: boolean
  min?: string
  max: string
  onChange: (day: string) => void
}

/** A day in a form, chosen in a calendar like the one for periods. */
export const DateInput = ({ id, 'aria-describedby': describedBy, value, required, min, max, onChange }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [open, setOpen] = useState(false)
  const button = useRef<HTMLButtonElement>(null)

  const choose = (day: string) => {
    onChange(day)
    setOpen(false)
  }

  return (
    <div className="relative">
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger
          ref={button}
          id={id}
          aria-describedby={[`${id}-value`, describedBy].filter(Boolean).join(' ')}
          className="flex h-11 w-full min-w-0 items-center justify-between gap-2 rounded-lg border border-input px-3.5 text-left transition-colors hover:bg-accent"
        >
          <span id={`${id}-value`} className={value ? 'truncate' : 'truncate text-muted-foreground'}>
            {value ? format.date(value) : t('date.choose')}
          </span>
          <CalendarDays aria-hidden className="size-4 shrink-0 text-muted-foreground" />
        </PopoverTrigger>
        {/* The calendar takes the focus itself, to the chosen day */}
        <PopoverContent className="w-auto" align="start" initialFocus={false}>
          <Suspense fallback={<p>{t('loading')}</p>}>
            <DateCalendar value={value} min={min} max={max} onChoose={choose} />
          </Suspense>
          {value && !required && (
            <Button variant="ghost" onClick={() => choose('')}>
              {t('date.clear')}
            </Button>
          )}
        </PopoverContent>
      </Popover>
      {/* A button can't be required, so this has the browser ask for the day as for any other field */}
      <input
        className="pointer-events-none absolute inset-x-0 bottom-0 -z-10 h-px opacity-0"
        aria-hidden
        tabIndex={-1}
        required={required}
        value={value}
        onChange={() => {}}
        onFocus={() => button.current?.focus()}
      />
    </div>
  )
}
