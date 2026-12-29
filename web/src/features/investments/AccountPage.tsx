import { Pencil, Plus, Upload } from 'lucide-react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useParams } from 'react-router'
import { useEveryAccount, useReopenAccount, type Account } from '@/api/accounts'
import { isRunning, useImports, type Import } from '@/api/imports'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { holdsBonds } from '@/lib/bonds'
import { findBroker } from '@/lib/brokers'
import { useFormat } from '@/lib/format'
import { Bonds } from './Bonds'

export const AccountPage = () => {
  const { t } = useTranslation()
  const { accountId } = useParams()
  const accounts = useEveryAccount()
  const account = accounts.data?.find(({ id }) => id === accountId)

  return (
    <Page
      title={account?.displayName ?? t('nav.investments')}
      subtitle={account && [holdsBonds(account) ? t('bonds.title') : account.brokerName, t(`accounts.type.${account.accountType}`), account.currency].join(', ')}
      back={{ to: '/investments', text: t('nav.investments') }}
      actions={
        account ? (
          <>
            <ButtonLink variant="secondary" to="edit">
              <Pencil aria-hidden />
              {t('accounts.edit')}
            </ButtonLink>
            {account.active && findBroker(account.brokerName) && (
              <ButtonLink to={`/investments/import?account=${account.id}`}>
                <Upload aria-hidden />
                {t('import.action')}
              </ButtonLink>
            )}
            {account.active && holdsBonds(account) && (
              <ButtonLink to="bonds/new">
                <Plus aria-hidden />
                {t('bonds.add')}
              </ButtonLink>
            )}
          </>
        ) : null
      }
    >
      <QueryState query={accounts}>
        {() =>
          account ? (
            <div className="grid gap-4">
              {!account.active && <Closed account={account} />}
              {holdsBonds(account) ? <Bonds account={account} /> : <ImportHistory account={account} />}
            </div>
          ) : (
            <p>{t('accounts.notFound')}</p>
          )
        }
      </QueryState>
      <Outlet />
    </Page>
  )
}

const Closed = ({ account }: { account: Account }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenAccount()

  return (
    <section className="grid gap-3 rounded-xl bg-card px-4 py-4 desktop:px-6">
      <p>{t('accounts.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}</p>
      <ErrorMessage error={reopen.error} />
      <Button className="justify-self-start" disabled={reopen.isPending} onClick={() => reopen.mutate(account.id)}>
        {t('accounts.reopen')}
      </Button>
    </section>
  )
}

const ImportHistory = ({ account }: { account: Account }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const imports = useImports(account.id)

  return (
    <Panel title={t('import.history')}>
      <QueryState query={imports}>
        {(loaded) =>
          loaded.length === 0 ? (
            <p className="text-muted-foreground">{t('import.historyEmpty')}</p>
          ) : (
            <ul className="-mx-3 divide-y">
              {loaded.map((each) => (
                <li key={each.id} className="py-0.5">
                  <Link
                    className="flex min-h-14 items-center justify-between gap-3.5 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
                    to={`/investments/accounts/${account.id}/imports/${each.id}`}
                  >
                    <span className="min-w-0">
                      <span className="block truncate font-semibold">{each.filename}</span>
                      <span className="block text-sm text-muted-foreground">
                        {format.dateTime(each.createdAt)}
                      </span>
                    </span>
                    <span className="shrink-0 text-sm text-muted-foreground">{outcome(each, t)}</span>
                  </Link>
                </li>
              ))}
            </ul>
          )
        }
      </QueryState>
    </Panel>
  )
}

const outcome = (each: Import, t: TFunction) => {
  if (isRunning(each)) return t('import.statusRunning')
  if (each.status === 'FAILED') return t('import.statusFailed')
  if (each.status === 'CANCELLED') return t('import.statusUndone')
  if (each.unknownCount || each.mismatchCount) return t('import.statusCheck')
  return t('import.done', { count: each.newCount ?? 0 })
}
