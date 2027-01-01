/** Everything the Features page explains, in its order. The texts are landing.feature.<name>, and say only what the app does today. */
export const groups = [
  { name: 'investments', features: ['returns', 'circle', 'tax', 'bonds', 'files'] },
  { name: 'banking', features: ['sorting', 'budget', 'recurring', 'shared'] },
  { name: 'together', features: ['household', 'goals', 'followers'] },
] as const

export type Feature = (typeof groups)[number]['features'][number]

export const featureCount = groups.reduce((sum, { features }) => sum + features.length, 0)

/** The ones the landing page shows */
export const shown: Feature[] = ['circle', 'returns', 'sorting', 'recurring', 'household', 'followers']
