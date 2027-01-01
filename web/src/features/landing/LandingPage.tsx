import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { DemoLink } from '@/components/DemoLink'
import { PublicFrame } from '@/components/PublicFrame'
import { AppWindow } from './AppWindow'
import { featureCount, shown } from './features'
import { Reveal } from './Reveal'
import { Shot } from './Shots'

const promises = ['read', 'private', 'stored', 'leave'] as const

const textLink = 'inline-flex min-h-11 items-center text-lg font-semibold underline decoration-1 underline-offset-6 hover:decoration-2'
const section = 'px-4 py-15 desktop:px-8 desktop:py-27'

/** What the app is, for someone who isn't logged in: the app itself first, then what's inside and why it's safe */
export const LandingPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame
      top={
        <div className="px-4 pt-7.5 desktop:px-8 desktop:pt-16">
          <div className="grid justify-items-center gap-5 text-center desktop:gap-6.5">
            <h1 className="max-w-[15ch] text-[2.75rem] leading-[1.04] font-medium tracking-[-0.035em] text-balance desktop:text-6xl beside:max-w-[21ch] wide:text-[4.75rem] [:lang(en)_&]:max-w-[15ch]">
              {t('landing.title')}
            </h1>
            <p className="max-w-[52ch] text-lg text-soft desktop:text-xl">{t('landing.text')}</p>
            <div className="flex flex-wrap items-center justify-center gap-x-7 gap-y-2">
              <DemoLink big />
              <Link className={textLink} to="/features">
                {t('landing.allFeatures')}
              </Link>
            </div>
          </div>
          <div className="mt-9 max-desktop:-mx-4 desktop:mt-15">
            <AppWindow />
          </div>
        </div>
      }
    >
      <section className={`${section} grid justify-items-center gap-8 desktop:gap-12`}>
        <h2 className="max-w-[18ch] text-center text-4xl font-medium tracking-tight text-balance desktop:text-5xl">{t('landing.inside')}</h2>
        <ul className="grid w-full max-w-[1240px] gap-px overflow-hidden rounded-2xl border bg-border desktop:grid-cols-2 wide:grid-cols-3">
          {shown.map((name, index) => (
            <li key={name} className="bg-background px-4.5 py-6 desktop:px-8 desktop:pt-8.5 desktop:pb-9">
              <Reveal delay={(index % 3) * 90} className="grid content-start gap-5 desktop:gap-7.5">
                <Shot of={name} className="desktop:h-52.5" />
                <div>
                  <h3 className="text-xl leading-tight font-semibold tracking-tight">{t(`landing.feature.${name}.title`)}</h3>
                  <p className="mt-2 text-muted-foreground">{t(`landing.feature.${name}.text`)}</p>
                </div>
              </Reveal>
            </li>
          ))}
        </ul>
        <Link className={textLink} to="/features">
          {t('landing.allOf', { count: featureCount })}
        </Link>
      </section>

      <section className={`${section} border-t`}>
        <div className="mx-auto grid max-w-[1240px] gap-7.5 beside:grid-cols-[minmax(0,5fr)_minmax(0,6fr)] beside:gap-22">
          <h2 className="max-w-[23ch] text-4xl font-medium tracking-tight text-balance desktop:text-[2.9rem] desktop:leading-[1.1]">
            {t('landing.promises')}
          </h2>
          <dl className="grid gap-x-12 gap-y-5.5 desktop:grid-cols-2 desktop:gap-y-8.5">
            {promises.map((name) => (
              <div key={name}>
                <dt className="mb-1 text-lg font-semibold">{t(`landing.promise.${name}.title`)}</dt>
                <dd className="text-muted-foreground">{t(`landing.promise.${name}.text`)}</dd>
              </div>
            ))}
          </dl>
        </div>
      </section>

      <section className={`${section} grid justify-items-center gap-5 border-t text-center`}>
        <h2 className="text-4xl font-medium tracking-tight text-balance desktop:text-[3.4rem] desktop:leading-[1.08]">{t('landing.look')}</h2>
        <p className="max-w-[46ch] text-lg text-soft">{t('landing.lookText')}</p>
        <DemoLink big />
      </section>
    </PublicFrame>
  )
}
