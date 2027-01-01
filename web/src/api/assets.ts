import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { showsAssets } from '@/lib/assets'
import { useMainCurrency } from '@/lib/mainCurrency'
import { investmentsApi } from './client'
import type { components } from './investments.schema'

type PropertyResponse = components['schemas']['PropertyResponseDTO']
/** An address with where it is. Both it and the estimate can be missing, which the generated types can't say about an object. */
export type Place = components['schemas']['PlaceDTO']
export type Town = components['schemas']['TownResponseDTO']
export type Street = components['schemas']['StreetResponseDTO']
export type HouseNumber = { number: string; place: Place }
export type PropertyEstimate = components['schemas']['PropertyEstimateResponseDTO']
export type Property = Omit<PropertyResponse, 'place' | 'estimate'> & { place: Place | null; estimate: PropertyEstimate | null }
export type NewProperty = components['schemas']['PropertyCreateDTO']
export type PropertyChange = components['schemas']['PropertyUpdateDTO']
export type AssetDays = components['schemas']['AssetDaysResponseDTO']

const assetsKey = ['assets']

/** The user's property, in the order it was added, with values in the main currency. Not asked for while it's hidden. */
export const useProperties = () => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...assetsKey, 'properties', currency],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/properties', { params: { query: { currency } } })
      return data as Property[]
    },
    enabled: showsAssets(),
    placeholderData: keepPreviousData,
  })
}

/** What all of it was worth on each day, for net worth. Nothing is asked while enabled is false. */
export const useAssetDays = (from: string, to: string, enabled: boolean) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...assetsKey, 'days', from, to, currency],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/properties/days', { params: { query: { from, to, currency } } })
      return data!
    },
    enabled,
    placeholderData: keepPreviousData,
  })
}

// The government's registers, which don't change while someone fills in a form
const addressKey = ['addresses']
const lookup = { staleTime: Infinity, retry: 1 }

/** Towns in Poland that begin like this, the likeliest first. */
export const useTowns = (name: string) =>
  useQuery({
    queryKey: [...addressKey, 'towns', name],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/properties/towns', { params: { query: { name } } })
      return data
    },
    enabled: name !== '',
    placeholderData: keepPreviousData,
    ...lookup,
  })

/** Every street of a town. None in a village without street names. */
export const useStreets = (townId?: string) =>
  useQuery({
    queryKey: [...addressKey, 'streets', townId],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/properties/towns/{townId}/streets', { params: { path: { townId: townId! } } })
      return data
    },
    enabled: townId !== undefined,
    ...lookup,
  })

/** Every number on a street, or in a village without street names, with where each is. */
export const useHouseNumbers = (at?: { townId: string; streetId?: string }) =>
  useQuery({
    queryKey: [...addressKey, 'numbers', at],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.POST('/api/properties/house-numbers', { body: at! })
      return data as HouseNumber[]
    },
    enabled: at !== undefined,
    ...lookup,
  })

const useAssetChange = <T, Result = unknown>(change: (request: T) => Promise<Result>) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: change,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: assetsKey }),
  })
}

const estimate = (id: string) => investmentsApi.POST('/api/properties/{id}/estimate', { params: { path: { id } } })

/** Adds it and answers with its id. One without a value of its own is estimated right away. */
export const useAddProperty = () =>
  useAssetChange(async (body: NewProperty) => {
    const { data } = await investmentsApi.POST('/api/properties', { body })
    const id = data!.id!
    // It's saved already, so a register that doesn't answer is said on its own window, where it can be tried again
    if (body.value === undefined && body.place) await estimate(id).catch(() => undefined)
    return id
  })

export const useChangeProperty = (id: string) =>
  useAssetChange((body: PropertyChange) => investmentsApi.PUT('/api/properties/{id}', { params: { path: { id } }, body }))

export const useRemoveProperty = () =>
  useAssetChange((id: string) => investmentsApi.DELETE('/api/properties/{id}', { params: { path: { id } } }))

/** From flats sold nearby. From then on TrackOwn repeats it every month. */
export const useEstimateProperty = () => useAssetChange(estimate)

export const useAddPropertyValue = (id: string) =>
  useAssetChange((body: { date: string; value: number }) =>
    investmentsApi.POST('/api/properties/{id}/values', { params: { path: { id } }, body }),
  )

export const useRemovePropertyValue = (id: string) =>
  useAssetChange((date: string) => investmentsApi.DELETE('/api/properties/{id}/values/{date}', { params: { path: { id, date } } }))
