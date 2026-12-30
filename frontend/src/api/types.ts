// Mirrors the backend DTOs. Coordinates are [latitude, longitude]; timestamps are ISO strings.
export type Role = 'REGULAR' | 'MODERATOR' | 'ADMINISTRATOR'
export type AccountStatus = 'ACTIVE' | 'RESTRICTED' | 'TEMP_BANNED' | 'BANNED'
export type Visibility = 'PUBLIC' | 'FRIENDS' | 'PRIVATE'
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD' | 'EXPERT'
export type TrailStatus = 'OPEN' | 'WARNING' | 'CLOSED'
export type RiskLevel = 'LOW' | 'MODERATE' | 'HIGH' | 'EXTREME'
export type WarningLevel = 'NONE' | 'YELLOW' | 'ORANGE' | 'RED'
export type HazardType = 'FALLEN_TREE' | 'DAMAGED_BRIDGE' | 'FLOODED_PATH' | 'AVALANCHE_RISK' | 'LANDSLIDE'
export type AnimalType = 'VIPER' | 'BEAR' | 'WOLF' | 'BOAR'
export type ActivityLevel = 'TRACKS' | 'SCAT' | 'BED' | 'SCRATCHES' | 'VISUAL' | 'ATTACK'
export type ParticipationStatus = 'PENDING' | 'ACCEPTED' | 'DENIED'
export type LatLng = [number, number]

export interface Page<T> { items: T[]; page: number; size: number; total: number; hasMore: boolean }

export interface UserSummary { id: number; username: string; displayName: string; avatarUrl: string | null }
export interface Me extends UserSummary {
  email: string; bio: string | null; homeLocation: string | null; role: Role; accountStatus: AccountStatus
  restrictionUntil: string | null; banUntil: string | null; banReason: string | null; createdAt: string
}
export interface AuthResponse { token: string; expiresAt: string; user: Me }
export type Relation = 'SELF' | 'NONE' | 'BUDDIES' | 'REQUEST_SENT' | 'REQUEST_RECEIVED'
export interface Profile {
  user: UserSummary; bio: string | null; homeLocation: string | null; memberSince: string
  relation: Relation; requestId: number | null; role: Role | null; accountStatus: AccountStatus | null
}
export interface BuddyRequest { id: number; user: UserSummary; createdAt: string }
export interface Buddies { buddies: UserSummary[]; incoming: BuddyRequest[]; outgoing: BuddyRequest[]; blocked: UserSummary[] }
export interface Notification {
  id: number; type: string; message: string; actor: UserSummary | null
  referenceType: string | null; referenceId: number | null; read: boolean; createdAt: string
}
export interface Notifications { unread: number; page: Page<Notification> }

export interface Region { id: number; name: string; description: string | null; boundary: LatLng[] }
export interface Risk { level: RiskLevel; score: number; reasons: string[] }
export interface TrailSummary {
  id: number; regionId: number; regionName: string; name: string; difficulty: Difficulty; marking: string | null
  status: TrailStatus; lengthKm: number; elevationGainM: number | null; maxAltitudeM: number | null
  averageRating: number | null; reviewCount: number; coverUrl: string | null; hazardCount: number
  wildlifeCount: number; risk: Risk; route: LatLng[]
}
export interface Waypoint { name: string; lat: number; lng: number; elevationM: number | null }
export interface TrailDetail {
  summary: TrailSummary; description: string | null; waypoints: Waypoint[]; route: LatLng[]; fromOpenStreetMap: boolean
}
export interface Elevation {
  source: 'MEASURED' | 'WAYPOINTS' | 'SIMULATED'
  points: { distanceKm: number; elevationM: number }[]
  markers: { kind: 'WAYPOINT' | 'HAZARD'; label: string; distanceKm: number; reportId: number | null }[]
}
export interface Review { id: number; author: UserSummary; rating: number; body: string | null; createdAt: string }
export interface Comment { id: number; author: UserSummary; body: string; createdAt: string }
export interface Media { id: number; author: UserSummary; url: string; caption: string | null; createdAt: string }
export interface Forecast {
  date: string; minTemp: number; maxTemp: number; maxWindKmh: number; precipProb: number; summary: string
  warningLevel: WarningLevel
}
export interface Weather {
  regionId: number; regionName: string; temperature: number; windSpeed: number; precipProb: number
  conditionSummary: string; warningLevel: WarningLevel; warningMessage: string | null; forecast: Forecast[]
  simulated: boolean; stale: boolean; lastUpdated: string
}
export interface Place { kind: string; name: string; lat: number; lng: number; trailId: number | null }

interface Report {
  id: number; lat: number; lng: number; trailId: number | null; trailName: string | null; description: string | null
  photoUrl: string | null; reporter: UserSummary; confirmationsCount: number; lastConfirmedAt: string
  freshness: number; createdAt: string
}
export interface Hazard extends Report { type: HazardType; bumpCount: number; notSeenCount: number; resolved: boolean }
export interface Wildlife extends Report { animal: AnimalType; activity: ActivityLevel }

export interface Post {
  id: number; type: 'FEED' | 'BLOG'; author: UserSummary; visibility: Visibility; createdAt: string
  body: string | null; imageUrl: string | null; trailId: number | null; trailName: string | null
  title: string | null; summary: string | null; content: string | null
  tags: string[]; likeCount: number; commentCount: number; likedByMe: boolean
}

export interface AdventureSummary {
  id: number; title: string; regionId: number; regionName: string; trailId: number | null; trailName: string | null
  creator: UserSummary; startAt: string; status: 'UPCOMING' | 'ARCHIVED'; myStatus: ParticipationStatus
  participationId: number; participantCount: number; itemCount: number; checkedCount: number
}
export interface Item {
  id: number; category: string; name: string; quantity: number; claimedBy: UserSummary | null
  lockedBy: UserSummary | null; lockExpiresAt: string | null; checked: boolean; checkedBy: UserSummary | null
}
export interface AdventureDetail {
  summary: AdventureSummary; description: string | null; notes: string | null; notesVersion: number | null
  repeatedFromId: number | null; participants: { id: number; user: UserSummary; status: ParticipationStatus }[]
  items: Item[]
}

export interface Guide { slug: string; category: string; title: string; summary: string; steps: string[] }

export interface ModerationAction {
  id: number; type: 'REMOVE_POST' | 'RESTRICT' | 'TEMP_BAN' | 'PERM_BAN'; target: UserSummary
  moderator: UserSummary | null; postId: number | null; reason: string; createdAt: string; expiresAt: string | null
  revokedAt: string | null
  appeal: {
    id: number; status: 'PENDING' | 'UPHELD' | 'OVERTURNED'; message: string; resolutionNote: string | null
    createdAt: string; resolvedAt: string | null
  } | null
}
export interface ModerationConfig { maxRestrictionDays: number; maxBanDays: number }
export interface Health {
  databaseUp: boolean; postgisVersion: string | null; integrations: Record<string, string>
  counts: Record<string, number>; jobs: { name: string; finishedAt: string; ok: boolean; detail: string }[]
}
