import i18next from 'i18next'
import { initReactI18next } from 'react-i18next'
import en from './en.json'
import pl from './pl.json'

declare module 'i18next' {
  interface CustomTypeOptions {
    resources: { translation: typeof en }
  }
}

export const languages = ['pl', 'en'] as const
export type Language = (typeof languages)[number]

const firstLanguage = (): Language => {
  const wanted = localStorage.getItem('language') ?? navigator.language
  return wanted.startsWith('pl') ? 'pl' : 'en'
}

// Screen readers and the browser's own translation rely on this
i18next.on('languageChanged', (language) => {
  document.documentElement.lang = language
})

void i18next.use(initReactI18next).init({
  resources: { en: { translation: en }, pl: { translation: pl } },
  lng: firstLanguage(),
  fallbackLng: 'en',
  // React already escapes text
  interpolation: { escapeValue: false },
})

export const setLanguage = (language: Language) => {
  localStorage.setItem('language', language)
  void i18next.changeLanguage(language)
}
