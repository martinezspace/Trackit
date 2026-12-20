import { CalendarDays, ChevronDown, ChevronLeft, ChevronRight } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { useFormat } from '@/lib/format'
import { firstDay, useBankPeriod, type Kind } from './month'

const DateRangeCalendar = lazy(() =>
  import('@/components/DateRangeCalendar').then(({ DateRangeCalendar }) => ({ default: DateRangeCalendar })),
)

const arrow =
  'grid size-11 shrink-0 place-items-center rounded-lg text-foreground/75 hover:bg-accent aria-disabled:pointer-events-none aria-disabled:opacity-35'

/** Says which period the page shows, and changes it: a month, a year, or two days chosen in a calendar. */
export const PeriodChoice = ({ firstYear }: { firstYear: number }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const { period, current, linkTo, step } = useBankPeriod()
  const [open, setOpen] = useState(false)
  const [choosingRange, setChoosingRange] = useState(false)
  const [year, setYear] = useState(Number(period.lastMonth.slice(0, 4)))
  const thisYear = Number(current.slice(0, 4))
  const before = step(-1)
  const after = step(1)

  const name =
    period.kind === 'month'
      ? format.monthAndYear(period.from)
      : period.kind === 'year'
        ? period.from.slice(0, 4)
        : `${format.date(period.from)} – ${format.date(period.to)}`

  const choose = (to: string) => {
    setOpen(false)
    void navigate(to, { preventScrollReset: true })
  }

  const changeKind = (kind: Kind) => {
    if (kind === 'month') choose(linkTo({ month: period.lastMonth }))
    else if (kind === 'year') choose(linkTo({ year: Number(period.lastMonth.slice(0, 4)) }))
    else setChoosingRange(true)
  }

  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex min-w-0 items-center">
        {period.kind !== 'range' && (
          <Link
            className={arrow}
            to={before ?? '#'}
            aria-label={t(period.kind === 'month' ? 'banking.monthBefore' : 'banking.yearBefore')}
            aria-disabled={!before || undefined}
            preventScrollReset
          >
            <ChevronLeft aria-hidden />
          </Link>
        )}
        <Popover
          open={open}
          onOpenChange={(next) => {
            setOpen(next)
            setYear(Number(period.lastMonth.slice(0, 4)))
          }}
        >
          <PopoverTrigger
            render={
              <Button
                variant="ghost"
                // The same width whatever the month is called, so that the arrows stay where they are
                className={`justify-between px-2 text-2xl font-medium tracking-tight desktop:text-3xl ${
                  period.kind === 'range' ? '' : 'w-[9.6em]'
                }`}
              />
            }
          >
            <span className="truncate first-letter:uppercase">{name}</span>
            <ChevronDown aria-hidden />
          </PopoverTrigger>
          <PopoverContent className="w-72" align="start">
            {period.kind === 'year' ? (
              <div className="grid grid-cols-3 gap-1.5">
                {Array.from({ length: thisYear - Math.min(firstYear, thisYear) + 1 }, (_, index) => thisYear - index).map(
                  (each) => (
                    <Button
                      key={each}
                      variant={String(each) === period.from.slice(0, 4) ? 'default' : 'ghost'}
                      aria-pressed={String(each) === period.from.slice(0, 4)}
                      onClick={() => choose(linkTo({ year: each }))}
                    >
                      {each}
                    </Button>
                  ),
                )}
              </div>
            ) : (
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
                      variant={period.kind === 'month' && each === period.lastMonth ? 'default' : 'ghost'}
                      disabled={each > current}
                      aria-pressed={period.kind === 'month' && each === period.lastMonth}
                      onClick={() => choose(linkTo({ month: each }))}
                    >
                      <span className="first-letter:uppercase">{format.month(firstDay(each))}</span>
                    </Button>
                  ))}
                </div>
              </>
            )}
          </PopoverContent>
        </Popover>
        {period.kind !== 'range' && (
          <Link
            className={arrow}
            to={after ?? '#'}
            aria-label={t(period.kind === 'month' ? 'banking.monthAfter' : 'banking.yearAfter')}
            aria-disabled={!after || undefined}
            tabIndex={after ? undefined : -1}
            preventScrollReset
          >
            <ChevronRight aria-hidden />
          </Link>
        )}
      </div>
      <div className="flex items-center gap-1">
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
                className={period.kind === 'range' ? 'bg-foreground text-background' : 'text-foreground/75'}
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
    </div>
  )
}
