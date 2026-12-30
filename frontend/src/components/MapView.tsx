import 'leaflet/dist/leaflet.css'
import L from 'leaflet'
import { useEffect, type ReactNode } from 'react'
import { CircleMarker, MapContainer, Marker, Polyline, Popup, TileLayer, Tooltip, useMap, useMapEvents } from 'react-leaflet'
import type { Hazard, LatLng, TrailSummary, Wildlife } from '../api/types'
import { ACTIVITY, ANIMAL, HAZARD } from '../labels'

const RISK_COLOR = { LOW: '#1f6b4a', MODERATE: '#b45309', HIGH: '#b3261e', EXTREME: '#7a0f0a' }
export const ROMANIA: LatLng = [45.5, 24.6]

function symbolIcon(symbol: string, color: string) {
  return L.divIcon({
    className: '', iconSize: [28, 28], iconAnchor: [14, 14],
    html: `<div style="width:28px;height:28px;border-radius:50%;background:${color};color:#fff;border:2px solid #fff;box-shadow:0 1px 4px rgba(0,0,0,.4);display:grid;place-items:center;font:700 15px system-ui">${symbol}</div>`,
  })
}
const HAZARD_ICON = symbolIcon('!', '#b45309')
const WILDLIFE_ICON = symbolIcon('●', '#6b4a1e')
const PIN_ICON = symbolIcon('+', '#1f4d3a')

export function MapView({ center = ROMANIA, zoom = 8, height = '100%', children }: { center?: LatLng; zoom?: number; height?: number | string; children?: ReactNode }) {
  return (
    // z-index 0 keeps Leaflet's own layers below dialogs and the app bar.
    <MapContainer center={center} zoom={zoom} style={{ height, width: '100%', zIndex: 0, borderRadius: 10 }}>
      <TileLayer url="https://tile.openstreetmap.org/{z}/{x}/{y}.png" maxZoom={19}
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' />
      {children}
    </MapContainer>
  )
}

/** Moves the map when the points change, not on every render. */
export function FitTo({ points }: { points: LatLng[] }) {
  const map = useMap()
  const key = JSON.stringify(points.length > 1 ? [points[0], points.at(-1), points.length] : points)
  useEffect(() => {
    if (points.length > 1) map.fitBounds(L.latLngBounds(points), { padding: [30, 30] })
    else if (points.length === 1) map.setView(points[0], Math.max(map.getZoom(), 11))
    // `key` stands in for `points`, whose identity changes on every render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map, key])
  return null
}

export function PickPoint({ value, onChange }: { value: LatLng | null; onChange: (point: LatLng) => void }) {
  useMapEvents({ click: (e) => onChange([e.latlng.lat, e.latlng.lng]) })
  return value && (
    <Marker position={value} icon={PIN_ICON} draggable
      eventHandlers={{ dragend: (e) => { const p = (e.target as L.Marker).getLatLng(); onChange([p.lat, p.lng]) } }} />
  )
}

export function TrailLines({ trails, selected, onSelect }: { trails: TrailSummary[]; selected?: number | null; onSelect?: (id: number) => void }) {
  return trails.map((t) => (
    <Polyline key={`${t.id}-${selected === t.id}`} positions={t.route}
      pathOptions={{ color: RISK_COLOR[t.risk.level], weight: selected === t.id ? 7 : 4, opacity: selected && selected !== t.id ? 0.5 : 0.9 }}
      eventHandlers={{ click: () => onSelect?.(t.id) }}>
      <Tooltip sticky>{t.name}</Tooltip>
    </Polyline>
  ))
}

export function HazardMarkers({ hazards }: { hazards: Hazard[] }) {
  return hazards.map((h) => (
    <Marker key={h.id} position={[h.lat, h.lng]} icon={HAZARD_ICON} opacity={0.5 + h.freshness / 2} alt={HAZARD[h.type]}>
      <Popup><strong>{HAZARD[h.type]}</strong><br />{h.description}</Popup>
    </Marker>
  ))
}

export function WildlifeMarkers({ reports }: { reports: Wildlife[] }) {
  return reports.map((r) => (
    <Marker key={r.id} position={[r.lat, r.lng]} icon={WILDLIFE_ICON} opacity={0.5 + r.freshness / 2} alt={ANIMAL[r.animal]}>
      <Popup><strong>{ANIMAL[r.animal]}: {ACTIVITY[r.activity].toLowerCase()}</strong><br />{r.description}</Popup>
    </Marker>
  ))
}

export function PointLabel({ at, label }: { at: LatLng; label: string }) {
  return (
    <CircleMarker center={at} radius={6} pathOptions={{ color: '#fff', weight: 2, fillColor: '#12352a', fillOpacity: 1 }}>
      <Tooltip>{label}</Tooltip>
    </CircleMarker>
  )
}
