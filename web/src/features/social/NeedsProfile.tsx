import { useTranslation } from 'react-i18next'
import { ButtonLink } from '@/components/ButtonLink'

/** Nobody can follow someone without a profile, so making one comes first. */
export const NeedsProfile = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 border-b px-5 py-14 text-center" data-tour="makeProfile">
      <h2 className="text-lg font-semibold">{t('profile.makeTitle')}</h2>
      <p className="max-w-[52ch] text-soft">{t('posts.makeProfile')}</p>
      <ButtonLink className="mt-2" to="/profile">
        {t('profile.make')}
      </ButtonLink>
    </section>
  )
}
