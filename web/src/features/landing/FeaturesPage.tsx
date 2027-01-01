import { useTranslation } from 'react-i18next'
import { PageTitle } from '@/components/Page'
import { PublicFrame, PublicHead } from '@/components/PublicFrame'
import { SideIndex } from '@/components/SideIndex'
import { groups } from './features'
import { Shot } from './Shots'

/** Everything the app does, each with a picture of what's seen */
export const FeaturesPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame top={<PublicHead title={t('landing.features')} text={t('landing.featuresText')} />}>
      <PageTitle>{t('landing.nav.features')}</PageTitle>
      <div className="mx-auto grid max-w-[1304px] gap-17 px-4 py-6 desktop:px-8 desktop:py-12 beside:grid-cols-[17.5rem_minmax(0,1fr)]">
        <SideIndex
          label={t('landing.nav.features')}
          groups={groups.map(({ name, features }) => ({
            name: t(`landing.group.${name}.name`),
            places: features.map((feature) => ({ id: feature, name: t(`landing.feature.${feature}.title`) })),
          }))}
        />
        <div className="grid min-w-0 gap-10 desktop:gap-16">
          {groups.map(({ name, features }) => (
            <section key={name} aria-label={t(`landing.group.${name}.name`)}>
              <h2 className="mb-5 text-3xl leading-tight font-medium tracking-tight desktop:text-[2.4rem]">{t(`landing.group.${name}.line`)}</h2>
              {features.map((feature) => (
                <article
                  key={feature}
                  id={feature}
                  className="grid scroll-mt-20 items-center gap-4.5 border-t py-5.5 desktop:grid-cols-[minmax(0,5fr)_minmax(0,6fr)] desktop:gap-12 desktop:py-7"
                >
                  <div>
                    <h3 className="text-xl leading-tight font-semibold tracking-tight">{t(`landing.feature.${feature}.title`)}</h3>
                    <p className="mt-2 max-w-[52ch] text-muted-foreground">{t(`landing.feature.${feature}.text`)}</p>
                  </div>
                  <Shot of={feature} className="rounded-xl border bg-card p-4.5 desktop:p-6" />
                </article>
              ))}
            </section>
          ))}
        </div>
      </div>
    </PublicFrame>
  )
}
