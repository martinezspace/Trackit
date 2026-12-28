import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { LegalLinks } from '@/components/LegalLinks'
import { SegmentedControl } from '@/components/SegmentedControl'
import { setLanguage } from '@/i18n'

/** The page around logging in, which has no menu yet */
export const LoginCard = ({ title, children }: { title: string; children: ReactNode }) => {
  const { t, i18n } = useTranslation()
  return (
    <main className="grid min-h-dvh place-content-center justify-items-center gap-6 p-4">
      <section className="grid w-[min(26rem,calc(100vw-2rem))] gap-5 rounded-xl bg-card px-6 py-8">
        <h1 className="text-2xl font-semibold">{title}</h1>
        {children}
      </section>
      <SegmentedControl
        label={t('settings.language')}
        options={[
          { value: 'pl', text: 'Polski' },
          { value: 'en', text: 'English' },
        ]}
        value={i18n.language === 'pl' ? 'pl' : 'en'}
        onChange={setLanguage}
      />
      <LegalLinks />
    </main>
  )
}
