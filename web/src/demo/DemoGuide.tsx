import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { Tour, type TourStep } from '@/components/Tour'
import { Button, buttonVariants } from '@/components/ui/button'
import { rememberDemoTour } from '@/lib/introduced'
import { useHasRoomBeside } from '@/lib/useIsDesktop'

const seen = 'demo-tour-seen'

const own = '[data-tour="household"] button:first-child'
const household = '[data-tour="household"] button:last-child'

/** What's shown, in order. Its texts are demo.tour.<name>. */
const places = [
  { name: 'netWorth', page: 'home', path: '/', press: own },
  { name: 'needs', page: 'home', path: '/', press: own },
  { name: 'returns', page: 'investments', path: '/investments', press: own },
  { name: 'spending', page: 'banking', path: '/banking', press: own },
  { name: 'recurring', page: 'banking', path: '/banking/recurring' },
  { name: 'whoPaid', page: 'banking', path: '/banking', press: household },
  { name: 'social', page: 'social', path: '/social' },
] as const

/** Says that it's only a demo, on every page. Who comes in at its start is shown around, once in a browser tab. */
export const DemoGuide = () => {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const hasRoom = useHasRoomBeside()
  const [touring, setTouring] = useState(() => pathname === '/' && sessionStorage.getItem(seen) === null)
  const steps = useMemo(
    () =>
      places.map(
        (each): TourStep => ({
          ...each,
          place: t(`nav.${each.page}`),
          title: t(`demo.tour.${each.name}.title`),
          text: t(`demo.tour.${each.name}.text`),
        }),
      ),
    [t],
  )

  return (
    <>
      <section
        className="flex min-h-14 items-center gap-x-2.5 border-b bg-secondary px-4 py-1.5 desktop:pr-5 desktop:pl-7"
        aria-label={t('demo.barLabel')}
      >
        <p className="mr-auto leading-snug">
          <span className="mr-2.5 font-semibold">{t('demo.barLabel')}</span>
          <span className="text-soft">{t(hasRoom ? 'demo.bar' : 'demo.barShort')}</span>
        </p>
        <Button className="border-edge" variant="outline" onClick={() => setTouring(true)}>
          {t('demo.showAround')}
        </Button>
        {/* Not a link inside the app, because leaving the demo starts the real one */}
        <a className={buttonVariants({ variant: 'outline', className: 'border-edge' })} href="/">
          {t('demo.leave')}
        </a>
      </section>
      {touring && (
        <Tour
          steps={steps}
          finish={t('demo.finish')}
          onClose={(finished) => {
            if (finished) rememberDemoTour()
            sessionStorage.setItem(seen, 'true')
            setTouring(false)
          }}
        />
      )}
    </>
  )
}
