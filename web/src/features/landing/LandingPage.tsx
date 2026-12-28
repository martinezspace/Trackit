import { ChevronDown } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { PublicFrame } from '@/components/PublicFrame'
import { buttonVariants } from '@/components/ui/button'
import { demoAddress } from '@/lib/demo'
import { useTheme } from '@/lib/theme'

// Pictures of the demo, made by scripts/landing-pictures.mjs in both themes and languages. Only the ones shown are loaded.
const pictures = import.meta.glob<string>('./pictures/*.webp', { eager: true, query: '?url', import: 'default' })

const usePicture = () => {
  const theme = useTheme()
  const { i18n } = useTranslation()
  const language = i18n.language === 'pl' ? 'pl' : 'en'
  return (name: string) => pictures[`./pictures/${name}-${theme}-${language}.webp`]
}

const features = ['returns', 'spending', 'social'] as const
const questions = ['who', 'move', 'banks', 'others', 'cost', 'advice', 'leaving'] as const

/** What TrackIt is, for someone who isn't logged in */
export const LandingPage = () => {
  const { t } = useTranslation()
  const picture = usePicture()
  return (
    <PublicFrame>
      <section className="bg-(image:--sky) px-4 pt-10 desktop:px-9 desktop:pt-16">
        <div className="mx-auto grid max-w-[1080px] gap-8 desktop:gap-10">
          <div className="grid max-w-[640px] gap-4">
            <h1 className="text-4xl leading-tight font-medium tracking-tight text-balance desktop:text-5xl">{t('landing.title')}</h1>
            <p className="text-lg">{t('landing.text')}</p>
            <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
              <DemoLink />
              <span className="text-sm">{t('landing.demoHint')}</span>
            </div>
          </div>
          <picture>
            <source media="(min-width: 821px)" srcSet={picture('dashboard')} width={1280} height={760} />
            <img
              className="h-auto w-full rounded-t-xl border border-b-0"
              src={picture('phone')}
              width={390}
              height={560}
              alt={t('landing.dashboardPicture')}
            />
          </picture>
        </div>
      </section>

      <div className="mx-auto grid max-w-[1152px] gap-14 px-4 py-14 desktop:gap-20 desktop:px-9 desktop:py-20">
        {features.map((name) => (
          <section key={name} className="grid items-center gap-5 desktop:grid-cols-2 desktop:gap-12 desktop:even:[&>img]:order-first">
            <div className="grid gap-2.5">
              <h2 className="text-2xl font-semibold text-balance">{t(`landing.${name}.title`)}</h2>
              <p>{t(`landing.${name}.text`)}</p>
            </div>
            <img
              className="aspect-4/3 w-full rounded-xl border object-cover object-top"
              src={picture(name)}
              alt={t(`landing.${name}.picture`)}
              loading="lazy"
            />
          </section>
        ))}

        <section className="grid gap-4">
          <h2 className="text-2xl font-semibold">{t('landing.questions')}</h2>
          <div className="rounded-2xl bg-card px-4 desktop:px-6">
            {questions.map((name) => (
              <details key={name} className="group border-b last:border-b-0">
                <summary className="flex min-h-14 cursor-pointer list-none items-center justify-between gap-4 py-2 font-semibold [&::-webkit-details-marker]:hidden">
                  {t(`landing.faq.${name}.question`)}
                  <ChevronDown className="size-5 shrink-0 transition-transform group-open:rotate-180" aria-hidden />
                </summary>
                <p className="max-w-[720px] pb-4">{t(`landing.faq.${name}.answer`)}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="grid justify-items-start gap-3">
          <h2 className="text-2xl font-semibold">{t('landing.tryIt')}</h2>
          <DemoLink />
        </section>
      </div>
    </PublicFrame>
  )
}

// Not a link inside the app, because the demo starts it again with its own data
const DemoLink = () => {
  const { t } = useTranslation()
  return (
    <a className={buttonVariants()} href={demoAddress}>
      {t('demo.see')}
    </a>
  )
}
