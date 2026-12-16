import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import type { Account, NewAccount } from '@/api/accounts'
import type { Import, ImportIssue } from '@/api/imports'

const api = `${window.location.origin}/api/investments/api`

/** Stands in for the backend. Tests put their data here, and it's emptied after each one. */
export const backend = {
  accounts: [] as Account[],
  imports: [] as Import[],
  issues: [] as ImportIssue[],
  uploads: [] as { accountId: string | null; format: string | null }[],
}

export const resetBackend = () => {
  backend.accounts = []
  backend.imports = []
  backend.issues = []
  backend.uploads = []
}

export const account = (changes: Partial<Account> = {}): Account => {
  return {
    id: 'a1',
    accountType: 'BROKERAGE',
    brokerName: 'XTB',
    displayName: 'My XTB',
    accountNumber: null,
    currency: 'PLN',
    active: true,
    notes: null,
    createdAt: '2026-01-01T10:00:00Z',
    ...changes,
  }
}

export const finishedImport = (changes: Partial<Import> = {}): Import => {
  return {
    id: 'i1',
    accountId: 'a1',
    brokerFormat: 'XTB_STANDARD',
    filename: 'xtb.xlsx',
    status: 'COMPLETED',
    newCount: 12,
    duplicateCount: 3,
    skippedCount: 0,
    failedCount: 0,
    failureReason: null,
    finishedAt: '2026-01-02T10:00:05Z',
    createdAt: '2026-01-02T10:00:00Z',
    ...changes,
  }
}

const find = (id: unknown) => backend.imports.find((each) => each.id === id)
const missing = () => HttpResponse.json({ error: 'Import Batch Not Found' }, { status: 404 })

export const server = setupServer(
  http.get(`${api}/investment-accounts`, () => HttpResponse.json(backend.accounts)),
  http.post(`${api}/investment-accounts`, async ({ request }) => {
    const { displayName, ...rest } = (await request.json()) as NewAccount
    const created = account({ ...(rest as Partial<Account>), id: 'a9', displayName: displayName ?? '' })
    backend.accounts.push(created)
    return HttpResponse.json(created, { status: 201 })
  }),
  http.post(`${api}/import`, ({ request }) => {
    const query = new URL(request.url).searchParams
    backend.uploads.push({ accountId: query.get('accountId'), format: query.get('brokerFormat') })
    const started = finishedImport({ accountId: query.get('accountId') ?? '' })
    backend.imports.push(started)
    return HttpResponse.json({ ...started, status: 'PENDING', newCount: null }, { status: 202 })
  }),
  http.get(`${api}/import-batches`, () => HttpResponse.json(backend.imports)),
  http.get(`${api}/import-batches/:id`, ({ params }) => {
    const found = find(params.id)
    return found ? HttpResponse.json(found) : missing()
  }),
  http.get(`${api}/import-batches/:id/issues`, () => HttpResponse.json(backend.issues)),
  http.patch(`${api}/import-batches/:id/cancel`, ({ params }) => {
    const found = find(params.id)
    if (!found) return missing()
    found.status = 'CANCELLED'
    return HttpResponse.json(found)
  }),
)

export { api }
