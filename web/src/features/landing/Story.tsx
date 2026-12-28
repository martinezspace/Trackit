import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { useInView } from './hooks'
import { Followers, Household, Recurring, Returns, Shared, Sorting } from './scenes'
import { Reveal } from './Slide'

const chapters = [
  { name: 'returns', Scene: Returns },
  { name: 'sorting', Scene: Sorting },
  { name: 'shared', Scene: Shared },
  { name: 'recurring', Scene: Recurring },
  { name: 'household', Scene: Household },
  { name: 'followers', Scene: Followers },
] as const

/**
 * What TrackIt does, told by scrolling. On a wide screen a stage stays beside the texts, and each text brings its own
 * scene onto it, pushing the last one up. On a phone every scene is under its text.
 */
export const Story = () => {
  const isDesktop = useIsDesktop()
  const [current, setCurrent] = useState(0)

  if (!isDesktop) {
    return (
      <div className="grid gap-16 px-4 py-14">
        {chapters.map(({ name, Scene }) => (
          <section key={name} className="grid gap-6">
            <Reveal from="left">
              <Words name={name} />
            </Reveal>
            <PhoneScene Scene={Scene} />
          </section>
        ))}
      </div>
    )
  }
  return (
    <div className="mx-auto grid max-w-[1240px] grid-cols-[minmax(0,5fr)_minmax(0,6fr)] gap-14 px-9">
      <div className="py-[14vh]">
        {chapters.map(({ name }, index) => (
          <Chapter key={name} name={name} isCurrent={index === current} onCurrent={() => setCurrent(index)} />
        ))}
      </div>
      <div className="sticky top-[10vh] my-[10vh] h-[80vh] max-h-[720px] self-start overflow-hidden rounded-[2rem] bg-(image:--sky)" aria-hidden>
        {chapters.map(({ name, Scene }, index) => (
          <div
            key={name}
            className={`absolute inset-0 grid place-items-center p-8 transition-[translate,opacity] duration-700 ease-[cubic-bezier(0.5,0,0.1,1)] ${
              index === current ? '' : index < current ? '-translate-y-full opacity-0' : 'translate-y-full opacity-0'
            }`}
          >
            <Scene on={index === current} />
          </div>
        ))}
        <div className="absolute top-1/2 right-5 grid -translate-y-1/2 gap-2">
          {chapters.map(({ name }, index) => (
            <span key={name} className={`w-1.5 rounded-full transition-all duration-500 ${index === current ? 'h-7 bg-primary' : 'h-1.5 bg-foreground/25'}`} />
          ))}
        </div>
      </div>
    </div>
  )
}

type Name = (typeof chapters)[number]['name']

const Words = ({ name }: { name: Name }) => {
  const { t } = useTranslation()
  return (
    <div className="grid gap-3.5">
      <h2 className="text-3xl font-semibold tracking-tight text-balance desktop:text-[2.6rem] desktop:leading-[1.12]">{t(`landing.${name}.title`)}</h2>
      <p className="max-w-[46ch] text-lg text-muted-foreground">{t(`landing.${name}.text`)}</p>
    </div>
  )
}

const Chapter = ({ name, isCurrent, onCurrent }: { name: Name; isCurrent: boolean; onCurrent: () => void }) => {
  // Only the one that crosses the middle of the screen
  const [ref, inView] = useInView<HTMLElement>({ margin: '-50% 0px -50% 0px', once: false })
  useEffect(() => {
    if (inView) onCurrent()
    // Only when it comes to the middle, not whenever the parent is drawn
    // oxlint-disable-next-line react/exhaustive-deps
  }, [inView])
  return (
    <section ref={ref} className={`grid min-h-[72vh] content-center transition-opacity duration-500 ${isCurrent ? '' : 'opacity-35'}`}>
      <Words name={name} />
    </section>
  )
}

const PhoneScene = ({ Scene }: { Scene: (typeof chapters)[number]['Scene'] }) => {
  const [ref, inView] = useInView<HTMLDivElement>({ margin: '0px 0px -30% 0px' })
  return (
    <div ref={ref} className="grid place-items-center overflow-hidden rounded-3xl bg-(image:--sky) px-4 py-8" aria-hidden>
      <Scene on={inView} />
    </div>
  )
}
