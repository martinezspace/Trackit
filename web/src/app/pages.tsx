import { useTranslation } from 'react-i18next'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Button } from '@/components/ui/button'

/** Stands in for pages that are in the menu but not built yet. Remove it with the last of them. */
export const NotBuiltPage = ({ name }: { name: 'dashboard' | 'banking' | 'social' | 'profile' }) => {
  const { t } = useTranslation()
  return (
    <Page title={t(`nav.${name}`)}>
      <p>{t('page.notBuilt')}</p>
    </Page>
  )
}

export const NotFoundPage = () => {
  const { t } = useTranslation()
  return (
    <Page title={t('page.notFoundTitle')}>
      <p>{t('page.notFound')}</p>
      <ButtonLink className="justify-self-start" to="/">
        {t('page.backToDashboard')}
      </ButtonLink>
    </Page>
  )
}

/** Shown instead of an empty screen when a page crashes. */
export const ErrorPage = () => {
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
