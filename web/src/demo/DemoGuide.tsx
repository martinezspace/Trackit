import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { Tour, type TourStep } from '@/components/Tour'
import { Button } from '@/components/ui/button'
import { Welcome } from '@/components/Welcome'
import { rememberDemoTour } from '@/lib/introduced'

const seen = 'demo-tour-seen'

const own = '[data-tour="household"] button:first-child'
const household = '[data-tour="household"] button:last-child'

/** What's shown, in order. Its texts are demo.tour.<name>. */
const places = [
  { name: 'netWorth', page: 'dashboard', path: '/', press: own },
  { name: 'returns', page: 'investments', path: '/investments', press: own },
  { name: 'sorting', page: 'banking', path: '/banking', press: own },
  { name: 'spending', page: 'banking', path: '/banking', press: own },
  { name: 'recurring', page: 'banking', path: '/banking', press: own },
  { name: 'whoPaid', page: 'banking', path: '/banking', press: household },
  { name: 'social', page: 'social', path: '/social' },
] as const

/** Says that it's only a demo, on every page. Who comes in at its start is asked once in a browser tab about a tour. */
export const DemoGuide = () => {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const [shown, setShown] = useState<'welcome' | 'tour' | undefined>(() =>
    pathname === '/' && sessionStorage.getItem(seen) === null ? 'welcome' : undefined,
  )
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
  const show = (next?: 'tour') => {
    sessionStorage.setItem(seen, 'true')
    setShown(next)
  }

  return (
    <>
      <section
        className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 border-b bg-accent px-4 py-2 text-sm desktop:px-9"
        aria-label={t('demo.barLabel')}
      >
        <p>{t('demo.bar')}</p>
        <div className="-mx-3 flex">
          <Button variant="ghost" className="px-3 text-sm text-primary" onClick={() => show('tour')}>
            {t('demo.showAround')}
          </Button>
          {/* Not a link inside the app, because leaving the demo starts the real one */}
          <a className="inline-flex min-h-11 items-center rounded-lg px-3 font-semibold hover:bg-muted" href="/">
            {t('demo.leave')}
          </a>
        </div>
      </section>
      {shown === 'welcome' && (
        <Welcome title={t('demo.welcomeTitle')} text={t('demo.welcomeText')} onClose={() => show()}>
          <Button onClick={() => show('tour')}>{t('demo.start')}</Button>
          <Button variant="outline" onClick={() => show()}>
            {t('demo.alone')}
          </Button>
        </Welcome>
      )}
      {shown === 'tour' && (
        <Tour
          steps={steps}
          finish={t('demo.finish')}
          onClose={(finished) => {
            if (finished) rememberDemoTour()
            show()
          }}
        />
      )}
    </>
  )
}
