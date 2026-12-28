import { useTranslation } from 'react-i18next'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { banks } from '@/lib/banks'
import { brokers, type Broker } from '@/lib/brokers'
import { Reveal } from './Slide'

const steps = ['files', 'drop', 'see'] as const

/** How to begin, and whose files can be read, which is what a visitor needs to know before trying */
export const Start = () => {
  const { t } = useTranslation()
  return (
    <section className="mx-auto grid max-w-[1240px] gap-12 px-4 py-16 desktop:px-9 desktop:py-24">
      <Reveal from="left">
        <h2 className="text-3xl font-semibold tracking-tight text-balance desktop:text-[2.6rem] desktop:leading-[1.12]">{t('landing.start.title')}</h2>
      </Reveal>
      <ol className="grid gap-8 desktop:grid-cols-3 desktop:gap-10">
        {steps.map((step, index) => (
          <li key={step}>
            <Reveal from="right" delay={index * 160}>
              <div className="grid gap-2 border-t-2 border-primary pt-5">
                <span className="text-4xl font-light text-primary" aria-hidden>
                  {index + 1}
                </span>
                <h3 className="text-lg font-semibold">{t(`landing.start.${step}.title`)}</h3>
                <p className="text-muted-foreground">{t(`landing.start.${step}.text`)}</p>
              </div>
            </Reveal>
          </li>
        ))}
      </ol>
      <div className="grid gap-8 desktop:grid-cols-2 desktop:gap-10">
        <Names title={t('landing.start.banks')} of={banks} />
        <Names title={t('landing.start.brokers')} of={brokers} />
      </div>
      <ElbstreamCredit />
    </section>
  )
}

type Company = Pick<Broker, 'name' | 'letters' | 'colour' | 'symbol' | 'mark'>

const Names = ({ title, of }: { title: string; of: Company[] }) => (
  <div>
    <h3 className="mb-4 font-semibold">{title}</h3>
    <ul className="flex flex-wrap gap-3">
      {of.map(({ name, letters, colour, symbol, mark }, index) => (
        <li key={name}>
          <Reveal delay={index * 90}>
            <span className="flex items-center gap-2.5 rounded-xl border bg-card py-2 pr-4 pl-2 font-medium">
              <CompanyLogo letters={letters} colour={colour} symbol={symbol} mark={mark} />
              {name}
            </span>
          </Reveal>
        </li>
      ))}
    </ul>
  </div>
)
