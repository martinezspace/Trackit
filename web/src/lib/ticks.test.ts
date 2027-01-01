import { expect, test } from 'vitest'
import { roundTicks } from './ticks'

test('the lines are at round numbers and reach past the highest value', () => {
  expect(roundTicks(0, 141)).toEqual([0, 50, 100, 150])
  expect(roundTicks(0, 0.483)).toEqual([0, 0.2, 0.4, 0.6])
  expect(roundTicks(0, 6200)).toEqual([0, 2000, 4000, 6000, 8000])
})

test('losses go below 0', () => {
  expect(roundTicks(-0.3, 0.5)).toEqual([-0.4, -0.2, 0, 0.2, 0.4, 0.6])
})

test('with nothing to show there is only 0', () => {
  expect(roundTicks(0, 0)).toEqual([0])
})
