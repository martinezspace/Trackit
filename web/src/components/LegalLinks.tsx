import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'

const link = 'inline-flex min-h-11 items-center hover:text-foreground hover:underline'

/** To the privacy policy and the terms, which anyone can read */
export const LegalLinks = () => {
  const { t } = useTranslation()
  return (
    <div className="flex flex-wrap gap-x-6 text-muted-foreground">
      <Link className={link} to="/privacy">
        {t('landing.privacy')}
      </Link>
      <Link className={link} to="/terms">
        {t('landing.terms')}
      </Link>
    </div>
  )
}
