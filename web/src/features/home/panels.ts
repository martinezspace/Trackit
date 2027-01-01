import { storedFlag } from '@/lib/storedFlag'

/** What Home can show besides the net worth, in its order. Each is switched on or off in this browser. */
export const panels = {
  left: storedFlag('home.left', true),
  coming: storedFlag('home.coming', true),
  where: storedFlag('home.where', true),
  went: storedFlag('home.went', true),
  owned: storedFlag('home.owned', false),
  goals: storedFlag('home.goals', false),
  lasts: storedFlag('home.lasts', false),
}

export type PanelName = keyof typeof panels

export const panelNames = Object.keys(panels) as PanelName[]
