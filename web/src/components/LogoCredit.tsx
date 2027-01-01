import { useTranslation } from 'react-i18next'
import { useInstruments } from '@/api/instruments'

/**
 * Elbstream's logos are free as long as every page with one links back, in text of at least 12 points (16 px).
 * `always` is for pages with other people's instruments, which the user's own list doesn't tell about. It's the last
 * thing on a page, with the page's own space around it.
 */
export const LogoCredit = ({ always = false }: { always?: boolean }) => {
  const instruments = useInstruments()
  if (!always && !instruments.data?.some(({ logoUrl }) => logoUrl !== null)) return null

  return (
    <div className="px-4 py-4 desktop:px-7">
      <ElbstreamCredit />
    </div>
  )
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
