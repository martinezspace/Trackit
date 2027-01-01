import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { ColumnMatch } from '@/lib/matching'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'

export type Import = components['schemas']['ImportBatchResponseDTO']
export type ImportIssue = components['schemas']['ImportIssueResponseDTO']
export type ImportPreview = components['schemas']['ImportPreviewResponseDTO']
export type ImportFormat = Import['brokerFormat']

const importsKey = (accountId: string) => ['imports', accountId]

export const isRunning = ({ status }: Import) => status === 'PENDING' || status === 'PROCESSING'

/** All imports of an account, newest first. */
export const useImports = (accountId: string) => {
  return useQuery({
    queryKey: importsKey(accountId),
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/import-batches', { params: { query: { accountId } } })
      return data
    },
    refetchInterval: ({ state }) => (state.data?.some(isRunning) ? 2000 : false),
  })
}

/** One import. Asks again every second until it's finished. */
export const useImport = (accountId: string, id: string) => {
  const queryClient = useQueryClient()
  return useQuery({
    queryKey: [...importsKey(accountId), id],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/import-batches/{id}', {
        params: { path: { id }, query: { accountId } },
      })
      // It changed what the account is worth
      if (!isRunning(data!)) void queryClient.invalidateQueries({ queryKey: portfolioKey })
      return data!
    },
    refetchInterval: ({ state }) => (state.data && isRunning(state.data) ? 1000 : false),
  })
}

/** The rows of a finished import that weren't imported. */
export const useImportIssues = (accountId: string, id: string) => {
  return useQuery({
    queryKey: [...importsKey(accountId), id, 'issues'],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/import-batches/{id}/issues', {
        params: { path: { id }, query: { accountId } },
      })
      return data
    },
  })
}

/** What a file of a broker TrackOwn doesn't know would bring, with its columns matched like this. Nothing is saved. */
export const useImportPreview = (accountId: string, file: File, match: ColumnMatch | undefined) => {
  return useQuery({
    queryKey: ['import-preview', accountId, file.name, file.size, file.lastModified, match],
    queryFn: async () => {
      const form = new FormData()
      form.append('file', file)
      if (match) form.append('match', JSON.stringify(match))
      const { data } = await investmentsApi.POST('/api/import/preview', {
        params: { query: { accountId } },
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    // The last answer stays while a change is tried
    placeholderData: keepPreviousData,
    retry: false,
    // Someone's file isn't kept around, and another one can have the same name
    gcTime: 0,
  })
}

type Upload = { accountId: string; format: ImportFormat; file: File; match?: ColumnMatch }

export const useUploadFile = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ accountId, format, file, match }: Upload) => {
      const form = new FormData()
      form.append('file', file)
      if (match) form.append('match', JSON.stringify(match))
      const { data } = await investmentsApi.POST('/api/import', {
        params: { query: { accountId, brokerFormat: format } },
        // The generated type can't describe a file, so the form is passed through as it is
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    onSuccess: ({ accountId }) => queryClient.invalidateQueries({ queryKey: importsKey(accountId) }),
  })
}

/** Takes back everything an import added. */
export const useUndoImport = (accountId: string, id: string) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async () => {
      await investmentsApi.PATCH('/api/import-batches/{id}/cancel', { params: { path: { id }, query: { accountId } } })
    },
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: importsKey(accountId) }),
        queryClient.invalidateQueries({ queryKey: portfolioKey }),
      ]),
  })
}
