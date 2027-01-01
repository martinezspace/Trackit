import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMainCurrency } from '@/lib/mainCurrency'
import type { Dates } from '@/lib/period'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'

/** An instrument the user traded, and what they said about it. */
export type Instrument = components['schemas']['UserInstrumentResponseDTO']
export type InstrumentType = Instrument['type']
type PositionResponse = components['schemas']['InstrumentPositionResponseDTO']
// The generated type leaves out that this can be null
export type InstrumentPosition = Omit<PositionResponse, 'bond'> & { bond: PositionResponse['bond'] | null }
export type Transaction = components['schemas']['InstrumentTransactionResponseDTO']

/**
 * Where any instrument's logo is, also one the user doesn't own: investment-service sends the browser on to
 * Elbstream, or answers 404 when there's none.
 */
export const instrumentLogo = (id: string) => `${window.location.origin}/api/investments/api/instruments/${id}/logo`

// Under the portfolio's key, so that whatever changes the portfolio refreshes these too
const instrumentsKey = [...portfolioKey, 'instruments']

export const useInstruments = () => {
  return useQuery({
    queryKey: instrumentsKey,
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/user-instruments')
      return data
    },
  })
}

/** What a share cost on the market each day, whoever owns it. Without the user's own numbers. */
export const usePrices = (instrumentId: string) => {
  return useQuery({
    queryKey: ['prices', instrumentId],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/instruments/{id}/prices', { params: { path: { id: instrumentId } } })
      return data!
    },
    // They change once a day, and a page of posts asks for many
    staleTime: 10 * 60_000,
  })
}

/** One instrument on the given accounts. The dates choose the prices and what was earned. No accounts means all of them. */
export const useInstrumentPosition = (instrumentId: string, accountIds: string[], dates: Partial<Dates>) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...instrumentsKey, instrumentId, accountIds, dates, currency],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/portfolio/instruments/{instrumentId}', {
        params: { path: { instrumentId }, query: { accountIds, ...dates, currency } },
      })
      return data!
    },
    // The earlier numbers stay until the new ones arrive, but never those of another instrument
    placeholderData: (previous) => (previous?.instrumentId === instrumentId ? previous : undefined),
    refetchInterval: ({ state }) => (state.data?.importing ? 2000 : false),
  })
}

type Answer = {
  instrument: Instrument
  type: InstrumentType
  country: string | null
  /** Whether it's tax-free on an OKI. Null leaves what was answered before. */
  okiTaxFree: boolean | null
  /** The same share under another name */
  sameAs?: Instrument
}

/** Saves what an instrument is. Gives back the id that stays, which is another one after a merge. */
export const useConfirmInstrument = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ instrument, type, country, okiTaxFree, sameAs }: Answer) => {
      let stays = instrument
      if (sameAs) {
        // The one with an ISIN has to stay
        const goes = instrument.isin ? sameAs : instrument
        stays = instrument.isin ? instrument : sameAs
        await investmentsApi.POST('/api/user-instruments/{instrumentId}/merge', {
          params: { path: { instrumentId: goes.id } },
          body: { intoInstrumentId: stays.id },
        })
        // The other one keeps the answer it already has
        if (stays !== instrument && stays.confirmed) return stays.id
      }
      await investmentsApi.PUT('/api/user-instruments/{instrumentId}', {
        params: { path: { instrumentId: stays.id } },
        body: { type, country: country ?? undefined, okiTaxFree: okiTaxFree ?? undefined },
      })
      return stays.id
    },
    // Also after a failure, because the merge may have worked
    onSettled: () => queryClient.invalidateQueries({ queryKey: portfolioKey }),
  })
}

export const useUndoMerge = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (instrumentId: string) =>
      investmentsApi.DELETE('/api/user-instruments/{instrumentId}/merge', { params: { path: { instrumentId } } }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: portfolioKey }),
  })
}
