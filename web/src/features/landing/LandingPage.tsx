import { ChevronDown, Download, Eye, Lock, ServerCog } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { PublicFrame } from '@/components/PublicFrame'
import { DemoLink } from './DemoLink'
import { Hero } from './Hero'
import { Reveal } from './Slide'
import { Start } from './Start'
import { Story } from './Story'

const promises = [
  { name: 'read', Icon: Eye },
  { name: 'private', Icon: Lock },
  { name: 'stored', Icon: ServerCog },
  { name: 'leave', Icon: Download },
] as const
const questions = ['who', 'move', 'banks', 'others', 'cost', 'advice', 'leaving'] as const

/** What TrackIt is, for someone who isn't logged in */
export const LandingPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame action={<DemoLink size="small" />}>
      {/* What slides in from the side starts outside a narrow screen */}
      <div className="overflow-x-clip">
        <Hero />
        <div>
          <Story />
          <Start />

          <section className="bg-sidebar px-4 py-16 desktop:px-9 desktop:py-24">
            <div className="mx-auto grid max-w-[1168px] gap-10">
              <Reveal from="left">
                <h2 className="max-w-[20ch] text-3xl font-semibold tracking-tight text-balance desktop:text-[2.6rem] desktop:leading-[1.12]">{t('landing.promises')}</h2>
              </Reveal>
              <div className="grid gap-8 desktop:grid-cols-4">
                {promises.map(({ name, Icon }, index) => (
                  <Reveal key={name} from="right" delay={index * 110}>
                    <div className="grid gap-2">
                      <Icon className="mb-1 size-8 text-primary" strokeWidth={1.6} aria-hidden />
                      <h3 className="text-lg font-semibold">{t(`landing.promise.${name}.title`)}</h3>
                      <p className="text-muted-foreground">{t(`landing.promise.${name}.text`)}</p>
                    </div>
                  </Reveal>
                ))}
              </div>
            </div>
          </section>

          <section className="mx-auto grid max-w-[1240px] gap-8 px-4 py-16 desktop:grid-cols-[minmax(0,4fr)_minmax(0,7fr)] desktop:gap-14 desktop:px-9 desktop:py-24">
            <Reveal from="left">
              <h2 className="text-3xl font-semibold tracking-tight desktop:text-[2.6rem] desktop:leading-[1.12]">{t('landing.questions')}</h2>
            </Reveal>
            <div>
              {questions.map((name) => (
                <details key={name} className="group border-b first:border-t">
                  <summary className="flex min-h-16 cursor-pointer list-none items-center justify-between gap-4 py-3 text-lg font-semibold [&::-webkit-details-marker]:hidden">
                    {t(`landing.faq.${name}.question`)}
                    <ChevronDown className="size-5 shrink-0 transition-transform duration-300 group-open:rotate-180" aria-hidden />
                  </summary>
                  <p className="max-w-[65ch] pb-5 text-muted-foreground">{t(`landing.faq.${name}.answer`)}</p>
                </details>
              ))}
            </div>
          </section>

          {/* On a phone the header has no room for it, so it stays at the bottom from here until the one below */}
          <div className="sticky bottom-0 z-10 border-t bg-sidebar p-3 desktop:hidden">
            <DemoLink size="wide" />
          </div>
        </div>

        <section className="bg-(image:--sky) px-4 py-20 text-center desktop:py-28">
          <Reveal className="grid justify-items-center gap-5">
            <h2 className="max-w-[18ch] text-4xl font-semibold tracking-tight text-balance desktop:text-5xl">{t('landing.tryIt')}</h2>
            <p className="text-lg">{t('landing.demoHint')}</p>
            <DemoLink />
          </Reveal>
        </section>
      </div>
    </PublicFrame>
  )
}
