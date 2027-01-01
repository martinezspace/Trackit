import { CircleAlert, RefreshCw, Search, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { ButtonLink } from '@/components/ButtonLink'
import { PageTitle } from '@/components/Page'
import { Button } from '@/components/ui/button'

type Props = { Icon: LucideIcon; title: string; text: string; children: ReactNode }

/** Instead of a page: what happened, and the way out of it */
const State = ({ Icon, title, text, children }: Props) => (
  <section className="grid min-h-[70dvh] place-content-center justify-items-center gap-3 px-5 py-14 text-center">
    <PageTitle>{title}</PageTitle>
    <Icon className="text-muted-foreground" size={30} strokeWidth={1.5} aria-hidden />
    <h1 className="text-xl font-semibold">{title}</h1>
    <p className="max-w-[46ch] text-soft">{text}</p>
    <div className="mt-2 flex flex-wrap justify-center gap-2.5">{children}</div>
  </section>
)

export const NotFoundPage = () => {
  const { t } = useTranslation()
  return (
    <State Icon={Search} title={t('page.notFoundTitle')} text={t('page.notFound')}>
      <ButtonLink to="/">{t('page.goHome')}</ButtonLink>
    </State>
  )
}

/** Shown instead of an empty screen when a page crashes. */
export const ErrorPage = () => {
  const { t } = useTranslation()
  return (
    <State Icon={CircleAlert} title={t('page.errorTitle')} text={t('page.error')}>
      <Button onClick={() => window.location.reload()}>
        <RefreshCw aria-hidden />
        {t('page.reload')}
      </Button>
      <ButtonLink variant="outline" to="/">
        {t('page.goHome')}
      </ButtonLink>
    </State>
  )
}
