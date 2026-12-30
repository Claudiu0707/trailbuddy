import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from './api/client'
import type { AdventureSummary, Buddies, Hazard, Notifications, Region, Weather, Wildlife } from './api/types'
import { useSession } from './session'

/** Runs a change, refreshes the given query families and reports the outcome. */
export function useAction<V = void, T = unknown>(
  run: (variables: V) => Promise<T>,
  refresh: string[],
  options: { success?: string; onSuccess?: (result: T, variables: V) => void } = {},
) {
  const client = useQueryClient()
  const { notify } = useSession()
  return useMutation<T, Error, V>({
    mutationFn: run,
    onSuccess: (result, variables) => {
      if (options.success) notify(options.success)
      options.onSuccess?.(result, variables)
    },
    onError: (e) => notify(e.message, 'error'),
    // Also after a failure: a conflict means that what is on screen is out of date.
    onSettled: () => Promise.all(refresh.map((key) => client.invalidateQueries({ queryKey: [key] }))),
  })
}

export const useRegions = () =>
  useQuery({ queryKey: ['regions'], queryFn: () => api.get<Region[]>('/regions'), staleTime: 10 * 60_000 })

export const useWeather = (regionId: number | undefined) =>
  useQuery({
    queryKey: ['weather', regionId], enabled: regionId !== undefined, staleTime: 5 * 60_000,
    queryFn: () => api.get<Weather>(`/weather/regions/${regionId}`),
  })

export const useHazards = (trailId?: number) =>
  useQuery({ queryKey: ['hazards', { trailId }], queryFn: () => api.get<Hazard[]>('/safety/hazards', { trailId }) })

export const useWildlife = (trailId?: number) =>
  useQuery({ queryKey: ['wildlife', { trailId }], queryFn: () => api.get<Wildlife[]>('/safety/wildlife', { trailId }) })

export function useBuddies() {
  const { me } = useSession()
  const enabled = me?.accountStatus === 'ACTIVE' || me?.accountStatus === 'RESTRICTED'
  return useQuery({ queryKey: ['buddies'], enabled, queryFn: () => api.get<Buddies>('/buddies') })
}

export function useAdventures() {
  const { me } = useSession()
  const enabled = me?.accountStatus === 'ACTIVE' || me?.accountStatus === 'RESTRICTED'
  return useQuery({ queryKey: ['adventures'], enabled, queryFn: () => api.get<AdventureSummary[]>('/adventures') })
}

export function useNotifications(size = 20) {
  const { me } = useSession()
  return useQuery({
    queryKey: ['notifications', size], enabled: me !== null, refetchInterval: 60_000,
    queryFn: () => api.get<Notifications>('/notifications', { size }),
  })
}
