import { useMutation, useQueryClient } from '@tanstack/react-query'
import { saveFile } from '@/lib/saveFile'
import { socialApi } from './client'

/** Everything TrackOwn keeps about the user, from every service, as one ZIP file saved by the browser */
export const useDownloadData = () => {
  return useMutation({
    mutationFn: async () => {
      const { data } = await socialApi.GET('/api/my-data', { parseAs: 'blob' })
      const day = new Date().toLocaleDateString('sv')
      saveFile(data as unknown as Blob, `trackown-${day}.zip`)
    },
  })
}

/** Deletes the user's data everywhere, and their login. When it fails halfway, doing it again deletes the rest. */
export const useDeleteEverything = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async () => {
      await socialApi.DELETE('/api/my-data')
    },
    // Also when it failed, because some of it may be gone
    onSettled: () => {
      void queryClient.invalidateQueries()
    },
  })
}
