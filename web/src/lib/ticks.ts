/**
 * Round numbers for the lines of a chart, from the lowest value to the highest and always with 0: 0, 50, 100, 150.
 * The outer ones are at the values or beyond them.
 */
export const roundTicks = (lowest: number, highest: number, wanted = 4): number[] => {
  const [from, to] = [Math.min(lowest, 0), Math.max(highest, 0)]
  if (from === to) return [0]
  const rough = (to - from) / wanted
  const power = 10 ** Math.floor(Math.log10(rough))
  const step = [1, 2, 2.5, 5, 10].map((each) => each * power).find((each) => each >= rough * 0.999)!
  const first = Math.floor(from / step + 1e-9)
  const last = Math.ceil(to / step - 1e-9)
  // Multiplied and not added up, so that 0.3 doesn't become 0.30000000000000004
  return Array.from({ length: last - first + 1 }, (_, index) => Number(((first + index) * step).toPrecision(12)))
}
