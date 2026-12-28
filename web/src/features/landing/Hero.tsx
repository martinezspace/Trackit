import { ArrowDownLeft, ArrowUpRight, Landmark, Users } from 'lucide-react'
import { useEffect, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { createFormat } from '@/lib/format'
import { DemoLink } from './DemoLink'
import { useCount } from './hooks'
import { Slide } from './Slide'

// How high the ridges are, from the left edge to the right one. The front one is a year of net worth, the other is far away.
const worth = [34, 41, 37, 50, 44, 61, 55, 76, 66, 71, 92, 81, 104, 90, 98, 126, 112, 143, 131, 160, 149, 187, 172, 214, 201, 246]
const far = [96, 122, 104, 88, 112, 146, 168, 139, 118, 104, 131, 162, 190, 171, 142, 158, 189, 214, 187, 170, 204, 238, 219, 192, 224, 262]

const width = 1440
const height = 300
const ridge = (heights: number[]) =>
  heights.map((each, index) => `${index ? 'L' : 'M'}${((index / (heights.length - 1)) * width).toFixed(1)} ${height - each}`).join('')
const ground = (heights: number[]) => `${ridge(heights)}V${height}H0Z`

/** The logo's mountains, drawn as a year of someone's money */
export const Hero = () => {
  const { t, i18n } = useTranslation()
  const format = createFormat(i18n.language, false)
  const [on, setOn] = useState(false)
  useEffect(() => {
    const frame = requestAnimationFrame(() => setOn(true))
    return () => cancelAnimationFrame(frame)
  }, [])
  const total = useCount(99_674, 170_263, on, 500, 2600)

  return (
    <section className="relative isolate overflow-hidden bg-(image:--sky)">
      <div className="mx-auto grid max-w-[1240px] gap-8 px-4 pt-10 pb-72 desktop:grid-cols-[minmax(0,1fr)_auto] desktop:px-9 desktop:pt-20 desktop:pb-76">
        <div className="grid content-start gap-5">
          <Slide on={on} from="left">
            <h1 className="max-w-[13ch] text-[2.75rem] leading-[1.05] font-semibold tracking-tight text-balance desktop:text-[4.5rem]">
              {t('landing.title')}
            </h1>
          </Slide>
          <Slide on={on} from="left" delay={120}>
            <p className="max-w-[46ch] text-lg desktop:text-xl">{t('landing.text')}</p>
          </Slide>
          <Slide on={on} from="left" delay={240} className="flex flex-wrap items-center gap-x-4 gap-y-2">
            <DemoLink />
            <span className="text-sm">{t('landing.demoHint')}</span>
          </Slide>
        </div>

        <div className="relative z-10 desktop:pt-3 desktop:text-right" aria-hidden>
          <Slide on={on} from="right" delay={300}>
            <p>{t('landing.hero.worth')}</p>
            <p className="text-5xl leading-tight font-light tracking-tighter desktop:text-[4.25rem]">{format.money(total, 0)}</p>
            <p className="text-lg">
              <span className="text-xl font-semibold text-profit">{format.percentChange(18.3)}</span> {t('landing.hero.earned')}
            </p>
          </Slide>
        </div>
      </div>

      <div className="absolute inset-x-0 bottom-0 -z-10 h-64 desktop:h-92" aria-hidden>
        {/* The sun of the logo comes up behind them */}
        <div
          className={`absolute right-[16%] bottom-[52%] size-14 rounded-full bg-blue transition-[translate] duration-[2600ms] ease-out desktop:right-[22%] desktop:bottom-[62%] desktop:size-20 ${on ? '' : 'translate-y-52'}`}
        />
        <div
          className="absolute inset-0 transition-[clip-path] duration-[2800ms] ease-in-out"
          style={{ clipPath: on ? 'inset(-20% 0 0 0)' : 'inset(-20% 100% 0 0)' }}
        >
          <svg className="size-full" viewBox={`0 0 ${width} ${height}`} preserveAspectRatio="none">
            <path className="fill-primary/15" d={ground(far)} />
            <path className="fill-background" d={ground(worth)} />
            <path className="fill-none stroke-primary" d={ridge(worth)} strokeWidth="3.5" vectorEffect="non-scaling-stroke" strokeLinejoin="round" />
          </svg>
        </div>
        <Event on={on} delay={900} peak={5} icon={<Landmark />} name={t('landing.hero.salary')} amount={format.change(9850, 0)} good />
        <Event on={on} delay={1500} peak={10} wideOnly icon={<ArrowUpRight />} name={t('landing.hero.invested')} amount={format.money(2300, 0)} />
        <Event on={on} delay={2100} peak={15} icon={<Users />} name={t('landing.hero.paidBack')} amount={format.change(3600, 0)} good />
        <Event on={on} delay={2600} peak={21} low wideOnly icon={<ArrowDownLeft />} name={t('landing.hero.dividend')} amount={format.change(86.4)} good />
      </div>

    </section>
  )
}

type EventProps = {
  on: boolean
  delay: number
  /** Which point of the ridge it happened at */
  peak: number
  /** Under the ridge instead of above it */
  low?: boolean
  /** A phone has room for only a few */
  wideOnly?: boolean
  icon: ReactNode
  name: string
  amount: string
  good?: boolean
}

/** Something that happened to the money on the way, tied to its place on the ridge */
const Event = ({ on, delay, peak, low, wideOnly, icon, name, amount, good }: EventProps) => (
  <div
    className={`absolute ${wideOnly ? 'hidden desktop:block' : ''}`}
    style={{ left: `${(peak / (worth.length - 1)) * 100}%`, bottom: `${(worth[peak]! / height) * 100}%` }}
  >
    <Slide on={on} delay={delay} from={low ? 'above' : 'below'} className="absolute">
      <span className="absolute -top-1.5 -left-1.5 size-3 rounded-full border-2 border-primary bg-card" />
      <span className={`absolute left-0 h-8 border-l border-dashed border-foreground/40 ${low ? 'top-2' : 'bottom-2'}`} />
      <span
        className={`absolute left-0 flex -translate-x-1/2 items-center gap-3 rounded-xl border bg-card py-2.5 pr-4 pl-2.5 text-sm whitespace-nowrap shadow-lg ${
          low ? 'top-10' : 'bottom-10'
        }`}
      >
        <span className="grid size-8 place-items-center rounded-lg bg-muted text-primary [&_svg]:size-4.5">{icon}</span>
        <span className="grid leading-snug">
          {name}
          <span className={`text-base font-semibold ${good ? 'text-profit' : ''}`}>{amount}</span>
        </span>
      </span>
    </Slide>
  </div>
)
