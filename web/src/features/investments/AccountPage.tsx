import { FileSpreadsheet, Pencil, Plus, Upload } from 'lucide-react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Outlet, useParams } from 'react-router'
import { useEveryAccount, useReopenAccount, type Account } from '@/api/accounts'
import { isRunning, useImports, type Import } from '@/api/imports'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { ListRow } from '@/components/ListRow'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { holdsBonds } from '@/lib/bonds'
import { useFormat } from '@/lib/format'
import { Bonds } from './Bonds'

/** What isn't on Investments with only this account chosen: its imports, or its bonds, and whether it's closed. */
export const AccountPage = () => {
  const { t } = useTranslation()
  const { accountId } = useParams()
  const accounts = useEveryAccount()
  const account = accounts.data?.find(({ id }) => id === accountId)

  return (
    <>
      <Page
        title={account?.displayName ?? t('nav.investments')}
        subtitle={
          account &&
          [holdsBonds(account) ? t('bonds.title') : account.brokerName, t(`accounts.type.${account.accountType}`), account.currency].join(', ')
        }
        back={{ to: account?.active ? `/investments?accounts=${account.id}` : '/investments', text: t('nav.investments') }}
        actions={
          account && (
            <>
              <ButtonLink variant="outline" to="edit">
                <Pencil aria-hidden />
                {t('accounts.edit')}
              </ButtonLink>
              {account.active && !holdsBonds(account) && (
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
          )
        }
      >
        <QueryState query={accounts}>
          {() =>
            account ? (
              <>
                {!account.active && <Closed account={account} />}
                {holdsBonds(account) ? <Bonds account={account} /> : <ImportHistory account={account} />}
              </>
            ) : (
              <p className="px-4 py-5 desktop:px-7">{t('accounts.notFound')}</p>
            )
          }
        </QueryState>
      </Page>
      <Outlet />
    </>
  )
}

const Closed = ({ account }: { account: Account }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenAccount()

  return (
    <section className="flex flex-wrap items-center justify-between gap-3 border-b bg-secondary px-4 py-3.5 desktop:px-7">
      <p>{t('accounts.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}</p>
      <Button variant="outline" disabled={reopen.isPending} onClick={() => reopen.mutate(account.id)}>
        {t('accounts.reopen')}
      </Button>
      <ErrorMessage error={reopen.error} />
    </section>
  )
}

const ImportHistory = ({ account }: { account: Account }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const imports = useImports(account.id)

  return (
    <div className="cells">
      <Panel title={t('import.history')} className="desktop:px-7">
        <QueryState query={imports}>
          {(loaded) =>
            loaded.length === 0 ? (
              <p className="text-muted-foreground">{t('import.historyEmpty')}</p>
            ) : (
              <ul className="divide-y">
                {loaded.map((each) => (
                  <ListRow
                    key={each.id}
                    icon={<FileSpreadsheet className="w-6 shrink-0 text-muted-foreground" size={19} aria-hidden />}
                    name={each.filename}
                    detail={format.dateTime(each.createdAt)}
                    aside={outcome(each, t)}
                    to={`/investments/accounts/${account.id}/imports/${each.id}`}
                  />
                ))}
              </ul>
            )
          }
        </QueryState>
      </Panel>
    </div>
  )
}

const outcome = (each: Import, t: TFunction) => {
  if (isRunning(each)) return t('import.statusRunning')
  if (each.status === 'FAILED') return t('import.statusFailed')
  if (each.status === 'CANCELLED') return t('import.statusUndone')
  if (each.unknownCount || each.mismatchCount) return t('import.statusCheck')
  return t('import.done', { count: each.newCount ?? 0 })
}
