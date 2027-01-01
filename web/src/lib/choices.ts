import { useCallback } from 'react'
import { useLocation, useSearchParams } from 'react-router'
import type { InstrumentType } from '@/api/instruments'
import { readPeriod, writePeriod, type Period } from './period'

// The chosen period and accounts are part of the page's address, so the back button and bookmarks keep them

export const instrumentPage = (id: string) => `/investments/instruments/${id}`

/** The page that follows the chosen accounts at an address, if there is one there. */
export const pageWithAccounts = (pathname: string): string | undefined =>
  // Windows over a page have an address under it
  /^\/investments\/instruments\/[^/]+/.exec(pathname)?.[0] ??
  (/^\/investments(\/import|\/check)?$/.test(pathname) ? '/investments' : undefined) ??
  /^\/investments\/(transactions|income)/.exec(pathname)?.[0] ??
  /^\/banking\/transactions/.exec(pathname)?.[0] ??
  // The budget and subscriptions are about every account
  (/^\/banking(?!\/(budget|recurring))/.test(pathname) ? '/banking' : undefined)

const isBanking = (page: string) => page.startsWith('/banking')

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
  const here = pageWithAccounts(useLocation().pathname) ?? '/investments'
  const wanted = search.get('accounts')?.split(',') ?? []
  const listed = allIds.filter((id) => wanted.includes(id))
  const all = listed.length === 0 || listed.length === allIds.length
  const chosen = all ? allIds : listed

  /** The same page with these accounts, or another one. The period stays. */
  const linkTo = (ids: string[], page = here) => {
    const next = new URLSearchParams()
    // Each part keeps its own period: Banking's months and years, and the period and the year of the investment pages
    const periodParts = isBanking(page) ? ['month', 'year', 'from', 'to'] : ['period', 'year']
    const samePart = isBanking(page) === isBanking(here)
    for (const part of samePart ? periodParts : []) {
      const value = search.get(part)
      if (value) next.set(part, value)
    }
    if (ids.length > 0 && ids.length < allIds.length) next.set('accounts', ids.join(','))
    // Until the accounts are known, what the address says stays
    else if (samePart && allIds.length === 0 && wanted.length > 0) next.set('accounts', wanted.join(','))
    // Home always shows every kind
    const kind = search.get('kind')
    if (kind && page !== '/' && !isBanking(page)) next.set('kind', kind)
    const query = next.toString().replaceAll('%2C', ',')
    return query ? `${page}?${query}` : page
  }

  const linkToToggled = (id: string) => {
    const others = chosen.filter((each) => each !== id)
    if (!chosen.includes(id)) return linkTo([...chosen, id])
    return linkTo(others.length > 0 ? others : chosen)
  }

  return { chosen, all, linkTo, linkToToggled }
}

const kinds: InstrumentType[] = ['STOCK', 'ETF', 'BOND', 'TREASURY_BOND', 'FUND', 'OTHER']

/** The kind of holdings Investments is narrowed to, if any. */
export const useKind = (): InstrumentType | undefined => {
  const [search] = useSearchParams()
  const wanted = search.get('kind')
  return kinds.find((kind) => kind === wanted)
}

/** The same link narrowed to a kind, or to every kind without one. */
export const withKind = (link: string, kind?: InstrumentType) => {
  const [path = '', query = ''] = link.split('?')
  const params = new URLSearchParams(query)
  if (kind) params.set('kind', kind)
  else params.delete('kind')
  const text = params.toString().replaceAll('%2C', ',')
  return text ? `${path}?${text}` : path
}
