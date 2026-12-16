import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { Page } from '@/components/Page'
import { Button, buttonVariants } from '@/components/ui/button'

/** Stands in for pages that are in the menu but not built yet. Remove it with the last of them. */
export function NotBuiltPage({ name }: { name: 'dashboard' | 'investments' | 'banking' | 'social' | 'profile' }) {
  const { t } = useTranslation()
  return (
    <Page title={t(`nav.${name}`)}>
      <p>{t('page.notBuilt')}</p>
    </Page>
  )
}

export function NotFoundPage() {
  const { t } = useTranslation()
  return (
    <Page title={t('page.notFoundTitle')}>
      <p>{t('page.notFound')}</p>
      <Link className={buttonVariants({ className: 'justify-self-start' })} to="/">
        {t('page.backToDashboard')}
      </Link>
    </Page>
  )
}

/** Shown instead of an empty screen when a page crashes. */
export function ErrorPage() {
  const { t } = useTranslation()
  return (
    <Page title={t('page.errorTitle')}>
      <p>{t('page.error')}</p>
      <Button className="justify-self-start" onClick={() => window.location.reload()}>
        {t('page.reload')}
      </Button>
    </Page>
  )
}
