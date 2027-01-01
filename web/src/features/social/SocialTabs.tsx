import { useTranslation } from 'react-i18next'
import { NewCount } from '@/components/NewCount'
import { Tabs } from '@/components/Tabs'

/** What others do: their posts, who they are, and what's new from them */
export const SocialTabs = () => {
  const { t } = useTranslation()
  return (
    <Tabs
      label={t('nav.social')}
      tabs={[
        { path: '/social', text: t('posts.title') },
        { path: '/social/people', text: t('posts.people') },
        { path: '/social/notifications', text: t('notifications.title'), count: <NewCount /> },
      ]}
    />
  )
}
