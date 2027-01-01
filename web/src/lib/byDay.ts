/** Things that happened, grouped by their day, in the order given */
export const byDay = <Item>(items: Item[], dayOf: (item: Item) => string) => {
  const days = new Map<string, Item[]>()
  for (const item of items) days.set(dayOf(item), [...(days.get(dayOf(item)) ?? []), item])
  return [...days.entries()]
}
