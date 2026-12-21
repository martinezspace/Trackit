import { useTranslation } from 'react-i18next'
import { useNewNotifications } from '@/api/social'

/** How many notifications are new, next to what leads to them. Nothing when there are none. */
export const NewCount = ({ className = '' }: { className?: string }) => {
  const { t } = useTranslation()
  const count = useNewNotifications().data
  if (!count) return null
  return (
    <span
      className={`grid h-5 min-w-5 place-items-center rounded-full bg-primary px-1.5 text-xs font-semibold text-primary-foreground tabular-nums ${className}`}
    >
      <span aria-hidden>{count > 99 ? '99+' : count}</span>
      <span className="sr-only">, {t('notifications.newCount', { count })}</span>
    </span>
  )
}
