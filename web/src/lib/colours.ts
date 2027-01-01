import { useSyncExternalStore } from 'react'

/** The palettes everyone can choose from. Their colours are in src/styles/tokens.css. */
export const palettes = ['dusk', 'night', 'graphite', 'day'] as const
export type Palette = (typeof palettes)[number]

/** The palettes for the day and for the night. Without another one for the night, both are the same. */
type Colours = { day: Palette; night: Palette; isNight: boolean }

const listeners = new Set<() => void>()
const deviceIsDark = window.matchMedia('(prefers-color-scheme: dark)')

const isPalette = (name: unknown): name is Palette => palettes.includes(name as Palette)
export const isLight = (palette: Palette) => palette === 'day'

// public/theme.js shows a palette before the app loads, so the first one is always there
const shownNow = (): Palette => {
  const shown = document.documentElement.dataset.palette
  return isPalette(shown) ? shown : 'dusk'
}

/**
 * Whether the sun is down, roughly, for the latitude of Poland and the device's own clock. Asking for a location only
 * for this would be too much.
 */
export const isAfterSunset = (now: Date) => {
  const start = new Date(now.getFullYear(), 0, 1)
  const day = Math.floor((now.getTime() - start.getTime()) / 86_400_000)
  const radians = Math.PI / 180
  const latitude = 52 * radians
  const declination = -23.44 * radians * Math.cos((2 * Math.PI * (day + 11)) / 365)
  const halfDay =
    Math.acos(
      (Math.sin(-0.83 * radians) - Math.sin(latitude) * Math.sin(declination)) /
        (Math.cos(latitude) * Math.cos(declination)),
    ) /
    (15 * radians)
  const summerTime = (start.getTimezoneOffset() - now.getTimezoneOffset()) / 60
  const fromNoon = now.getHours() + now.getMinutes() / 60 - (12 + summerTime)
  return Math.abs(fromNoon) > halfDay
}

const isNight = () => deviceIsDark.matches || isAfterSunset(new Date())

const read = (): Colours => {
  try {
    const saved = JSON.parse(localStorage.getItem('colours') ?? 'null') as Partial<Colours> | null
    if (isPalette(saved?.day) && isPalette(saved.night)) return { day: saved.day, night: saved.night, isNight: isNight() }
  } catch {
    // Something else wrote it, so it's as if nothing was chosen
  }
  return { day: shownNow(), night: shownNow(), isNight: isNight() }
}

let colours = read()

export const paletteNow = ({ day, night, isNight }: Colours) => (isNight ? night : day)

const change = (changed: Colours) => {
  colours = changed
  const palette = paletteNow(changed)
  document.documentElement.dataset.palette = palette
  document.documentElement.dataset.theme = isLight(palette) ? 'light' : 'dark'
  // The next visit starts with it
  localStorage.setItem('palette', palette)
  listeners.forEach((listener) => listener())
}

const save = (changed: Colours) => {
  localStorage.setItem('colours', JSON.stringify({ day: changed.day, night: changed.night }))
  change(changed)
}

/** Changes what's shown now. The palette for the other part of the day stays, if there is another one. */
export const setPalette = (palette: Palette) =>
  save(
    colours.day === colours.night
      ? { ...colours, day: palette, night: palette }
      : { ...colours, [colours.isNight ? 'night' : 'day']: palette },
  )

/** The palette for the other part of the day: the night while it's day, and the day while it's night */
export const setOtherPalette = (palette: Palette) => save({ ...colours, [colours.isNight ? 'day' : 'night']: palette })

const followTheDay = () => {
  const now = isNight()
  if (now !== colours.isNight) change({ ...colours, isNight: now })
}

/** Shows the chosen palette, and keeps up with the time of day and the device while the app is open. */
export const startColours = () => {
  change(read())
  deviceIsDark.addEventListener('change', followTheDay)
  document.addEventListener('visibilitychange', followTheDay)
  setInterval(followTheDay, 60_000)
}

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export const useColours = () => useSyncExternalStore(subscribe, () => colours)
