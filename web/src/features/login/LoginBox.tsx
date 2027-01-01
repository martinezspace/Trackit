import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { PageTitle } from '@/components/Page'
import { PublicFrame } from '@/components/PublicFrame'

/** What's on the page while logging in: a few words and what to press */
export const LoginBox = ({ children }: { children: ReactNode }) => {
  const { t } = useTranslation()
  return (
    <PublicFrame
      entering
      top={
        <div className="px-4 pt-12 pb-16 desktop:pt-24">
          <PageTitle>{t('login.logIn')}</PageTitle>
          <section className="mx-auto grid w-full max-w-100 gap-3.5" aria-labelledby="login-title">
            <h1 id="login-title" className="text-3xl font-medium tracking-tight">
              {t('login.title')}
            </h1>
            {children}
          </section>
        </div>
      }
    />
  )
}
