import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useEveryAccount } from '@/api/accounts'
import { useAnswerOtherAccount, useOtherAccounts, type OtherAccount } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { findBroker } from '@/lib/brokers'
import { useFormat } from '@/lib/format'

const plain = (name: string) => name.toLowerCase().replaceAll(/[^\p{L}\d]/gu, '')

/**
 * Accounts the user's money moves through that TrackIt doesn't have. bank-account-service doesn't know about
 * investment accounts, so a broker's number is left out here when the user has an account at that broker.
 */
const useAccountsNotHere = () => {
  const others = useOtherAccounts().data
  const investments = useEveryAccount()
  if (!others || investments.isPending) return undefined
  const brokers = (investments.data ?? []).flatMap(({ brokerName }) => {
    const payee = findBroker(brokerName)?.payee
    return payee ? [plain(brokerName), plain(payee)] : [plain(brokerName)]
  })
  const isHere = ({ kind, name, bank }: OtherAccount) =>
    kind === 'INVESTING' && [name, bank].some((each) => each && brokers.some((broker) => plain(each).includes(broker)))
  return others.filter((other) => !isHere(other))
}

/** Says how many there are, over the period, because it changes every month's numbers */
export const OtherAccountsNotice = () => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const count = useAccountsNotHere()?.length ?? 0
  if (count === 0) return null

  return (
    <section
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-primary/40 bg-card px-4 py-3.5 desktop:px-6"
      aria-label={t('banking.others', { count })}
    >
      <div className="grid">
        <p className="font-semibold">{t('banking.others', { count })}</p>
        <p className="text-sm text-muted-foreground">{t('banking.othersHint')}</p>
      </div>
      <ButtonLink to={{ pathname: '/banking/other-accounts', search }}>{t('banking.othersOpen')}</ButtonLink>
    </section>
  )
}

/** Each of them, to add or to say whose it is */
export const OtherAccountsWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const others = useAccountsNotHere()
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.othersTitle')} description={t('banking.othersIntro')} onClose={close}>
      {others?.length === 0 && (
        <div className="grid gap-4">
          <p>{t('banking.othersDone')}</p>
          <Button className="justify-self-start" onClick={close}>
            {t('banking.done')}
          </Button>
        </div>
      )}
      <ul className="grid divide-y">
        {others?.map((other) => (
          <Other key={other.number} other={other} />
        ))}
      </ul>
    </Window>
  )
}

const Other = ({ other }: { other: OtherAccount }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const answer = useAnswerOtherAccount()
  const say = (mine: boolean) => answer.mutate({ number: other.number, answer: mine ? 'MINE' : 'NOT_MINE' })
  const title = `${other.bank ?? t('banking.otherAccount')} ··${other.number.slice(-4)}`
  const investing = other.kind === 'INVESTING'

  return (
    <li className="grid gap-2.5 py-4 first:pt-0 last:pb-0" aria-label={title}>
      <div className="grid gap-0.5">
        <p className="font-semibold break-words">{title}</p>
        {other.name && <p className="text-sm break-words text-muted-foreground">{other.name}</p>}
        {other.title && (
          <p className="line-clamp-2 text-sm break-words text-muted-foreground">{t('banking.otherTitle', { title: other.title })}</p>
        )}
      </div>
      <div className="grid gap-0.5 rounded-lg bg-accent px-3 py-2.5 text-sm">
        {other.moved.map(({ currency, sent, received }) => (
          <p key={currency} className="tabular-nums">
            {t('banking.otherMoved', { sent: format.money(sent), received: format.money(received), currency })}
          </p>
        ))}
        <p className="text-muted-foreground">
          {t('banking.otherPayments', {
            count: other.count,
            from: format.date(other.firstDate),
            to: format.date(other.lastDate),
          })}
        </p>
      </div>
      <p className="text-sm">{t(`banking.otherKind.${other.kind}`)}</p>
      <div className="flex flex-wrap gap-2">
        <ButtonLink to={investing ? '/investments/accounts/new' : '/banking/connect'}>
          {t(investing ? 'banking.otherAddInvestments' : 'banking.otherConnect')}
        </ButtonLink>
        <Button variant="outline" disabled={answer.isPending} onClick={() => say(true)}>
          {t(investing ? 'banking.otherNotNeeded' : 'banking.otherMine')}
        </Button>
        {!investing && (
          <Button variant="outline" disabled={answer.isPending} onClick={() => say(false)}>
            {t('banking.otherNotMine')}
          </Button>
        )}
      </div>
      <ErrorMessage error={answer.error} />
    </li>
  )
}
