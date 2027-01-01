import { useTranslation } from 'react-i18next'
import { CompanyLogo } from '@/components/CompanyLogo'
import { ElbstreamCredit } from '@/components/LogoCredit'
import { PageTitle } from '@/components/Page'
import { PublicFrame, PublicHead } from '@/components/PublicFrame'
import { banks } from '@/lib/banks'
import { brokers, type Broker } from '@/lib/brokers'

/** Whose files the app reads */
export const BanksPage = () => {
  const { t } = useTranslation()
  return (
    <PublicFrame top={<PublicHead title={t('landing.nav.banks')} text={t('landing.banksText')} />}>
      <PageTitle>{t('landing.nav.banks')}</PageTitle>
      <div className="mx-auto grid max-w-[1304px] gap-10 px-4 py-8 desktop:px-8 desktop:py-14">
        <Names title={t('landing.banks')} of={banks} />
        <Names title={t('landing.brokers')} of={brokers} />
        <ElbstreamCredit />
      </div>
    </PublicFrame>
  )
}

type Company = Pick<Broker, 'name' | 'letters' | 'colour' | 'symbol' | 'mark'>

const Names = ({ title, of }: { title: string; of: Company[] }) => (
  <section>
    <h2 className="mb-4 text-xl font-semibold tracking-tight">{title}</h2>
    <ul className="grid gap-2.5 desktop:grid-cols-2 beside:grid-cols-3 wide:grid-cols-4">
      {of.map(({ name, letters, colour, symbol, mark }) => (
        <li key={name} className="flex items-center gap-3 rounded-xl border bg-card px-3.5 py-3 font-medium">
          <CompanyLogo letters={letters} colour={colour} symbol={symbol} mark={mark} />
          {name}
        </li>
      ))}
    </ul>
  </section>
)
