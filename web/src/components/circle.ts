import type { Part } from './Ring'

export type Slice = { id: string; share: number; shortName: string; logo?: unknown }
export type PlacedSlice<S extends Slice> = S & {
  /** Where it begins, as a share of the whole circle */
  start: number
  side: 'left' | 'right' | 'below'
  x: number
  y: number
  /** How wide its name can be */
  room: number
}

const labelHeight = 41
const smallestNamed = 0.03
// With so much of the circle one name belongs to all of it, and is in the middle under it
const almostAll = 0.9
// Capitals and digits, as in EDO0335, are wider
const widthOf = (name: string) => [...name.padEnd(5)].reduce((width, letter) => width + (/[A-Z\d]/.test(letter) ? 9.4 : 7.8), 0)
const shareWidth = 44
const logoWidth = 34
const gapToCircle = 13

type Room = { width: number; height: number; size: number }

/**
 * Turns shares into places around a circle, and finds where the names next to it go without covering each other. A long
 * name moves the circle a little to the other side instead of being cut.
 */
export const placeSlices = <S extends Slice>(slices: S[], { width, height, size }: Room) => {
  const distance = size / 2 + gapToCircle
  let start = 0
  const turned = slices.map((slice) => {
    const middle = (start + slice.share / 2) * 2 * Math.PI
    const each = { slice, start, sine: Math.sin(middle), cosine: Math.cos(middle) }
    start += slice.share
    return each
  })
  const isNamed = ({ share }: Slice) => share >= smallestNamed
  const needed = (right: boolean, textOf: (name: string) => number) =>
    Math.max(
      size / 2 + 4,
      ...turned
        .filter(({ slice, sine }) => isNamed(slice) && sine >= 0 === right)
        .map(({ slice, sine }) => distance * Math.abs(sine) + (slice.logo ? logoWidth : 0) + textOf(slice.shortName)),
    )
  const [left, right] = [needed(false, widthOf), needed(true, widthOf)]
  const fits = left + right <= width
  // Too narrow for every name: they're cut, but never the percentages under them
  const [leastLeft, leastRight] = [needed(false, () => shareWidth), needed(true, () => shareWidth)]
  const middle = fits ? width / 2 : (width + left - right) / 2
  const [from, to] = fits ? [left, width - right] : [leastLeft, width - leastRight]
  const hasNameBelow = slices.some(({ share }) => share >= almostAll)
  const centre = { x: Math.max(from, Math.min(middle, to)), y: (hasNameBelow ? height - gapToCircle - labelHeight : height) / 2 }

  const placed = turned.map(({ slice, start, sine, cosine }): PlacedSlice<S> => {
    if (slice.share >= almostAll) {
      return { ...slice, start, side: 'below', x: centre.x, y: centre.y + distance + labelHeight / 2, room: width - (slice.logo ? logoWidth : 0) }
    }
    const x = centre.x + distance * sine
    return {
      ...slice,
      start,
      side: sine >= 0 ? 'right' : 'left',
      x,
      // Names above and below the circle move away by half their height
      y: centre.y - (distance + labelHeight / 2) * cosine,
      room: (sine >= 0 ? width - x : x) - (slice.logo ? logoWidth : 0),
    }
  })
  const named = placed.filter(isNamed)
  for (const side of ['left', 'right']) {
    const labels = named.filter((each) => each.side === side).sort((a, b) => a.y - b.y)
    let free = labelHeight / 2
    for (const label of labels) {
      label.y = Math.max(label.y, free)
      free = label.y + labelHeight
    }
    let lowest = height - labelHeight / 2
    for (const label of labels.toReversed()) {
      label.y = Math.min(label.y, lowest)
      lowest = label.y - labelHeight
    }
  }
  return { placed, named, centre, fits }
}

/** With what share of all of them each one is */
export const sharesOf = <P extends Part>(parts: P[]) => {
  const sum = parts.reduce((all, { value }) => all + value, 0)
  return parts.map((part) => ({ ...part, share: part.value / sum }))
}
