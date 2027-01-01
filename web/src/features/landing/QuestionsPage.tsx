import { ChevronDown } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { PageTitle } from '@/components/Page'
import { PublicFrame, PublicHead } from '@/components/PublicFrame'

const questions = ['who', 'move', 'banks', 'others', 'cost', 'advice', 'leaving'] as const

/** What people ask before they begin */
export const QuestionsPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame top={<PublicHead title={t('landing.nav.questions')} text={t('landing.questionsText')} />}>
      <PageTitle>{t('landing.nav.questions')}</PageTitle>
      <div className="mx-auto max-w-[1304px] px-4 py-8 desktop:px-8 desktop:py-14">
        {questions.map((name) => (
          <details key={name} className="group max-w-[52rem] border-t last:border-b">
            <summary className="flex min-h-14 cursor-pointer list-none items-center justify-between gap-4 py-3 text-lg font-semibold [&::-webkit-details-marker]:hidden">
              {t(`landing.faq.${name}.question`)}
              <ChevronDown className="size-5 shrink-0 text-muted-foreground transition-transform group-open:rotate-180" aria-hidden />
            </summary>
            <p className="max-w-[65ch] pb-5 text-muted-foreground">{t(`landing.faq.${name}.answer`)}</p>
          </details>
        ))}
      </div>
    </PublicFrame>
  )
}
