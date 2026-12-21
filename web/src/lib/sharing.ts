import type { HouseholdSharing, Sharing } from '@/api/social'

/** What a partner sees until something is chosen */
export const nothingShared: HouseholdSharing = { followerView: false, accounts: [] }

/** In the order of the board: percentages first, then what's off at the start */
export const sharingItems: (keyof Sharing)[] = [
  'savingsRate',
  'performance',
  'netWorthGrowth',
  'portfolioInPosts',
  'amountSaved',
  'netWorth',
]
