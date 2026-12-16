import type { UseQueryResult } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'

type Props<Data> = {
  query: UseQueryResult<Data>
  children: (data: Data) => ReactNode
}

/** Shows data once it's loaded, and says so when it's loading or couldn't be. */
export const QueryState = <Data,>({ query, children }: Props<Data>) => {
  const { t } = useTranslation()

  // Data that loaded earlier stays visible, even when refreshing it fails
  if (query.data !== undefined) return children(query.data)
  if (query.isPending) return <p className="text-muted-foreground">{t('loading')}</p>
  return (
    <div className="flex flex-wrap items-center gap-3" role="alert">
      <p>{t('error.load')}</p>
      <Button variant="outline" onClick={() => query.refetch()}>
        {t('error.retry')}
      </Button>
    </div>
  )
}
