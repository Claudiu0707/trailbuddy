import WarningAmber from '@mui/icons-material/WarningAmber'
import { Alert, AlertTitle, Box, Button, Card, CardContent, Chip, ImageList, ImageListItem, ImageListItemBar, Link, MenuItem, Rating, Stack, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { Link as RouterLink, useParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Elevation, Media, Page, Review, TrailDetail, TrailStatus } from '../api/types'
import { DifficultyChip, Empty, QueryView, UserAvatar, UserLink } from '../components/common'
import { AdventureDialog, ReportDialog } from '../components/dialogs'
import { ElevationChart } from '../components/ElevationChart'
import { FitTo, HazardMarkers, MapView, PointLabel, TrailLines, WildlifeMarkers } from '../components/MapView'
import { Comments } from '../components/PostCard'
import { HazardCard, WildlifeCard } from '../components/Reports'
import { WeatherCard } from '../components/WeatherCard'
import { useAction, useHazards, useWildlife } from '../hooks'
import { RISK, timeAgo } from '../labels'
import { useSession } from '../session'

function Metric({ label, value }: { label: string; value: string }) {
  return <Box><Typography variant="body2" color="text.secondary">{label}</Typography><Typography sx={{ fontWeight: 700, fontSize: '1.25rem' }}>{value}</Typography></Box>
}

function Section({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <Card component="section"><CardContent>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}><Typography variant="h5" component="h2">{title}</Typography>{action}</Stack>
      {children}
    </CardContent></Card>
  )
}

function Photos({ id }: { id: number }) {
  const { me, canWrite, isModerator } = useSession()
  const query = useQuery({ queryKey: ['media', id], queryFn: () => api.get<Page<Media>>(`/trails/${id}/media`, { size: 50 }) })
  const upload = useAction((file: File) => { const form = new FormData(); form.append('file', file); return api.post(`/trails/${id}/media`, form) }, ['media', 'trails', 'trail'], { success: 'Photo added' })
  const remove = useAction((media: number) => api.delete(`/trails/${id}/media/${media}`), ['media', 'trails', 'trail'])
  return (
    <Section title="Photos" action={canWrite && (
      <Button component="label" size="small" loading={upload.isPending}>Add photo
        <input hidden type="file" accept="image/jpeg,image/png,image/webp" onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = '' }} />
      </Button>
    )}>
      <QueryView query={query}>
        {(page) => page.items.length === 0 ? <Empty>No photos yet.</Empty> : (
          <ImageList cols={3} rowHeight={160} gap={8}>
            {page.items.map((m) => (
              <ImageListItem key={m.id}>
                <img src={m.url} alt={m.caption ?? `Photo by ${m.author.displayName}`} loading="lazy" />
                <ImageListItemBar title={m.author.displayName} actionIcon={me && (me.id === m.author.id || isModerator)
                  ? <Button size="small" sx={{ color: '#fff' }} onClick={() => remove.mutate(m.id)}>Delete</Button> : undefined} />
              </ImageListItem>
            ))}
          </ImageList>
        )}
      </QueryView>
    </Section>
  )
}

function Reviews({ id }: { id: number }) {
  const { me, canWrite, isModerator } = useSession()
  const [rating, setRating] = useState<number | null>(null)
  const [body, setBody] = useState('')
  const refresh = ['reviews', 'trail', 'trails']
  const query = useQuery({ queryKey: ['reviews', id], queryFn: () => api.get<Page<Review>>(`/trails/${id}/reviews`, { size: 50 }) })
  const send = useAction(() => api.post(`/trails/${id}/reviews`, { rating, body: body.trim() || null }), refresh, { success: 'Review saved', onSuccess: () => { setRating(null); setBody('') } })
  const remove = useAction((review: number) => api.delete(`/trails/${id}/reviews/${review}`), refresh)
  return (
    <Section title="Reviews">
      <QueryView query={query}>
        {(page) => <>
          {page.items.length === 0 && <Empty>No reviews yet.</Empty>}
          {page.items.map((r) => (
            <Stack key={r.id} direction="row" spacing={1.5} sx={{ mb: 2 }}>
              <UserAvatar user={r.author} size={34} />
              <Box sx={{ flex: 1, minWidth: 0 }}>
                <Typography variant="body2"><UserLink user={r.author} /> <Box component="span" sx={{ color: 'text.secondary' }}>{timeAgo(r.createdAt)}</Box></Typography>
                <Rating value={r.rating} readOnly size="small" />
                {r.body && <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{r.body}</Typography>}
              </Box>
              {me && (me.id === r.author.id || isModerator) && <Button size="small" color="inherit" onClick={() => remove.mutate(r.id)}>Delete</Button>}
            </Stack>
          ))}
          {canWrite && (
            <Stack spacing={1} component="form" onSubmit={(e) => { e.preventDefault(); if (rating) send.mutate() }}>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <Typography>{page.items.some((r) => r.author.id === me?.id) ? 'Replace your review' : 'Your rating'}</Typography>
                <Rating value={rating} onChange={(_, v) => setRating(v)} />
              </Stack>
              <TextField label="What should others know?" multiline minRows={2} value={body} onChange={(e) => setBody(e.target.value)} slotProps={{ htmlInput: { maxLength: 2000 } }} />
              <Button type="submit" variant="contained" disabled={!rating} loading={send.isPending} sx={{ alignSelf: 'flex-start' }}>Save review</Button>
            </Stack>
          )}
        </>}
      </QueryView>
    </Section>
  )
}

