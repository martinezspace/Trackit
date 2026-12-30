import { Plus } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate, Outlet } from 'react-router'
import { useProperties, type Property } from '@/api/assets'
import { ButtonLink } from '@/components/ButtonLink'
import { NoticeList } from '@/components/NoticeList'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { showsAssets } from '@/lib/assets'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { isOverAYearAgo, useValueSource } from './property'
import { PropertyIcon } from './PropertyIcon'

/** What the user owns outside of accounts. So far that's property. While it's hidden, its address leads to the Dashboard. */
export const AssetsPage = () => (showsAssets() ? <Assets /> : <Navigate to="/" replace />)

const Assets = () => {
  const { t } = useTranslation()
  const properties = useProperties()

  return (
    <Page title={t('assets.title')} actions={properties.data?.length ? <AddLink /> : undefined}>
      <QueryState query={properties}>
        {(loaded) =>
          loaded.length === 0 ? (
            <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center">
              <h2 className="text-lg font-semibold">{t('assets.property')}</h2>
              <p className="max-w-[52ch] text-muted-foreground">{t('assets.empty')}</p>
              <AddLink />
            </section>
          ) : (
            <Properties properties={loaded} />
          )
        }
      </QueryState>
      <Outlet />
    </Page>
  )
}

const AddLink = () => {
  const { t } = useTranslation()
  return (
    <ButtonLink to="/assets/new" preventScrollReset>
      <Plus aria-hidden />
      {t('assets.add')}
    </ButtonLink>
  )
}

const Properties = ({ properties }: { properties: Property[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const owned = properties.filter(({ soldOn }) => !soldOn)
  // One that isn't valued yet leaves the rest countable, and says so in its row
  const valued = owned.filter(({ values }) => values.length > 0)
  const total = valued.some(({ value }) => value === null) ? null : valued.reduce((sum, { value }) => sum + Number(value), 0)
  const old = owned.filter(({ values }) => values[0] && values[0].source !== 'ESTIMATE' && isOverAYearAgo(values[0].date))

  return (
    <>
      <NoticeList
        notices={old.map(({ id, name }) => ({
          key: id,
          text: t('assets.old', { name }),
          links: [{ to: `/assets/${id}`, text: t('assets.update') }],
        }))}
      />
      <Panel title={t('assets.property')}>
        {valued.length > 1 && (
          <p>
            <span className="block text-sm text-muted-foreground">{[t('assets.total'), currency].join(', ')}</span>
            <span className="text-4xl font-light tracking-tight">{format.money(total, 0)}</span>
          </p>
        )}
        <ul className="-mx-3 divide-y">
          {[...owned, ...properties.filter(({ soldOn }) => soldOn)].map((property) => (
            <li key={property.id} className="py-0.5">
              <Row property={property} />
            </li>
          ))}
        </ul>
      </Panel>
    </>
  )
}

const Row = ({ property }: { property: Property }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const sourceOf = useValueSource()
  const { id, type, name, area, sharePct, soldOn, value } = property
  const about = [
    t(`assets.types.${type}`),
    area && `${format.decimal(Number(area))} m²`,
    Number(sharePct) < 100 && t('assets.yourShare', { share: format.decimal(Number(sharePct)) }),
  ]

  return (
    <Link
      className="flex min-h-14 items-center gap-3 rounded-lg px-3 py-2 transition-colors hover:bg-accent"
      to={`/assets/${id}`}
      preventScrollReset
    >
      <PropertyIcon type={type} />
      {/* The spaces keep the words apart for screen readers, and blocks don't show them */}
      <span className="min-w-0 flex-1">
        <span className="block font-semibold break-words">{name}</span>{' '}
        <span className="block text-sm text-muted-foreground">{about.filter(Boolean).join(', ')}</span>
      </span>{' '}
      <span className="shrink-0 text-right max-desktop:max-w-[45%]">
        {!soldOn && <span className="block font-semibold">{format.money(value, 0)}</span>}{' '}
        <span className="block text-sm text-muted-foreground">{sourceOf(property)}</span>
      </span>
    </Link>
  )
}
