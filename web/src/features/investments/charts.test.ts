import { addDays } from 'date-fns'
import { expect, test } from 'vitest'
import { chartTicks, valueTicks } from '@/lib/chartTicks'
import { toDay } from '@/lib/period'
import { placeSlices } from '@/components/circle'

const daysFrom = (year: number, count: number) =>
  Array.from({ length: count }, (_, index) => toDay(addDays(new Date(year, 0, 1), index)))

test('lines are drawn at round amounts inside the range', () => {
  expect(valueTicks(128_400, 168_900)).toEqual([130_000, 140_000, 150_000, 160_000])
  expect(valueTicks(0, 100)).toEqual([0, 50, 100])
  expect(valueTicks(-30, 45)).toEqual([-20, 0, 20, 40])
  expect(valueTicks(500, 500)).toEqual([500])
})

test('a long chart names the first days of months, and a short one its days', () => {
  const year = chartTicks(daysFrom(2026, 350), 7)
  expect(year.monthly).toBe(true)
  expect(year.ticks).toEqual(['2026-03-01', '2026-05-01', '2026-07-01', '2026-09-01', '2026-11-01'])

  const week = chartTicks(daysFrom(2026, 6), 7)
  expect(week.monthly).toBe(false)
  expect(week.ticks).toEqual(['2026-01-02', '2026-01-03', '2026-01-04', '2026-01-05', '2026-01-06'])
})

test('a chart never names more days than it was told to', () => {
  for (const count of [2, 8, 30, 100, 101, 400, 1500, 4000]) {
    expect(chartTicks(daysFrom(2015, count), 7).ticks.length).toBeLessThanOrEqual(7)
  }
})

test("names next to a circle don't cover each other, and tiny slices have none", () => {
  const shares = [0.5, 0.3, 0.04, 0.04, 0.04, 0.07, 0.01]
  const { placed, named } = placeSlices(
    shares.map((share, index) => ({ id: String(index), share, shortName: `Fund ${index}` })),
    { width: 420, height: 230, size: 160 },
  )

  expect(placed).toHaveLength(7)
  expect(named).toHaveLength(6)
  for (const side of ['left', 'right']) {
    const heights = named.filter((each) => each.side === side).map(({ y }) => y).sort((a, b) => a - b)
    heights.slice(1).forEach((y, index) => expect(y - heights[index]!).toBeGreaterThanOrEqual(40))
  }
})

test('the name of a circle with one part is under its middle, and not cut', () => {
  const room = { width: 360, height: 248, size: 156 }
  const { named, centre } = placeSlices([{ id: 'fund', share: 0.999, shortName: 'Pension Fund' }, { id: 'cash', share: 0.001, shortName: 'Cash' }], room)

  expect(named).toHaveLength(1)
  expect(named[0]).toMatchObject({ side: 'below', x: centre.x })
  expect(centre.x).toBe(room.width / 2)
  expect(centre.y - room.size / 2).toBeGreaterThan(0)
  expect(named[0]!.y + 20).toBeLessThanOrEqual(room.height)
})
