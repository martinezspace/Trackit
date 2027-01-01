import { ChevronDown } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { PageTitle } from '@/components/Page'
import { PublicFrame, PublicHead } from '@/components/PublicFrame'
import { SideIndex } from '@/components/SideIndex'
import { banks } from '@/lib/banks'
import { brokers, type Broker } from '@/lib/brokers'
import { groups } from './features'
import { Shot } from './Shots'

const questions = ['who', 'move', 'banks', 'others', 'cost', 'advice', 'leaving'] as const
const heading = 'scroll-mt-6 text-3xl leading-tight font-medium tracking-tight desktop:text-[2.4rem]'

/** Everything the app does, each with a picture of what's seen, then whose files it reads and what people ask */
export const FeaturesPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame top={<PublicHead title={t('landing.features')} text={t('landing.featuresText')} />}>
      <PageTitle>{t('landing.nav.features')}</PageTitle>
      <div className="mx-auto grid max-w-[1304px] gap-17 px-4 py-6 desktop:px-8 desktop:py-12 beside:grid-cols-[17.5rem_minmax(0,1fr)]">
        <SideIndex
          label={t('landing.nav.features')}
          groups={[
            ...groups.map(({ name, features }) => ({
              name: t(`landing.group.${name}.name`),
              places: features.map((feature) => ({ id: feature, name: t(`landing.feature.${feature}.title`) })),
            })),
            {
              name: t('landing.group.more.name'),
              places: [
                { id: 'banks', name: t('landing.nav.banks') },
                { id: 'questions', name: t('landing.nav.questions') },
              ],
            },
          ]}
        />
        <div className="grid min-w-0 gap-10 desktop:gap-16">
          {groups.map(({ name, features }) => (
            <section key={name} aria-label={t(`landing.group.${name}.name`)}>
              <h2 className={`${heading} mb-5`}>{t(`landing.group.${name}.line`)}</h2>
              {features.map((feature) => (
                <article
                  key={feature}
                  id={feature}
                  className="grid scroll-mt-4 items-center gap-4.5 border-t py-5.5 desktop:grid-cols-[minmax(0,5fr)_minmax(0,6fr)] desktop:gap-12 desktop:py-7"
                >
                  <div>
                    <h3 className="text-xl leading-tight font-semibold tracking-tight">{t(`landing.feature.${feature}.title`)}</h3>
                    <p className="mt-2 max-w-[52ch] text-muted-foreground">{t(`landing.feature.${feature}.text`)}</p>
                  </div>
                  <Shot of={feature} className="rounded-xl border bg-card p-4.5 desktop:p-6" />
                </article>
              ))}
            </section>
          ))}
          <section className="grid gap-6">
            <div>
              <h2 id="banks" className={heading}>
                {t('landing.nav.banks')}
              </h2>
              <p className="mt-2 max-w-[62ch] text-muted-foreground">{t('landing.banksText')}</p>
            </div>
            <Names title={t('landing.banks')} of={banks} />
            <Names title={t('landing.brokers')} of={brokers} />
            <ElbstreamCredit />
          </section>
          <section>
            <h2 id="questions" className={`${heading} mb-5`}>
              {t('landing.nav.questions')}
            </h2>
            {questions.map((name) => (
              <details key={name} className="group border-t last:border-b">
                <summary className="flex min-h-14 cursor-pointer list-none items-center justify-between gap-4 py-3 text-lg font-semibold [&::-webkit-details-marker]:hidden">
                  {t(`landing.faq.${name}.question`)}
                  <ChevronDown className="size-5 shrink-0 text-muted-foreground transition-transform group-open:rotate-180" aria-hidden />
                </summary>
                <p className="max-w-[65ch] pb-5 text-muted-foreground">{t(`landing.faq.${name}.answer`)}</p>
              </details>
            ))}
          </section>
        </div>
      </div>
    </PublicFrame>
  )
}

type Company = Pick<Broker, 'name' | 'letters' | 'colour' | 'symbol' | 'mark'>

const Names = ({ title, of }: { title: string; of: Company[] }) => (
  <div>
    <h3 className="mb-3 font-semibold">{title}</h3>
    <ul className="flex flex-wrap gap-2.5">
      {of.map(({ name, letters, colour, symbol, mark }) => (
        <li key={name} className="flex items-center gap-2.5 rounded-xl border bg-card py-2 pr-4 pl-2 font-medium">
          <CompanyLogo letters={letters} colour={colour} symbol={symbol} mark={mark} />
          {name}
        </li>
      ))}
    </ul>
  </div>
)
