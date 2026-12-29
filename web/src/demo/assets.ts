import type { AssetDays, Property } from '@/api/assets'
import type { Answers } from './answers'
import { days, lastDay, placeOf } from './days'
import { converter, pln } from './money'
import { say } from './say'

// A plot bought in the made-up past, with one value typed in since. Whoever the demo is about rents their flat.
const bought = { at: 95, value: 84_000 }
const valued = { at: lastDay - 160, value: 97_000 }

/** In a straight line from one value to the next, as in investment-service */
const worthOn = (at: number) => {
  if (at < bought.at) return 0
  const passed = Math.min(1, (at - bought.at) / (valued.at - bought.at))
  return bought.value + (valued.value - bought.value) * passed
}

const plot = (currency: string | null): Property => ({
  id: 'plot',
  type: 'LAND',
  name: say('Plot by the forest', 'Działka pod lasem'),
  place: null,
  area: null,
  sharePct: '100',
  soldOn: null,
  estimated: false,
  canBeEstimated: false,
  checkedOn: null,
  value: converter(currency)(worthOn(lastDay)),
  estimate: null,
  values: [
    { date: days[valued.at]!, value: pln(valued.value), source: 'OWN' },
    { date: days[bought.at]!, value: pln(bought.value), source: 'PAID' },
  ],
})

export const assetAnswers: Answers = {
  'GET /properties': ({ query }) => [plot(query.get('currency'))],
  'GET /properties/days': ({ query }): AssetDays => {
    const convert = converter(query.get('currency'))
    const [from, to] = [placeOf(query.get('from') ?? ''), placeOf(query.get('to') ?? '')]
    return {
      currency: query.get('currency') ?? 'PLN',
      days: days.slice(from, to + 1).map((date, index) => ({
        date,
        value: convert(worthOn(from + index)),
        putIn: convert(from + index < bought.at ? 0 : bought.value),
      })),
    }
  },
}
