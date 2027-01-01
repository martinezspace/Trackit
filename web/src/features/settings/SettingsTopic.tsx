import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet } from 'react-router'
import { Confirmation, Page, PageTitle } from '@/components/Page'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { topics, type Topic } from './topics'

type Props = {
  topic: Topic
  /** Under the title, instead of what's always said about the topic */
  subtitle?: string
  children: ReactNode
}

/** One topic. On a wide screen the others stay next to it, and on a phone the list is one step back. */
export const SettingsTopic = ({ topic, subtitle, children }: Props) => {
  const { t } = useTranslation()
  const isDesktop = useIsDesktop()
  const title = t(`settings.topic.${topic}`)
  const about = subtitle ?? t(`settings.about.${topic}`)

  if (!isDesktop) {
    return (
      <Page title={title} subtitle={about} back={{ to: '/settings', text: t('nav.settings') }}>
        <div className="grid grid-cols-1 gap-5 px-4 py-5">{children}</div>
        <Outlet />
      </Page>
    )
  }
  return (
    <>
      <PageTitle>{title}</PageTitle>
      <div className="grid min-h-dvh grid-cols-[14.5rem_minmax(0,1fr)] wide:grid-cols-[16.4rem_minmax(0,1fr)]">
        <div className="border-r px-3 py-6">
          <p className="px-3 text-xl font-medium">{t('nav.settings')}</p>
          <nav className="sticky top-6 mt-4 grid gap-0.5" aria-label={t('settings.topics')}>
            {topics.map(({ path, Icon }) => (
              <NavLink
                key={path}
                className="flex min-h-11 items-center gap-3 rounded-lg px-3 leading-tight text-soft transition-colors hover:bg-accent hover:text-foreground aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary"
                to={`/settings/${path}`}
              >
                <Icon className="shrink-0" size={18} aria-hidden />
                {t(`settings.topic.${path}`)}
              </NavLink>
            ))}
          </nav>
        </div>
        <div className="min-w-0">
          <Confirmation />
          <div className="grid max-w-[940px] grid-cols-1 gap-5 px-8 py-7 wide:px-10">
            <div>
              <h1 className="text-3xl font-medium tracking-tight">{title}</h1>
              <p className="mt-0.5 text-muted-foreground">{about}</p>
            </div>
            {children}
          </div>
        </div>
      </div>
      <Outlet />
    </>
  )
}

type GroupProps = { title: string; action?: ReactNode; children: ReactNode }

/** A few settings under one quiet name */
export const Group = ({ title, action, children }: GroupProps) => (
  <section className="grid grid-cols-1 gap-1" aria-label={title}>
    <div className="flex items-center justify-between gap-4">
      <h2 className="text-sm font-semibold text-muted-foreground">{title}</h2>
      {action}
    </div>
    {children}
  </section>
)
