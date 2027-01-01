import { useState } from 'react'

/** What was chosen when the numbers on the page were asked for, until the ones for a newer choice arrive */
export const useSettled = <Choice>(choice: Choice, arrived: boolean): Choice => {
  const [kept, setKept] = useState(choice)
  if (!arrived) return kept
  if (JSON.stringify(kept) !== JSON.stringify(choice)) setKept(choice)
  return choice
}
