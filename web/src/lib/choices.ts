import { useCallback } from 'react'
import { useSearchParams } from 'react-router'
import { readPeriod, writePeriod, type Period } from './period'

// The chosen period and accounts are part of the page's address, so the back button and bookmarks keep them

export const usePeriod = () => {
  const [search, setSearch] = useSearchParams()

  const setPeriod = useCallback(
    (period: Period) =>
      setSearch(
        (current) => {
          const written = writePeriod(period)
          if (written) current.set('period', written)
          else current.delete('period')
          return current
        },
        { preventScrollReset: true },
      ),
    [setSearch],
  )

  return { period: readPeriod(search.get('period')), setPeriod }
}

/** Which of the given accounts are chosen. No choice means all of them, so at least one always is. */
export const useChosenAccounts = (allIds: string[]) => {
  const [search] = useSearchParams()
  const wanted = search.get('accounts')?.split(',') ?? []
  const listed = allIds.filter((id) => wanted.includes(id))
  const all = listed.length === 0 || listed.length === allIds.length
  const chosen = all ? allIds : listed

  /** The Investments page with these accounts. The period stays. */
  const linkTo = (ids: string[]) => {
    const next = new URLSearchParams()
    const period = search.get('period')
    if (period) next.set('period', period)
    if (ids.length > 0 && ids.length < allIds.length) next.set('accounts', ids.join(','))
    const query = next.toString().replaceAll('%2C', ',')
    return query ? `/investments?${query}` : '/investments'
  }

  const linkToToggled = (id: string) => {
    const others = chosen.filter((each) => each !== id)
    if (!chosen.includes(id)) return linkTo([...chosen, id])
    return linkTo(others.length > 0 ? others : chosen)
  }

  return { chosen, all, linkTo, linkToToggled }
}
