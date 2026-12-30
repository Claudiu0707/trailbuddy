import MyLocation from '@mui/icons-material/MyLocation'
import { Autocomplete, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField, ToggleButton, ToggleButtonGroup, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { lazy, Suspense, useState, type FormEvent, type ReactNode } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api/client'
import type { ActivityLevel, AdventureDetail, AnimalType, HazardType, LatLng, Page, Post, TrailSummary, Visibility } from '../api/types'
import { useAction, useRegions } from '../hooks'
import { ACTIVITY, ANIMAL, entries, HAZARD, VISIBILITY } from '../labels'
import { useSession } from '../session'
import { ImageField } from './ImageField'

const LocationPicker = lazy(() => import('./LocationPicker'))

export const useTrailOptions = () =>
  useQuery({ queryKey: ['trails', 'options'], staleTime: 5 * 60_000, queryFn: () => api.get<Page<TrailSummary>>('/trails', { size: 100 }) })

export function TrailField({ value, onChange, label = 'Trail (optional)' }: { value: number | null; onChange: (trail: TrailSummary | null) => void; label?: string }) {
  const options = useTrailOptions().data?.items ?? []
  return (
    <Autocomplete options={options} value={options.find((t) => t.id === value) ?? null} onChange={(_, t) => onChange(t)}
      getOptionLabel={(t) => t.name} getOptionKey={(t) => t.id} groupBy={(t) => t.regionName}
      renderInput={(params) => <TextField {...params} label={label} />} />
  )
}

export function FormDialog({ title, submit, pending, onClose, onSubmit, children, disabled }: { title: string; submit: string; pending: boolean; disabled?: boolean; onClose: () => void; onSubmit: () => void; children: ReactNode }) {
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <form onSubmit={(e: FormEvent) => { e.preventDefault(); onSubmit() }}>
        <DialogTitle>{title}</DialogTitle>
        <DialogContent><Stack spacing={2} sx={{ pt: 1 }}>{children}</Stack></DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" loading={pending} disabled={disabled}>{submit}</Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

export function ReportDialog({ onClose, trail }: { onClose: () => void; trail?: { id: number; route: LatLng[] } }) {
  const { notify } = useSession()
  const [kind, setKind] = useState<'hazards' | 'wildlife'>('hazards')
  const [type, setType] = useState<HazardType>('FALLEN_TREE')
  const [animal, setAnimal] = useState<AnimalType>('BEAR')
  const [activity, setActivity] = useState<ActivityLevel>('TRACKS')
  const [description, setDescription] = useState('')
  const [photoUrl, setPhotoUrl] = useState<string | null>(null)
  const [point, setPoint] = useState<LatLng | null>(null)
  const send = useAction(() => api.post(`/safety/${kind}`, {
    ...(kind === 'hazards' ? { type } : { animal, activity }),
    lat: point![0], lng: point![1], trailId: trail?.id, description: description.trim() || null, photoUrl,
  }), ['hazards', 'wildlife', 'trails', 'trail', 'elevation'], { success: 'Report sent. Thank you for warning others.', onSuccess: onClose })
  const locate = () => navigator.geolocation.getCurrentPosition(
    (p) => setPoint([p.coords.latitude, p.coords.longitude]),
    () => notify('Your location is not available. Mark the spot on the map instead.', 'info'),
    { enableHighAccuracy: true, timeout: 10_000 })
  return (
    <FormDialog title="Report a hazard or wildlife" submit="Send report" pending={send.isPending} disabled={!point} onClose={onClose} onSubmit={() => send.mutate()}>
      <ToggleButtonGroup exclusive fullWidth size="small" value={kind} onChange={(_, v) => v && setKind(v)}>
        <ToggleButton value="hazards">Hazard</ToggleButton>
        <ToggleButton value="wildlife">Wildlife</ToggleButton>
      </ToggleButtonGroup>
      {kind === 'hazards' ? (
        <TextField select label="What is it?" value={type} onChange={(e) => setType(e.target.value as HazardType)}>
          {entries(HAZARD).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
        </TextField>
      ) : (
        <Stack direction="row" spacing={2}>
          <TextField select label="Animal" value={animal} onChange={(e) => setAnimal(e.target.value as AnimalType)}>
            {entries(ANIMAL).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
          </TextField>
          <TextField select label="What did you find?" value={activity} onChange={(e) => setActivity(e.target.value as ActivityLevel)}>
            {entries(ACTIVITY).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
          </TextField>
        </Stack>
      )}
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="body2">{point ? `Marked at ${point[0].toFixed(5)}, ${point[1].toFixed(5)}` : 'Tap the map where you saw it'}</Typography>
        <Button size="small" startIcon={<MyLocation />} onClick={locate}>I am here</Button>
      </Stack>
      <Suspense fallback={null}><LocationPicker value={point} onChange={setPoint} route={trail?.route} /></Suspense>
      <TextField label="Details (optional)" multiline minRows={2} value={description} onChange={(e) => setDescription(e.target.value)} slotProps={{ htmlInput: { maxLength: 1000 } }} />
      <ImageField value={photoUrl} onChange={setPhotoUrl} />
    </FormDialog>
  )
}

const parseTags = (text: string) => text.split(/[\s,]+/).filter(Boolean)

function VisibilityField({ value, onChange }: { value: Visibility; onChange: (v: Visibility) => void }) {
  return (
    <TextField select label="Who can see this" value={value} onChange={(e) => onChange(e.target.value as Visibility)}>
      {entries(VISIBILITY).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
    </TextField>
  )
}

export function FeedPostForm({ onDone }: { onDone?: () => void }) {
  const [body, setBody] = useState('')
  const [visibility, setVisibility] = useState<Visibility>('PUBLIC')
  const [tags, setTags] = useState('')
  const [trailId, setTrailId] = useState<number | null>(null)
  const [imageUrl, setImageUrl] = useState<string | null>(null)
  const [expanded, setExpanded] = useState(onDone !== undefined)
  const create = useAction(() => api.post<Post>('/posts/feed', { body, visibility, trailId, imageUrl, tags: parseTags(tags) }), ['feed'], {
    success: 'Posted', onSuccess: () => { setBody(''); setTags(''); setTrailId(null); setImageUrl(null); setExpanded(false); onDone?.() },
  })
  return (
    <Stack component="form" spacing={1.5} onSubmit={(e) => { e.preventDefault(); if (body.trim()) create.mutate() }}>
      <TextField label="How was the trail?" multiline minRows={expanded ? 3 : 1} value={body} onFocus={() => setExpanded(true)} onChange={(e) => setBody(e.target.value)} slotProps={{ htmlInput: { maxLength: 4000 } }} />
      {expanded && <>
        <TrailField value={trailId} onChange={(t) => setTrailId(t?.id ?? null)} />
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
          <TextField label="Tags" placeholder="bucegi winter" value={tags} onChange={(e) => setTags(e.target.value)} />
          <VisibilityField value={visibility} onChange={setVisibility} />
        </Stack>
        <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
          <ImageField value={imageUrl} onChange={setImageUrl} />
          <Button type="submit" variant="contained" disabled={!body.trim()} loading={create.isPending}>Post</Button>
        </Stack>
      </>}
    </Stack>
  )
}

export function FeedPostDialog({ onClose }: { onClose: () => void }) {
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>New post</DialogTitle>
      <DialogContent><Stack sx={{ pt: 1 }}><FeedPostForm onDone={onClose} /></Stack></DialogContent>
    </Dialog>
  )
}

export function BlogDialog({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate()
  const [form, setForm] = useState({ title: '', summary: '', content: '', tags: '' })
  const [visibility, setVisibility] = useState<Visibility>('PUBLIC')
  const [coverImageUrl, setCover] = useState<string | null>(null)
  const set = (key: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [key]: e.target.value })
  const create = useAction(() => api.post<Post>('/posts/blog', { ...form, tags: parseTags(form.tags), visibility, coverImageUrl }), ['feed'], {
    success: 'Blog post published', onSuccess: (post) => { onClose(); navigate(`/posts/${post.id}`) },
  })
  return (
    <FormDialog title="Write a blog post" submit="Publish" pending={create.isPending} onClose={onClose} onSubmit={() => create.mutate()}>
      <TextField required label="Title" value={form.title} onChange={set('title')} slotProps={{ htmlInput: { maxLength: 200 } }} />
      <TextField label="Summary" value={form.summary} onChange={set('summary')} slotProps={{ htmlInput: { maxLength: 400 } }} />
      <TextField required label="Text" multiline minRows={8} value={form.content} onChange={set('content')} helperText="Leave an empty line between paragraphs. Start a line with # for a heading or - for a list." slotProps={{ htmlInput: { maxLength: 50000 } }} />
      <TextField label="Tags" value={form.tags} onChange={set('tags')} />
      <VisibilityField value={visibility} onChange={setVisibility} />
      <ImageField value={coverImageUrl} onChange={setCover} label="Add cover photo" />
    </FormDialog>
  )
}

const STARTER_ITEMS = [
  ['Safety', 'First aid kit'], ['Safety', 'Headlamp'], ['Safety', 'Whistle and foil blanket'], ['Navigation', 'Offline map and power bank'],
  ['Clothing', 'Rain jackets'], ['Food', 'Water (2 l each)'], ['Food', 'Lunch and snacks'],
].map(([category, name]) => ({ category, name, quantity: 1 }))

export function AdventureDialog({ onClose, trail }: { onClose: () => void; trail?: TrailSummary }) {
  const navigate = useNavigate()
  const regions = useRegions().data ?? []
  const [title, setTitle] = useState(trail ? trail.name.slice(0, 160) : '')
  const [description, setDescription] = useState('')
  const [trailId, setTrailId] = useState<number | null>(trail?.id ?? null)
  const [regionId, setRegionId] = useState<number | ''>(trail?.regionId ?? '')
  const [start, setStart] = useState('')
  const [starter, setStarter] = useState(true)
  const create = useAction(() => api.post<AdventureDetail>('/adventures', {
    title, description: description || null, trailId, regionId: regionId || null, startAt: new Date(start).toISOString(), items: starter ? STARTER_ITEMS : [],
  }), ['adventures'], { success: 'Adventure created. Now invite your buddies.', onSuccess: (a) => { onClose(); navigate(`/adventures/${a.summary.id}`) } })
  return (
    <FormDialog title="Plan an adventure" submit="Create" pending={create.isPending} disabled={!start || !regionId} onClose={onClose} onSubmit={() => create.mutate()}>
      <TextField required label="Title" value={title} onChange={(e) => setTitle(e.target.value)} slotProps={{ htmlInput: { maxLength: 160 } }} />
      <TrailField value={trailId} onChange={(t) => { setTrailId(t?.id ?? null); if (t) { setRegionId(t.regionId); if (!title) setTitle(t.name.slice(0, 160)) } }} />
      <TextField select required label="Region" value={regionId} disabled={trailId !== null} onChange={(e) => setRegionId(Number(e.target.value))}>
        {regions.map((r) => <MenuItem key={r.id} value={r.id}>{r.name}</MenuItem>)}
      </TextField>
      <TextField required type="datetime-local" label="Start" value={start} onChange={(e) => setStart(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
      <TextField label="Description" multiline minRows={2} value={description} onChange={(e) => setDescription(e.target.value)} slotProps={{ htmlInput: { maxLength: 2000 } }} />
      <TextField select label="Packing list" value={starter ? 'starter' : 'empty'} onChange={(e) => setStarter(e.target.value === 'starter')}>
        <MenuItem value="starter">Start with the essentials</MenuItem>
        <MenuItem value="empty">Start empty</MenuItem>
      </TextField>
    </FormDialog>
  )
}
