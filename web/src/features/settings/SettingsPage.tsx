import { ChevronRight } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, NavLink, Outlet } from 'react-router'
import { Page } from '@/components/Page'
import { topics, type Topic } from './topics'

/** The topics, each with what's in it, so that a setting is found without opening them all. */
export const SettingsPage = () => {
  const { t } = useTranslation()
  return (
    <Page title={t('nav.settings')}>
      <nav className="max-w-[860px] overflow-hidden rounded-xl bg-card" aria-label={t('settings.topics')}>
        <ul className="divide-y">
          {topics.map(({ path, Icon }) => (
            <li key={path}>
              <Link className="flex items-center gap-4 px-4 py-4 transition-colors hover:bg-accent desktop:px-6" to={`/settings/${path}`}>
                <span className="grid size-10 shrink-0 place-items-center rounded-lg bg-accent text-primary">
                  <Icon size={20} aria-hidden />
                </span>
                <span className="grid min-w-0 flex-1">
                  <span className="font-semibold">{t(`settings.topic.${path}`)}</span>
                  <span className="text-sm text-muted-foreground">{t(`settings.topic.${path}Hint`)}</span>
                </span>
                <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
              </Link>
            </li>
          ))}
        </ul>
      </nav>
    </Page>
  )
}

/** One topic. On a wide screen the others stay next to it, and on a phone the list is one step back. */
export const SettingsTopic = ({ topic, children }: { topic: Topic; children: ReactNode }) => {
  const { t } = useTranslation()
  return (
    <Page title={t(`settings.topic.${topic}`)} back={{ to: '/settings', text: t('nav.settings') }}>
      <div className="grid grid-cols-1 items-start gap-5 desktop:grid-cols-[210px_minmax(0,860px)]">
        <nav className="hidden gap-0.75 desktop:grid" aria-label={t('settings.topics')}>
          {topics.map(({ path, Icon }) => (
            <NavLink
              key={path}
              className="flex min-h-11 items-center gap-3 rounded-lg px-3 font-medium text-muted-foreground transition-colors hover:bg-accent hover:text-foreground aria-[current]:bg-accent aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary"
              to={`/settings/${path}`}
            >
              <Icon size={18} aria-hidden />
              {t(`settings.topic.${path}`)}
            </NavLink>
          ))}
        </nav>
        <div className="grid grid-cols-1 gap-4">{children}</div>
      </div>
      <Outlet />
    </Page>
  )
}
