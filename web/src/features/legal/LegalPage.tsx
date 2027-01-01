import { useSuspenseQuery } from '@tanstack/react-query'
import { Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Markdown } from '@/components/Markdown'
import { PageTitle } from '@/components/Page'
import { PublicFrame, PublicHead } from '@/components/PublicFrame'
import { SideIndex } from '@/components/SideIndex'
import { useFormat } from '@/lib/format'

type Document = 'privacy' | 'terms'

// Long and rarely read, so each is loaded only when it's opened. They're plain files, for a lawyer to correct.
const texts = import.meta.glob<string>('./*.md', { query: '?raw', import: 'default' })

/** The day either of them last changed. Change it with the text. */
const changedOn = '2026-12-31'

/** The privacy policy or the terms, in the chosen language */
export const LegalPage = ({ document }: { document: Document }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const title = t(`landing.${document}`)
  return (
    <PublicFrame top={<PublicHead title={title} text={t('landing.changedOn', { date: format.date(changedOn) })} />}>
      <PageTitle>{title}</PageTitle>
      <Suspense fallback={null}>
        <Text document={document} />
      </Suspense>
    </PublicFrame>
  )
}

const Text = ({ document }: { document: Document }) => {
  const { t, i18n } = useTranslation()
  const language = i18n.language === 'pl' ? 'pl' : 'en'
  const { data } = useSuspenseQuery({ queryKey: ['legal', document, language], queryFn: () => texts[`./${document}.${language}.md`]!(), staleTime: Infinity })
  // What comes before the first heading has none
  const [intro = '', ...sections] = data.split(/^## /m)
  const parts = sections.map((section, index) => {
    const [heading = '', ...rest] = section.split('\n')
    return { id: `part-${index + 1}`, heading, text: rest.join('\n') }
  })

  return (
    <div className="mx-auto grid max-w-[1304px] gap-20 px-4 py-8 desktop:px-8 desktop:py-14 beside:grid-cols-[15.6rem_minmax(0,45rem)]">
      <SideIndex
        // The parts have other names in the other language, so it looks for them again
        key={`${document}-${language}`}
        label={t('landing.onThisPage')}
        groups={[{ name: t('landing.onThisPage'), places: parts.map(({ id, heading }) => ({ id, name: heading })) }]}
      />
      <article className="grid min-w-0 content-start gap-7 text-lg leading-relaxed text-soft [&_strong]:text-foreground">
        {intro.trim() && <Markdown text={intro} />}
        {parts.map(({ id, heading, text }) => (
          <section key={id} id={id} className="grid scroll-mt-6 gap-2.5">
            <h2 className="text-2xl font-semibold tracking-tight text-foreground">{heading}</h2>
            <Markdown text={text} />
          </section>
        ))}
      </article>
    </div>
  )
}
