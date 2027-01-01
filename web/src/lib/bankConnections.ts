import type { BankConnection } from '@/api/banking'

const day = 24 * 60 * 60 * 1000
/** TrackOwn asks every 6 hours, so by then the bank has failed to answer many times */
const staleAfter = 2 * day
/** Enough time to renew before anything is missing */
const remindBefore = 14 * day

/**
 * What stops a bank's accounts from staying up to date: its access has ended, new transactions stopped coming, or its
 * access is about to end. A connection the user ended has none.
 */
export type ConnectionProblem = 'ended' | 'stale' | 'ending'

// The backend's times are in UTC, without saying so
const timeOf = (dateTime: string | null) => (dateTime ? Date.parse(`${dateTime}Z`) : undefined)

export const problemOf = (connection: BankConnection): ConnectionProblem | undefined => {
  const { status, consentExpiresAt, lastSyncedAt, createdAt } = connection
  if (status === 'REVOKED' || status === 'PENDING') return undefined
  const now = Date.now()
  const until = timeOf(consentExpiresAt)
  if (status !== 'ACTIVE' || (until !== undefined && until <= now)) return 'ended'
  if (now - (timeOf(lastSyncedAt ?? createdAt) ?? now) > staleAfter) return 'stale'
  return until !== undefined && until - now < remindBefore ? 'ending' : undefined
}
