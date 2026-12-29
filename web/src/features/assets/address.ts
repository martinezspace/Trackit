import type { HouseNumber, Place, Street } from '@/api/assets'

const most = 50

/** So that "lodz" finds Łódź */
const simplify = (text: string) =>
  text.toLowerCase().replaceAll('ł', 'l').normalize('NFD').replace(/\p{M}/gu, '').replace(/[\s-]+/g, ' ').trim()

/** Streets with words that begin like what was typed, those that begin with it first. */
export const matchStreets = (streets: Street[], typed: string) => {
  const wanted = simplify(typed).replace(/^(ulica|ul\.?) /, '')
  const words = wanted.split(' ')
  const fitting = streets
    .map((street) => ({ street, name: simplify(street.name) }))
    .filter(({ name }) => words.every((word) => ` ${name}`.includes(` ${word}`)))
  return [...fitting.filter(({ name }) => name.startsWith(wanted)), ...fitting.filter(({ name }) => !name.startsWith(wanted))]
    .slice(0, most)
    .map(({ street }) => street)
}

/** near is the number whose place it gets, when the register doesn't have the one that was typed */
export type NumberChoice = { number: string; place: Place; near?: string }

/**
 * Numbers that begin like what was typed. New buildings are missing from the register, so any number can be chosen,
 * with the place of the nearest one: an estimate looks at sales hundreds of metres around, so that's close enough.
 */
export const matchNumbers = (numbers: HouseNumber[], typed: string): NumberChoice[] => {
  const wanted = typed.replace(/\s/g, '').toUpperCase()
  const fitting: NumberChoice[] = numbers.filter(({ number }) => number.toUpperCase().startsWith(wanted)).slice(0, most)
  if (!/^\d/.test(wanted) || fitting.some(({ number }) => number.toUpperCase() === wanted)) return fitting

  const distance = ({ number }: HouseNumber) => Math.abs(parseInt(number) - parseInt(wanted))
  // The other side of the street is further than the next house on the same one
  const side = (each: HouseNumber) => distance(each) % 2
  const [nearest] = numbers.filter(({ number }) => /^\d/.test(number)).sort((a, b) => distance(a) - distance(b) || side(a) - side(b))
  if (!nearest) return fitting
  const address = nearest.place.address.replace(` ${nearest.number},`, ` ${wanted},`)
  return [...fitting, { number: wanted, place: { ...nearest.place, address }, near: nearest.number }]
}
