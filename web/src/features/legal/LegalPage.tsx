import { useSuspenseQuery } from '@tanstack/react-query'
import { Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Markdown } from '@/components/Markdown'
import { PublicFrame } from '@/components/PublicFrame'
import { contact } from '@/lib/contact'
import { useFormat } from '@/lib/format'

type Document = 'privacy' | 'terms'

// Long and rarely read, so each is loaded only when it's opened. They're plain files, for a lawyer to correct.
const texts = import.meta.glob<string>('./*.md', { query: '?raw', import: 'default' })

/** The day either of them last changed. Change it with the text. */
const changedOn = '2026-12-28'

/** The privacy policy or the terms, in the chosen language */
export const LegalPage = ({ document }: { document: Document }) => {
  const { t } = useTranslation()
  const format = useFormat()
  return (
    <PublicFrame>
      <title>{`${t(`landing.${document}`)} | TrackIt`}</title>
      <article className="mx-auto grid max-w-[720px] gap-4 px-4 py-8 desktop:py-12">
        <h1 className="text-3xl font-medium tracking-tight">{t(`landing.${document}`)}</h1>
        <p className="text-muted-foreground">{t('landing.changedOn', { date: format.date(changedOn) })}</p>
        <Suspense fallback={null}>
          <Text document={document} />
        </Suspense>
      </article>
    </PublicFrame>
  )
}

const Text = ({ document }: { document: Document }) => {
  const { i18n } = useTranslation()
  const language = i18n.language === 'pl' ? 'pl' : 'en'
  const { data } = useSuspenseQuery({ queryKey: ['legal', document, language], queryFn: () => texts[`./${document}.${language}.md`]!(), staleTime: Infinity })
  const sections = data.replaceAll('{name}', contact.name).replaceAll('{email}', contact.email).split(/^## /m)
  return sections.map((section, index) => {
    // What comes before the first heading has none
    const [heading, ...rest] = section.split('\n')
    return index === 0 ? (
      section.trim() && <Markdown key={index} text={section} />
    ) : (
      <section key={index} className="grid gap-2.5">
        <h2 className="mt-3 text-xl font-semibold">{heading}</h2>
        <Markdown text={rest.join('\n')} />
      </section>
    )
  })
}
