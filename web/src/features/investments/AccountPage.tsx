import { Upload } from 'lucide-react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router'
import { useAccounts, type Account } from '@/api/accounts'
import { isRunning, useImports, type Import } from '@/api/imports'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { findBroker } from '@/lib/brokers'
import { useFormat } from '@/lib/format'

export const AccountPage = () => {
  const { t } = useTranslation()
  const { accountId } = useParams()
  const accounts = useAccounts()
  const account = accounts.data?.find(({ id }) => id === accountId)

  return (
    <Page
      title={account?.displayName ?? t('nav.investments')}
      subtitle={account && [account.brokerName, t(`accounts.type.${account.accountType}`), account.currency].join(', ')}
      back={{ to: '/investments', text: t('nav.investments') }}
      actions={
        account && findBroker(account.brokerName) ? (
          <ButtonLink to={`/investments/import?account=${account.id}`}>
            <Upload aria-hidden />
            {t('import.action')}
          </ButtonLink>
        ) : null
      }
    >
      <QueryState query={accounts}>
        {() => (account ? <ImportHistory account={account} /> : <p>{t('accounts.notFound')}</p>)}
      </QueryState>
    </Page>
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
