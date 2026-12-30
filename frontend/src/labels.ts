import type { ActivityLevel, AnimalType, Difficulty, HazardType, RiskLevel, Visibility, WarningLevel } from './api/types'

export const HAZARD: Record<HazardType, string> = {
  FALLEN_TREE: 'Fallen tree', DAMAGED_BRIDGE: 'Damaged bridge', FLOODED_PATH: 'Flooded path',
  AVALANCHE_RISK: 'Avalanche risk', LANDSLIDE: 'Landslide',
}
export const ANIMAL: Record<AnimalType, string> = { VIPER: 'Viper', BEAR: 'Bear', WOLF: 'Wolf', BOAR: 'Boar' }
export const ACTIVITY: Record<ActivityLevel, string> = {
  TRACKS: 'Tracks', SCAT: 'Droppings', BED: 'Bed or dug ground', SCRATCHES: 'Scratches', VISUAL: 'Seen', ATTACK: 'Attack',
}
export const DIFFICULTY: Record<Difficulty, string> = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard', EXPERT: 'Expert' }
export const VISIBILITY: Record<Visibility, string> = { PUBLIC: 'Everyone', FRIENDS: 'Trail buddies', PRIVATE: 'Only me' }
export const RISK: Record<RiskLevel, { label: string; color: 'success' | 'warning' | 'error' }> = {
  LOW: { label: 'Low risk', color: 'success' }, MODERATE: { label: 'Moderate risk', color: 'warning' },
  HIGH: { label: 'High risk', color: 'error' }, EXTREME: { label: 'Extreme risk', color: 'error' },
}
export const WARNING_COLOR: Record<WarningLevel, string> = {
  NONE: '#2e7d4f', YELLOW: '#8a6d00', ORANGE: '#b45309', RED: '#b3261e',
}
export const SALVAMONT = '0725 826 668'

export function entries<K extends string>(labels: Record<K, string>) {
  return Object.entries(labels) as [K, string][]
}

const dateTime = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
const date = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium' })
const weekday = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric' })
const relative = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })

export const formatDateTime = (iso: string) => dateTime.format(new Date(iso))
export const formatDate = (iso: string) => date.format(new Date(iso))
export const formatWeekday = (iso: string) => weekday.format(new Date(iso))

export function timeAgo(iso: string) {
  const seconds = (new Date(iso).getTime() - Date.now()) / 1000
  for (const [unit, size] of [['day', 86400], ['hour', 3600], ['minute', 60]] as const) {
    if (Math.abs(seconds) >= size) return relative.format(Math.round(seconds / size), unit)
  }
  return 'just now'
}
