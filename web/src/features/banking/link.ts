import { useSearchParams } from 'react-router'

// The budget doesn't follow the accounts, but keeps them for the way back
const kept = ['month', 'year', 'from', 'to', 'accounts', 'view']

/** The address of another page of Banking with the same period, accounts and view */
export const useBankingLink = () => {
  const [search] = useSearchParams()
  return (path: string, more: Record<string, string> = {}) => {
    const params = new URLSearchParams([...search].filter(([name]) => kept.includes(name)))
    for (const [name, value] of Object.entries(more)) params.set(name, value)
    return { pathname: path, search: params.toString().replaceAll('%2C', ',') }
  }
}
