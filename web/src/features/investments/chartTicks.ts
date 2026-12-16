const monthSteps = [1, 2, 3, 4, 6, 12, 24, 60]

/** Round amounts to draw lines at, at most five. */
export const valueTicks = (lowest: number, highest: number): number[] => {
  const range = highest - lowest
  if (range <= 0) return [lowest]

  const size = 10 ** Math.floor(Math.log10(range / 5))
  const steps = [1, 2, 5, 10].map((each) => each * size)
  const ticksBy = (step: number) => {
    const first = Math.ceil(lowest / step)
    const count = Math.floor(highest / step) - first + 1
    return Array.from({ length: count }, (_, index) => (first + index) * step)
  }
  return steps.map(ticksBy).find((ticks) => ticks.length <= 5)!
}

/** The days to name under a chart: the first of some months, or evenly spread days in a short period. */
export const chartTicks = (days: string[], most: number): { ticks: string[]; monthly: boolean } => {
  if (days.length > 100) {
    const months = days.slice(5, -8).filter((day) => day.endsWith('-01'))
    const step = monthSteps.find((each) => months.length / each <= most) ?? 120
    // Counted from year 0, so that a step of 12 always lands on January
    const ticks = months.filter((day) => (Number(day.slice(0, 4)) * 12 + Number(day.slice(5, 7)) - 1) % step === 0)
    return { ticks, monthly: true }
  }
  const step = Math.ceil((days.length - 1) / most) || 1
  // The first day's name would be cut off at the edge
  return { ticks: days.filter((_, index) => index > 0 && index % step === 0), monthly: false }
}
