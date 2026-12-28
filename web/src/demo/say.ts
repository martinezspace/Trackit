import i18next from 'i18next'

/** Made-up people write in the language the demo was opened in. What the app itself says is in src/i18n. */
export const say = (en: string, pl: string) => (i18next.language === 'pl' ? pl : en)
