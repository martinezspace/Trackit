import type { TFunction } from 'i18next'
import { useSearchParams } from 'react-router'
import type { HouseholdOwner } from '@/api/household'
import { useHousehold, type Person } from '@/api/social'

const view = 'household'

/** The pages that can show the household too. The others are only the user's own. */
export const hasHouseholdView = (pathname: string) =>
  pathname === '/' || pathname === '/investments' || pathname.startsWith('/banking')

/** The same address showing the household, for links that keep the view */
export const withHousehold = (path: string, household: boolean) => (household ? `${path}?view=${view}` : path)

/**
 * Whether the page shows the user's own money or what they and their partner share. It's in the address
 * (view=household), and without a partner it's always their own.
 */
export const useHouseholdView = () => {
  const [search, setSearch] = useSearchParams()
  const household = useHousehold()
  const partner = household.data?.partner ?? null
  const isHousehold = search.get('view') === view && (partner !== null || household.isPending)

  const show = (chosen: 'me' | 'household') =>
    setSearch(
      (current) => {
        // Chosen accounts, kinds and categories are the user's own
        for (const part of ['view', 'accounts', 'kind', 'category']) current.delete(part)
        if (chosen === view) current.set('view', view)
        return current
      },
      { preventScrollReset: true },
    )

  return { partner, isHousehold, show }
}

export const ownerName = (t: TFunction, owner: HouseholdOwner, partner: Person | null) =>
  owner === 'ME' ? t('household.you') : owner === 'JOINT' ? t('household.joint') : (partner?.displayName ?? '')

// Each keeps its colour on every page
export const ownerColours: Record<HouseholdOwner, string> = {
  ME: 'var(--primary)',
  PARTNER: 'var(--blue)',
  JOINT: 'var(--chart-3)',
}
