import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import { useProfile } from '@/api/social'
import { Tour, type TourStep } from '@/components/Tour'
import { Button, buttonVariants } from '@/components/ui/button'
import { Welcome } from '@/components/Welcome'
import { demoAddress } from '@/lib/demo'
import { currentTestUser } from '@/lib/devUser'
import { hasSeenDemoTour, rememberIntroduced, wasIntroduced } from '@/lib/introduced'
import { useLoggedIn, usesLogin } from '@/lib/login'

/** Its texts are introduction.steps.<name>. The first two are how to begin, the others what the demo explains too. */
const places = [
  { name: 'addInvestments', page: 'investments', path: '/investments' },
  { name: 'addBank', page: 'banking', path: '/banking' },
  { name: 'makeProfile', page: 'social', path: '/social' },
  { name: 'addFirst', page: 'dashboard', path: '/' },
] as const

/** Greets someone new, once, and shows them how to begin. Someone with an account or a profile is past that. */
export const Introduction = () => (usesLogin() ? <ForLogin /> : <ForUser userId={currentTestUser()} />)

const ForLogin = () => {
  const userId = useLoggedIn()?.profile.sub
  return userId ? <ForUser key={userId} userId={userId} /> : null
}

const ForUser = ({ userId }: { userId: string }) => {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const investments = useAccounts().data
  const banks = useBankAccounts().data
  const profile = useProfile().data
  const [introduced, setIntroduced] = useState(() => wasIntroduced(userId))
  const [touring, setTouring] = useState(false)
  const seenDemo = hasSeenDemoTour()
  const steps = useMemo(
    () =>
      places.slice(0, seenDemo ? 2 : undefined).map(
        (each): TourStep => ({
          ...each,
          place: t(`nav.${each.page}`),
          title: t(`introduction.steps.${each.name}.title`),
          text: t(`introduction.steps.${each.name}.text`),
        }),
      ),
    [t, seenDemo],
  )
  const close = () => {
    rememberIntroduced(userId)
    setIntroduced(true)
    setTouring(false)
  }

  if (touring) return <Tour steps={steps} finish={t('introduction.finish')} onClose={close} />
  const isNew = investments?.length === 0 && banks?.length === 0 && profile === null
  if (introduced || !isNew || pathname !== '/') return null
  return (
    <Welcome title={t('introduction.title')} text={t(seenDemo ? 'introduction.afterDemo' : 'introduction.text')} onClose={close}>
      <Button onClick={() => setTouring(true)}>{t(seenDemo ? 'introduction.howToBegin' : 'demo.showAround')}</Button>
      {!seenDemo && (
        <a className={buttonVariants({ variant: 'secondary' })} href={demoAddress}>
          {t('demo.see')}
        </a>
      )}
      <Button variant="ghost" onClick={close}>
        {t('tour.skip')}
      </Button>
    </Welcome>
  )
}
