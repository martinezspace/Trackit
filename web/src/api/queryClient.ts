import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './client'

// Asking again doesn't help when the request itself was refused, for example because something doesn't exist
const worthRetrying = (failures: number, error: Error) => {
  const refused = error instanceof ApiError && error.status < 500
  return !refused && failures < 2
}

export const createQueryClient = () => {
  return new QueryClient({ defaultOptions: { queries: { retry: worthRetrying } } })
}
