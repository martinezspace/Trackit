import { Database, House, Landmark, Palette, Tags, Users } from 'lucide-react'

/** The topics Settings is split into, in the order they're listed. Each has its own address under /settings. */
export const topics = [
  { path: 'display', Icon: Palette },
  { path: 'accounts', Icon: Landmark },
  { path: 'categories', Icon: Tags },
  { path: 'sharing', Icon: Users },
  { path: 'household', Icon: House },
  { path: 'data', Icon: Database },
] as const

export type Topic = (typeof topics)[number]['path']
