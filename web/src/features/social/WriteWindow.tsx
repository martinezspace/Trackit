import { Users } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router'
import { useHousehold, useOfferedTrades, useProfile, usePublishPost, useUpdateSharing, type OfferedTrade } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Hint } from '@/components/Hint'
import { QueryState } from '@/components/QueryState'
import { Switch } from '@/components/Switch'
import { Button } from '@/components/ui/button'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { publicNameOf } from '@/lib/accountNames'
import { useFormat } from '@/lib/format'
import { shareText, tradeText } from '@/lib/trades'
import { PostEditor } from './PostEditor'

/** Pick one of the recent trades and say why */
export const WriteWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const offered = useOfferedTrades()
  const close = () => navigate('/social', { preventScrollReset: true })

  return (
    <Window title={t('posts.writeTitle')} onClose={close}>
      <QueryState query={offered}>
        {(trades) =>
          trades.length ? (
            <Write trades={trades} onDone={close} />
          ) : (
            <div className="grid justify-items-start gap-3">
              <p>{t('posts.noTrades')}</p>
              <p className="text-muted-foreground">{t('posts.onlyShared')}</p>
              <ButtonLink variant="outline" to="/profile">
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
  const [tradeId, setTradeId] = useState(params.get('trade') ?? '')
  const [body, setBody] = useState('')
  const publish = usePublishPost()
  const profile = useProfile().data
  const household = useHousehold().data
  const sharing = useUpdateSharing()
  const trade = trades.find((each) => each.tradeId === tradeId) ?? trades[0]!
  const partner = household?.sharing.followerView ? household.partner : null
  const followers = profile?.followers ?? 0

  const submit = (event: FormEvent) => {
    event.preventDefault()
    publish.mutate({ tradeId: trade.tradeId, body }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <Field label={t('posts.whichTrade')}>
        {(ids) => (
          <NativeSelect {...ids} className="w-full" value={trade.tradeId} onChange={(event) => setTradeId(event.target.value)}>
            {trades.map((each) => (
              <NativeSelectOption key={each.tradeId} value={each.tradeId}>
                {tradeText(each, t, format)}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        )}
      </Field>
      <PostEditor value={body} onChange={setBody} />
      {profile && (
        <div className="flex items-center justify-between gap-4">
          <div className="leading-snug">
            <p className="font-semibold">{t('posts.wholeCircle')}</p>
            <p className="mt-0.5 text-sm text-muted-foreground">{t('posts.wholeCircleHint', { account: publicNameOf(t, trade) })}</p>
          </div>
          <Switch
            label={t('posts.wholeCircle')}
            checked={sharing.isPending ? (sharing.variables.portfolioInPosts ?? false) : profile.sharing.portfolioInPosts}
            disabled={sharing.isPending}
            onChange={(portfolioInPosts) => sharing.mutate({ portfolioInPosts })}
          />
        </div>
      )}
      <Hint
        icon={Users}
        title={partner ? t('posts.whoSeesBoth', { count: followers, name: partner.displayName }) : t('posts.whoSees', { count: followers })}
      >
        {`${shareText(trade, t, format)} ${t('posts.neverAmounts')}`}
      </Hint>
      <ErrorMessage error={publish.error ?? sharing.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={publish.isPending || sharing.isPending || !body.trim()}>
          {t('posts.publish')}
        </Button>
      </WindowActions>
    </form>
  )
}
