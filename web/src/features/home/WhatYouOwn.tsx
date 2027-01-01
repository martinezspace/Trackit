import { useTranslation } from 'react-i18next'
import { Panel } from '@/components/Panel'
import { PartList, type LinkedPart } from '@/components/PartList'
import { withKind } from '@/lib/choices'
import { kindColours } from '@/lib/kinds'
import type { WithAssets } from '@/lib/netWorth'

/** Everything by its kind, such as stocks and ETFs, with the money waiting at brokers and banks together. */
export const WhatYouOwn = ({ portfolio }: { portfolio: WithAssets }) => {
  const { t } = useTranslation()
  const part = (id: string, name: string, value: number, colour: string, to?: string): LinkedPart => ({
    id,
    name,
    shortName: name,
    value,
    colour,
    to,
  })
  const parts = [
    ...portfolio.kinds.map(({ instrumentType: kind, performance }) =>
      part(kind, t(`holdingKinds.${kind}`), Number(performance.value ?? 0), kindColours[kind], withKind('/investments', kind)),
    ),
    part('money', t('home.money'), Number(portfolio.cash ?? 0) + (portfolio.banks?.end ?? 0), 'var(--chart-cash)'),
    part('property', t('home.property'), portfolio.assets?.end ?? 0, 'var(--chart-property)', '/assets'),
  ]
    .filter(({ value }) => value > 0)
    .toSorted((a, b) => b.value - a.value)

  return (
    <Panel title={t('home.own')}>
      {parts.length === 0 ? (
        <p className="text-muted-foreground">{t('home.nothingHeld')}</p>
      ) : (
        <PartList parts={parts} total={portfolio.performance.value} />
      )}
    </Panel>
  )
}
