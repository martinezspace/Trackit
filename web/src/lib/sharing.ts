import type { Sharing } from '@/api/social'

/** In the order of the board: percentages first, then what's off at the start */
export const sharingItems: (keyof Sharing)[] = [
  'savingsRate',
  'performance',
  'netWorthGrowth',
  'portfolioInPosts',
  'amountSaved',
  'netWorth',
]
