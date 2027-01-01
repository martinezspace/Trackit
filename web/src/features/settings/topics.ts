import { Database, House, Landmark, Languages, Palette, Tags } from 'lucide-react'

/** The topics Settings is split into, in the order they're listed. Each has its own address under /settings. */
export const topics = [
  { path: 'colours', Icon: Palette },
  { path: 'language', Icon: Languages },
  { path: 'accounts', Icon: Landmark },
  { path: 'categories', Icon: Tags },
  { path: 'household', Icon: House },
  { path: 'data', Icon: Database },
] as const

export type Topic = (typeof topics)[number]['path']
