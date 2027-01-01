import { Landmark, TrendingUp } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useAnswerOtherAccount, type OtherAccount } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useFormat } from '@/lib/format'
import { useAccountsNotHere } from '@/lib/useAccountsNotHere'

/** Accounts payments name that aren't here, to add each or to say whose it is */
export const OtherAccountsWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const others = useAccountsNotHere()
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.othersTitle')} description={t('banking.othersIntro')} onClose={close}>
      {others?.length === 0 && <p>{t('banking.othersDone')}</p>}
      <ul className="grid divide-y">
        {others?.map((other) => (
          <Other key={other.number} other={other} />
        ))}
      </ul>
      <WindowActions>
        <Button onClick={close}>{t('banking.done')}</Button>
      </WindowActions>
    </Window>
  )
}

const Other = ({ other }: { other: OtherAccount }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const answer = useAnswerOtherAccount()
  const say = (mine: boolean) => answer.mutate({ number: other.number, answer: mine ? 'MINE' : 'NOT_MINE' })
  const title = `${other.bank ?? t('banking.otherAccount')} ·· ${other.number.slice(-4)}`
  const investing = other.kind === 'INVESTING'
  const Icon = investing ? TrendingUp : Landmark

  return (
    <li className="grid gap-3 py-4 first:pt-0" aria-label={title}>
      <div className="flex gap-3.5">
        <Icon size={20} className="mt-0.5 shrink-0 text-muted-foreground" aria-hidden />
        <div className="grid min-w-0 gap-0.5 leading-snug">
          <p className="font-semibold break-words">{[title, other.name].filter(Boolean).join(', ')}</p>
          <p className="text-sm text-muted-foreground">
            {t('banking.otherPayments', { count: other.count, from: format.date(other.firstDate), to: format.date(other.lastDate) })}
            {'. '}
            {other.moved
              .map(({ currency, sent, received }) => t('banking.otherMoved', { sent: format.money(sent), received: format.money(received), currency }))
              .join('. ')}
          </p>
          {other.title && (
            <p className="line-clamp-2 text-sm break-words text-muted-foreground">{t('banking.otherTitle', { title: other.title })}</p>
          )}
          <p className="mt-1.5">{t(`banking.otherKind.${other.kind}`)}</p>
        </div>
      </div>
      <div className="flex flex-wrap gap-2 desktop:pl-7.5">
        <ButtonLink to={investing ? '/investments/accounts/new' : '/banking/connect'}>
          {t(investing ? 'banking.otherAddInvestments' : 'banking.otherConnect')}
        </ButtonLink>
        <Button variant="outline" disabled={answer.isPending} onClick={() => say(true)}>
          {t(investing ? 'banking.otherNotNeeded' : 'banking.otherMine')}
        </Button>
        {!investing && (
          <Button variant="plain" disabled={answer.isPending} onClick={() => say(false)}>
            {t('banking.otherNotMine')}
          </Button>
        )}
      </div>
      <ErrorMessage error={answer.error} />
    </li>
  )
}