function Trail({ trail }: { trail: TrailDetail }) {
  const s = trail.summary
  const { canWrite, isModerator } = useSession()
  const [dialog, setDialog] = useState<'report' | 'plan' | null>(null)
  const hazards = useHazards(s.id)
  const wildlife = useWildlife(s.id)
  const elevation = useQuery({ queryKey: ['elevation', s.id], queryFn: () => api.get<Elevation>(`/trails/${s.id}/elevation`) })
  const setStatus = useAction((status: TrailStatus) => api.patch(`/trails/${s.id}`, { status }), ['trail', 'trails'], { success: 'Trail status updated' })
  const severity = s.risk.level === 'LOW' ? 'success' : s.risk.level === 'MODERATE' ? 'warning' : 'error'
  return (
    <Stack spacing={2}>
      <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 2, justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <Box sx={{ flex: '1 1 400px' }}>
          <Typography variant="h4" component="h1">{s.name}</Typography>
          <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 1, mt: 1, alignItems: 'center' }}>
            <Typography color="text.secondary">{s.regionName}</Typography>
            <DifficultyChip difficulty={s.difficulty} />
            {s.marking && <Chip size="small" variant="outlined" label={`Marked ${s.marking}`} />}
            {s.averageRating !== null && <><Rating value={s.averageRating} precision={0.5} readOnly size="small" /><Typography variant="body2">({s.reviewCount})</Typography></>}
          </Stack>
        </Box>
        <Stack direction="row" spacing={1}>
          {isModerator && (
            <TextField select label="Status" value={s.status} sx={{ width: 130 }} onChange={(e) => setStatus.mutate(e.target.value as TrailStatus)}>
              <MenuItem value="OPEN">Open</MenuItem><MenuItem value="WARNING">Warning</MenuItem><MenuItem value="CLOSED">Closed</MenuItem>
            </TextField>
          )}
          {canWrite && <><Button variant="contained" onClick={() => setDialog('plan')}>Plan a trip</Button>
            <Button color="warning" variant="outlined" startIcon={<WarningAmber />} onClick={() => setDialog('report')}>Report</Button></>}
        </Stack>
      </Stack>
      <Alert severity={severity}>
        <AlertTitle>{RISK[s.risk.level].label} right now</AlertTitle>
        {s.risk.reasons.length === 0 ? 'No active warnings or reports.' : s.risk.reasons.join('. ') + '.'} This is an estimate from reports and forecasts. Always judge the conditions yourself.
      </Alert>
      <Card><CardContent sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(120px, 1fr))', gap: 2, '&:last-child': { pb: 2 } }}>
        <Metric label="Length" value={`${s.lengthKm.toFixed(1)} km`} />
        <Metric label="Climb" value={s.elevationGainM === null ? 'Unknown' : `${s.elevationGainM} m`} />
        <Metric label="Highest point" value={s.maxAltitudeM === null ? 'Unknown' : `${s.maxAltitudeM} m`} />
        <Metric label="Hazards" value={String(s.hazardCount)} />
        <Metric label="Wildlife reports" value={String(s.wildlifeCount)} />
      </CardContent></Card>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'minmax(0, 1fr) 380px' }, gap: 2, alignItems: 'start' }}>
        <Stack spacing={2}>
          {trail.description && <Typography>{trail.description}</Typography>}
          <Box sx={{ height: 380 }}>
            <MapView>
              <TrailLines trails={[{ ...s, route: trail.route }]} />
              {trail.waypoints.map((w, i) => <PointLabel key={i} at={[w.lat, w.lng]} label={w.elevationM === null ? w.name : `${w.name}, ${Math.round(w.elevationM)} m`} />)}
              <HazardMarkers hazards={hazards.data ?? []} />
              <WildlifeMarkers reports={wildlife.data ?? []} />
              <FitTo points={trail.route} />
            </MapView>
          </Box>
          <Section title="Elevation"><QueryView query={elevation}>{(data) => <ElevationChart data={data} />}</QueryView></Section>
          <Photos id={s.id} />
          <Reviews id={s.id} />
          <Section title="Questions and comments"><Comments url={`/trails/${s.id}/comments`} deleteUrl={(c) => `/trails/${s.id}/comments/${c}`} refresh={[]} /></Section>
        </Stack>
        <Stack spacing={2}>
          <WeatherCard regionId={s.regionId} title="Summit forecast" forecast />
          <Section title="Live route reports">
            <Stack spacing={1}>
              {hazards.data?.map((h) => <HazardCard key={h.id} hazard={h} />)}
              {wildlife.data?.map((r) => <WildlifeCard key={r.id} report={r} />)}
              {hazards.data?.length === 0 && wildlife.data?.length === 0 && <Empty>No reports on or near this route.</Empty>}
            </Stack>
          </Section>
          {trail.fromOpenStreetMap && <Typography variant="caption" color="text.secondary">Route data © <Link href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">OpenStreetMap contributors</Link></Typography>}
        </Stack>
      </Box>
      <Link component={RouterLink} to="/trails">Back to all trails</Link>
      {dialog === 'report' && <ReportDialog trail={{ id: s.id, route: trail.route }} onClose={() => setDialog(null)} />}
      {dialog === 'plan' && <AdventureDialog trail={s} onClose={() => setDialog(null)} />}
    </Stack>
  )
}

export default function TrailPage() {
  const { id } = useParams()
  const query = useQuery({ queryKey: ['trail', id], queryFn: () => api.get<TrailDetail>(`/trails/${id}`) })
  return <QueryView query={query}>{(trail) => <Trail key={trail.summary.id} trail={trail} />}</QueryView>
}
