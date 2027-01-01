import { CalendarDays, ChevronLeft, ChevronRight } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { firstDay, useBankPeriod, type Kind } from '@/lib/bankPeriod'
import { useFormat } from '@/lib/format'

const DateRangeCalendar = lazy(() =>
  import('@/components/DateRangeCalendar').then(({ DateRangeCalendar }) => ({ default: DateRangeCalendar })),
)

const arrow =
  'grid size-11 shrink-0 place-items-center rounded-lg text-soft transition-colors hover:bg-accent hover:text-foreground aria-disabled:pointer-events-none aria-disabled:opacity-35 desktop:size-9'

type Props = {
  firstYear: number
  /** Without years and other days, for a page about one month */
  onlyMonths?: boolean
}

/** Says which period the page shows, and changes it: a month, a year, or two days chosen in a calendar. */
export const PeriodChoice = ({ firstYear, onlyMonths = false }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const { period, linkTo, step } = useBankPeriod({ onlyMonths })
  const [choosingRange, setChoosingRange] = useState(false)
  const before = step(-1)
  const after = step(1)

  const changeKind = (kind: Kind) => {
    const to = kind === 'month' ? linkTo({ month: period.lastMonth }) : linkTo({ year: Number(period.lastMonth.slice(0, 4)) })
    void navigate(to, { preventScrollReset: true })
  }

  return (
    <div className="flex max-w-full flex-wrap items-center gap-x-3 desktop:gap-x-4.5">
      <div className="-ml-3 flex min-w-0 items-center desktop:ml-0">
        {period.kind !== 'range' && (
          <Link
            className={arrow}
            to={before ?? '#'}
            aria-label={t(period.kind === 'month' ? 'banking.monthBefore' : 'banking.yearBefore')}
            aria-disabled={!before || undefined}
            preventScrollReset
          >
            <ChevronLeft size={19} aria-hidden />
          </Link>
        )}
        {period.kind === 'range' ? (
          <Button variant="ghost" className="px-2 text-lg" onClick={() => setChoosingRange(true)}>
            {t('period.dates', { from: format.date(period.from), to: format.date(period.to) })}
          </Button>
        ) : (
          <ChosenPeriod firstYear={firstYear} onlyMonths={onlyMonths} />
        )}
        {period.kind !== 'range' && (
          <Link
            className={arrow}
            to={after ?? '#'}
            aria-label={t(period.kind === 'month' ? 'banking.monthAfter' : 'banking.yearAfter')}
            aria-disabled={!after || undefined}
            tabIndex={after ? undefined : -1}
            preventScrollReset
          >
            <ChevronRight size={19} aria-hidden />
          </Link>
        )}
      </div>
      {!onlyMonths && (
        <div className="flex items-center gap-1.5">
          <SegmentedControl
            label={t('banking.periodKind')}
            options={[
              { value: 'month', text: t('banking.month') },
              { value: 'year', text: t('banking.year') },
            ]}
            value={period.kind === 'range' ? undefined : period.kind}
            onChange={changeKind}
          />
          <Popover open={choosingRange} onOpenChange={setChoosingRange}>
            <PopoverTrigger
              render={
                <Button
                  variant="ghost"
                  size="icon"
                  className={period.kind === 'range' ? 'bg-foreground text-background' : 'text-soft'}
                  aria-label={t('period.custom')}
                />
              }
            >
              <CalendarDays aria-hidden />
            </PopoverTrigger>
            <PopoverContent className="w-auto" align="end">
              <Suspense fallback={<p>{t('loading')}</p>}>
                <DateRangeCalendar
                  current={period.kind === 'range' ? { from: period.from, to: period.to } : undefined}
                  onChoose={(dates) => {
                    setChoosingRange(false)
                    void navigate(linkTo(dates), { preventScrollReset: true })
                  }}
                />
              </Suspense>
            </PopoverContent>
          </Popover>
        </div>
      )}
    </div>
  )
}

/** The month's or year's name, which opens the others */
const ChosenPeriod = ({ firstYear, onlyMonths }: Required<Props>) => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const { period, current, linkTo } = useBankPeriod({ onlyMonths })
  const [open, setOpen] = useState(false)
  const shownYear = Number(period.lastMonth.slice(0, 4))
  const [year, setYear] = useState(shownYear)
  const thisYear = Number(current.slice(0, 4))
  const isMonth = period.kind === 'month'

  const choose = (to: string) => {
    setOpen(false)
    void navigate(to, { preventScrollReset: true })
  }

  return (
    <Popover
      open={open}
      onOpenChange={(next) => {
        setOpen(next)
        setYear(shownYear)
      }}
    >
      <PopoverTrigger
        // The same width whatever the month is called, so that the arrows stay where they are
        render={<Button variant="ghost" className={`px-0 text-[1.05rem] desktop:px-1.5 ${isMonth ? 'min-w-[5.4em] desktop:min-w-[9.4em]' : 'min-w-[4em]'}`} />}
      >
        {isMonth ? (
          <>
            <span className="capitalize desktop:hidden">{`${format.month(period.from)} ${shownYear}`}</span>
            <span className="first-letter:uppercase max-desktop:hidden">{format.monthAndYear(period.from)}</span>
          </>
        ) : (
          shownYear
        )}
      </PopoverTrigger>
      <PopoverContent className="w-72" align="center">
        {isMonth ? (
          <>
            <div className="flex items-center justify-between">
              <Button variant="ghost" size="icon" aria-label={t('banking.yearBefore')} onClick={() => setYear(year - 1)}>
                <ChevronLeft aria-hidden />
              </Button>
              <span className="font-semibold">{year}</span>
              <Button
                variant="ghost"
                size="icon"
                aria-label={t('banking.yearAfter')}
                disabled={year >= thisYear}
                onClick={() => setYear(year + 1)}
              >
                <ChevronRight aria-hidden />
              </Button>
            </div>
            <div className="grid grid-cols-3 gap-1.5">
              {Array.from({ length: 12 }, (_, index) => `${year}-${String(index + 1).padStart(2, '0')}`).map((each) => (
                <Button
                  key={each}
                  variant={each === period.lastMonth ? 'default' : 'ghost'}
                  disabled={each > current}
                  aria-pressed={each === period.lastMonth}
                  onClick={() => choose(linkTo({ month: each }))}
                >
                  <span className="first-letter:uppercase">{format.month(firstDay(each))}</span>
                </Button>
              ))}
            </div>
          </>
        ) : (
          <div className="grid grid-cols-3 gap-1.5">
            {Array.from({ length: thisYear - Math.min(firstYear, thisYear) + 1 }, (_, index) => thisYear - index).map((each) => (
              <Button
                key={each}
                variant={each === shownYear ? 'default' : 'ghost'}
                aria-pressed={each === shownYear}
                onClick={() => choose(linkTo({ year: each }))}
              >
                {each}
              </Button>
            ))}
          </div>
        )}
      </PopoverContent>
    </Popover>
  )
}
