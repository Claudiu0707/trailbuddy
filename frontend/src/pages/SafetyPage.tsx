import { Box, Button, Card, CardContent, Chip, List, ListItemButton, ListItemText, Slider, Stack, TextField, ToggleButton, ToggleButtonGroup, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Circle, Polygon, Tooltip } from 'react-leaflet'
import { useSearchParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Hazard, LatLng, Place, Region, Wildlife } from '../api/types'
import { Empty, PageHeader, QueryView } from '../components/common'
import { useTrailOptions } from '../components/dialogs'
import { FitTo, HazardMarkers, MapView, PickPoint, TrailLines, WildlifeMarkers } from '../components/MapView'
import { HazardCard, WildlifeCard } from '../components/Reports'
import { TrailCard } from '../components/TrailCard'
import { WeatherCard } from '../components/WeatherCard'
import { useAction, useRegions, useWeather } from '../hooks'
import { WARNING_COLOR } from '../labels'
import { useSession } from '../session'

type Layer = 'hazards' | 'wildlife' | 'weather'
const START: LatLng = [45.42, 25.48]

function RegionWeatherShape({ region }: { region: Region }) {
  const weather = useWeather(region.id).data
  const color = weather && !weather.simulated ? WARNING_COLOR[weather.warningLevel] : '#6b756f'
  return (
    <Polygon positions={region.boundary} pathOptions={{ color, fillOpacity: 0.15, weight: 2 }}>
      <Tooltip>
        {region.name}{weather && `: ${Math.round(weather.temperature)}°C, ${weather.conditionSummary}, ${weather.simulated ? 'example data' : weather.warningLevel === 'NONE' ? 'no warning' : `${weather.warningLevel.toLowerCase()} warning`}`}
      </Tooltip>
    </Polygon>
  )
}

export default function SafetyPage() {
  const { me } = useSession()
  const [params] = useSearchParams()
  const initial: LatLng = params.has('lat') ? [Number(params.get('lat')), Number(params.get('lng'))] : START
  const [center, setCenter] = useState<LatLng>(initial)
  const [focus, setFocus] = useState<LatLng>(initial)
  const [shownRadius, setShownRadius] = useState(25)
  const [radiusKm, setRadius] = useState(25)
  const [layers, setLayers] = useState<Layer[]>(['hazards', 'wildlife'])
  const [selected, setSelected] = useState<number | null>(null)
  const [place, setPlace] = useState('')
  const regions = useRegions().data ?? []
  const trails = useTrailOptions().data?.items ?? []
  const trail = trails.find((t) => t.id === selected)
  const area = { lat: center[0], lng: center[1], radiusKm }
  const hazards = useQuery({ queryKey: ['hazards', area], placeholderData: keepPreviousData, queryFn: () => api.get<Hazard[]>('/safety/hazards', area) })
  const wildlife = useQuery({ queryKey: ['wildlife', area], placeholderData: keepPreviousData, queryFn: () => api.get<Wildlife[]>('/safety/wildlife', area) })
  const find = useAction((q: string) => api.get<Place[]>('/geocode', { q }), [])
  const show = (layer: Layer) => layers.includes(layer)

  return (
    <>
      <PageHeader title="Safety map" subtitle="Tap the map or drag the marker to see alerts around that point">
        <ToggleButtonGroup size="small" value={layers} onChange={(_, v: Layer[]) => setLayers(v)} aria-label="Layers">
          <ToggleButton value="hazards">Hazards</ToggleButton>
          <ToggleButton value="wildlife">Wildlife</ToggleButton>
          <ToggleButton value="weather">Weather</ToggleButton>
        </ToggleButtonGroup>
      </PageHeader>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: 'minmax(0, 1fr) 360px' }, gap: 2 }}>
        <Box sx={{ height: { xs: 380, md: 'calc(100vh - 170px)' }, position: { md: 'sticky' }, top: 80 }}>
          <MapView center={initial} zoom={10}>
            {show('weather') && regions.map((r) => <RegionWeatherShape key={r.id} region={r} />)}
            <Circle center={center} radius={shownRadius * 1000} interactive={false} pathOptions={{ color: '#1f4d3a', weight: 1.5, fillOpacity: 0.04, dashArray: '6 6' }} />
            <TrailLines trails={trails} selected={selected} onSelect={setSelected} />
            {show('hazards') && <HazardMarkers hazards={hazards.data ?? []} />}
            {show('wildlife') && <WildlifeMarkers reports={wildlife.data ?? []} />}
            <PickPoint value={center} onChange={setCenter} />
            <FitTo points={[focus]} />
          </MapView>
        </Box>
        <Stack spacing={2}>
          <Card><CardContent>
            <Typography variant="body2">Alert radius: {shownRadius} km</Typography>
            <Slider value={shownRadius} min={1} max={100} aria-label="Alert radius in km" onChange={(_, v) => setShownRadius(v as number)} onChangeCommitted={(_, v) => setRadius(v as number)} />
            {me && (
              <Stack direction="row" spacing={1} component="form" onSubmit={(e) => { e.preventDefault(); if (place.trim()) find.mutate(place) }}>
                <TextField label="Go to a place" value={place} onChange={(e) => setPlace(e.target.value)} />
                <Button type="submit" variant="outlined" loading={find.isPending}>Find</Button>
              </Stack>
            )}
            {find.data && (
              <List dense>
                {find.data.length === 0 && <Empty>Nothing found.</Empty>}
                {find.data.map((p, i) => (
                  <ListItemButton key={i} onClick={() => { setCenter([p.lat, p.lng]); setFocus([p.lat, p.lng]); find.reset() }}>
                    <ListItemText primary={p.name} secondary={p.kind.charAt(0) + p.kind.slice(1).toLowerCase()} />
                  </ListItemButton>
                ))}
              </List>
            )}
          </CardContent></Card>
          {trail && <TrailCard trail={trail} selected><Button size="small" onClick={() => setSelected(null)}>Close</Button></TrailCard>}
          {show('hazards') && (
            <QueryView query={hazards}>
              {(items) => <Stack spacing={1}><Stack direction="row" spacing={1}><Typography variant="h6" component="h2">Hazards</Typography><Chip size="small" label={items.length} /></Stack>
                {items.length === 0 && <Empty>No active hazards within {radiusKm} km.</Empty>}{items.map((h) => <HazardCard key={h.id} hazard={h} />)}</Stack>}
            </QueryView>
          )}
          {show('wildlife') && (
            <QueryView query={wildlife}>
              {(items) => <Stack spacing={1}><Stack direction="row" spacing={1}><Typography variant="h6" component="h2">Wildlife</Typography><Chip size="small" label={items.length} /></Stack>
                {items.length === 0 && <Empty>No recent sightings within {radiusKm} km.</Empty>}{items.map((r) => <WildlifeCard key={r.id} report={r} />)}</Stack>}
            </QueryView>
          )}
          {show('weather') && regions.map((r) => <WeatherCard key={r.id} regionId={r.id} title={r.name} />)}
        </Stack>
      </Box>
    </>
  )
}
