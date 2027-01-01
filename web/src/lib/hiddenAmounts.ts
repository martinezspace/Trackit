import { storedFlag } from './storedFlag'

const hideAmounts = storedFlag('hideAmounts', false)
const hiddenAtStart = storedFlag('hideAmountsAtStart', false)

/** For using the app around other people. Percentages stay visible. */
export const setAmountsHidden = hideAmounts.set

export const useAmountsHidden = hideAmounts.use

/** Whether every visit starts with them hidden, however the last one ended */
export const setHiddenAtStart = hiddenAtStart.set

export const useHiddenAtStart = hiddenAtStart.use

export const hideAmountsAtStart = () => {
  if (hiddenAtStart.now()) hideAmounts.set(true)
}
