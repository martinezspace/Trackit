import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router'
import { useDismissTrades, useOfferedTrades, usePublishPost, type OfferedTrade } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { InstrumentTile } from '@/components/InstrumentTile'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { shareText, tradeText } from '@/lib/trades'
import { PostEditor } from './PostEditor'

/** Pick one of the recent trades and say why, or stop being asked about all of them */
export const WriteWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const offered = useOfferedTrades()
  const close = () => navigate('/social', { preventScrollReset: true })

  return (
    <Window title={t('posts.writeTitle')} description={t('posts.writeIntro')} onClose={close}>
      <QueryState query={offered}>
        {(trades) =>
          trades.length ? (
            <Write trades={trades} onDone={close} />
          ) : (
            <div className="grid gap-3">
              <p>{t('posts.noTrades')}</p>
              <p className="text-muted-foreground">{t('posts.onlyShared')}</p>
              <ButtonLink variant="outline" className="justify-self-start" to="/settings#sharing">
                {t('posts.chooseAccounts')}
              </ButtonLink>
            </div>
          )
        }
      </QueryState>
    </Window>
  )
}

const Write = ({ trades, onDone }: { trades: OfferedTrade[]; onDone: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [params] = useSearchParams()
  const [tradeId, setTradeId] = useState(
    trades.find(({ tradeId }) => tradeId === params.get('trade'))?.tradeId ?? trades[0]!.tradeId,
  )
  const [body, setBody] = useState('')
  const publish = usePublishPost()
  const dismiss = useDismissTrades()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    publish.mutate({ tradeId, body }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <fieldset className="grid gap-2">
        <legend className="mb-1.5 text-sm font-semibold">{t('posts.whichTrade')}</legend>
        {trades.map((trade) => (
          <ChoiceTile
            key={trade.tradeId}
            name="trade"
            value={trade.tradeId}
            checked={tradeId === trade.tradeId}
            onChange={() => setTradeId(trade.tradeId)}
            icon={<InstrumentTile id={trade.instrumentId} name={trade.instrumentName} />}
            title={tradeText(trade, t, format)}
            subtitle={shareText(trade, t, format)}
          />
        ))}
      </fieldset>
      <PostEditor value={body} onChange={setBody} />
      <p className="text-sm text-muted-foreground">{t('posts.whoSees')}</p>
      <ErrorMessage error={publish.error ?? dismiss.error} />
      <div className="flex flex-wrap justify-between gap-2.5">
        <Button type="submit" disabled={publish.isPending || !body.trim()}>
          {t('posts.publish')}
        </Button>
        <Button
          type="button"
          variant="ghost"
          disabled={dismiss.isPending}
          onClick={() => dismiss.mutate(trades.map(({ tradeId }) => tradeId), { onSuccess: onDone })}
        >
          {t('posts.dismissAll')}
        </Button>
      </div>
    </form>
  )
}
