import { useTranslation } from 'react-i18next'
import { useInstruments } from '@/api/instruments'

/**
 * Elbstream's logos are free as long as every page with one links back, in text of at least 12 points (16 px).
 * `always` is for pages with other people's instruments, which the user's own list doesn't tell about.
 */
export const LogoCredit = ({ always = false }: { always?: boolean }) => {
  const instruments = useInstruments()
  if (!always && !instruments.data?.some(({ logoUrl }) => logoUrl !== null)) return null

  return <ElbstreamCredit />
}

/** The link itself, for where nobody has to be logged in */
export const ElbstreamCredit = () => {
  const { t } = useTranslation()
  return (
    <p className="text-base text-muted-foreground">
      <a className="hover:underline" href="https://elbstream.com" target="_blank" rel="noreferrer">
        {t('logoCredit')}
      </a>
    </p>
  )
}
