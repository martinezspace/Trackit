import { storedFlag } from './storedFlag'

const device = window.matchMedia('(prefers-reduced-motion: reduce)')

// As the device has it, until the user chooses here
const lessMotion = storedFlag('lessMotion', () => device.matches)

/** Someone who asked for less movement gets everything in its place at once. */
export const wantsLessMotion = lessMotion.now

export const useLessMotion = lessMotion.use

/** The styles follow it too: global.css */
const show = () => {
  if (wantsLessMotion()) document.documentElement.dataset.motion = 'less'
  else delete document.documentElement.dataset.motion
}

export const setLessMotion = (less: boolean) => {
  lessMotion.set(less)
  show()
}

export const startMotion = () => {
  show()
  device.addEventListener('change', show)
}
