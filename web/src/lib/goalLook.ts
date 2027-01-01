import { CalendarCheck, LifeBuoy, Mountain, PiggyBank, type LucideIcon } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { Goal, GoalKind } from '@/api/goals'

export const goalIcons: Record<GoalKind, LucideIcon> = {
  NAMED: PiggyBank,
  MONTHLY_SAVINGS: CalendarCheck,
  EMERGENCY_FUND: LifeBuoy,
  NET_WORTH: Mountain,
}

/** What a goal is called: by the user, or by what it is */
export const useGoalName = () => {
  const { t } = useTranslation()
  return ({ kind, name, months }: Goal) =>
    kind === 'NAMED' ? (name ?? '') : kind === 'EMERGENCY_FUND' ? t('goals.fundFor', { count: months ?? 0 }) : t(`goals.kinds.${kind}`)
}
