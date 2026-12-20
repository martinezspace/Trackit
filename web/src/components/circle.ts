export type Slice = { id: string; share: number }
export type PlacedSlice<S extends Slice> = S & { start: number; side: 'left' | 'right'; x: number; y: number }

const labelHeight = 40
const smallestNamed = 0.03

/** Turns shares into places around a circle, and finds where the names next to it go without covering each other. */
export const placeSlices = <S extends Slice>(slices: S[], size: number) => {
  let start = 0
  const placed = slices.map((slice): PlacedSlice<S> => {
    const middle = (start + slice.share / 2) * 2 * Math.PI
    const distance = size / 2 + 12
    // Names above and below the circle move away by half their height
    const heightOff = labelHeight / 2
    const result: PlacedSlice<S> = {
      ...slice,
      start,
      side: Math.sin(middle) >= 0 ? 'right' : 'left',
      x: size / 2 + distance * Math.sin(middle),
      y: size / 2 - (distance + heightOff) * Math.cos(middle),
    }
    start += slice.share
    return result
  })

  const named = placed.filter(({ share }) => share >= smallestNamed)
  for (const side of ['left', 'right']) {
    let free = -Infinity
    for (const label of named.filter((each) => each.side === side).sort((a, b) => a.y - b.y)) {
      label.y = Math.max(label.y, free)
      free = label.y + labelHeight
    }
  }
  return { placed, named }
}
