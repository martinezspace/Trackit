import { useSyncExternalStore } from 'react'

export type Theme = 'dark' | 'light'

const listeners = new Set<() => void>()

// public/theme.js sets the first theme, before the app loads
const currentTheme = (): Theme => {
  return document.documentElement.dataset.theme === 'light' ? 'light' : 'dark'
}

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export const setTheme = (theme: Theme) => {
  document.documentElement.dataset.theme = theme
  localStorage.setItem('theme', theme)
  listeners.forEach((listener) => listener())
}

export const useTheme = (): Theme => {
  return useSyncExternalStore(subscribe, currentTheme)
}
