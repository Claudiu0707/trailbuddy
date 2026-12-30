import Lock from '@mui/icons-material/Lock'
import { Alert, Box, Button, Card, CardContent, Checkbox, Chip, FormControlLabel, Link, Stack, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link as RouterLink, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api/client'
import type { AdventureDetail, Item } from '../api/types'
import { countdown, InviteCard, PackingBar } from '../components/AdventureBits'
import { Empty, PageHeader, QueryView, UserRow } from '../components/common'
import { FormDialog } from '../components/dialogs'
import { WildlifeCard } from '../components/Reports'
import { WeatherCard } from '../components/WeatherCard'
import { useAction, useWildlife } from '../hooks'
import { formatDateTime } from '../labels'
import { useSession } from '../session'

const REFRESH = ['adventure', 'adventures']
const HEARTBEAT_MS = 45_000

/** Opens only once the lock is held, keeps it alive while open, and gives it back on close. */
function ItemDialog({ item, onClose }: { item: Item; onClose: () => void }) {
  const [form, setForm] = useState({ category: item.category, name: item.name, quantity: item.quantity })
  const { notify } = useSession()
  useEffect(() => {
    const timer = setInterval(() => {
      api.post(`/adventures/items/${item.id}/heartbeat`).catch((e: Error) => { notify(e.message, 'error'); onClose() })
    }, HEARTBEAT_MS)
    return () => clearInterval(timer)
  }, [item.id, notify, onClose])
  const save = useAction(() => api.patch(`/adventures/items/${item.id}`, form), REFRESH, { onSuccess: onClose })
  const cancel = useAction(() => api.post(`/adventures/items/${item.id}/unlock`), REFRESH)
  return (
    <FormDialog title="Edit item" submit="Save" pending={save.isPending} onClose={() => { cancel.mutate(); onClose() }} onSubmit={() => save.mutate()}>
      <TextField required label="Item" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} slotProps={{ htmlInput: { maxLength: 120 } }} />
      <TextField required label="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} slotProps={{ htmlInput: { maxLength: 60 } }} />
      <TextField required type="number" label="Quantity" value={form.quantity} onChange={(e) => setForm({ ...form, quantity: Number(e.target.value) })} slotProps={{ htmlInput: { min: 1, max: 999 } }} />
    </FormDialog>
  )
}

function ItemRow({ item, creatorId, editable, onEdit }: { item: Item; creatorId: number; editable: boolean; onEdit: (item: Item) => void }) {
  const { me } = useSession()
  const act = useAction((action: string) => api.post(`/adventures/items/${item.id}/${action}`), REFRESH)
  const lock = useAction(() => api.post<Item>(`/adventures/items/${item.id}/lock`), REFRESH, { onSuccess: onEdit })
  const remove = useAction(() => api.delete(`/adventures/items/${item.id}`), REFRESH)
  const lockedByOther = item.lockedBy !== null && item.lockedBy.id !== me?.id
  const claimedByOther = item.claimedBy !== null && item.claimedBy.id !== me?.id
  const mayTick = !claimedByOther || creatorId === me?.id
  const busy = act.isPending || lock.isPending || remove.isPending || lockedByOther || !editable
  return (
    <Stack direction="row" sx={{ alignItems: 'center', flexWrap: 'wrap', borderTop: 1, borderColor: 'divider', py: 0.5 }}>
      <Checkbox checked={item.checked} disabled={busy || !mayTick} onChange={() => act.mutate(item.checked ? 'uncheck' : 'check')} slotProps={{ input: { 'aria-label': `${item.name} packed` } }} />
      <Box sx={{ flex: '1 1 160px', minWidth: 0 }}>
        <Typography sx={{ textDecoration: item.checked ? 'line-through' : undefined, overflowWrap: 'anywhere' }}>{item.name}{item.quantity > 1 && ` × ${item.quantity}`}</Typography>
        {lockedByOther
          ? <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}><Lock sx={{ fontSize: 14 }} color="warning" /><Typography variant="body2" color="text.secondary">{item.lockedBy!.displayName} is editing</Typography></Stack>
          : item.claimedBy && <Typography variant="body2" color="text.secondary">{claimedByOther ? `${item.claimedBy.displayName} is bringing this` : 'You are bringing this'}</Typography>}
      </Box>
      {editable && <>
        {item.claimedBy === null && <Button size="small" disabled={busy} onClick={() => act.mutate('claim')}>I'll bring it</Button>}
        {item.claimedBy !== null && mayTick && <Button size="small" disabled={busy} onClick={() => act.mutate('unclaim')}>Release</Button>}
        <Button size="small" disabled={busy} onClick={() => lock.mutate()}>Edit</Button>
        <Button size="small" color="error" disabled={busy} onClick={() => remove.mutate()}>Delete</Button>
      </>}
    </Stack>
  )
}

function Backpack({ adventure, editable }: { adventure: AdventureDetail; editable: boolean }) {
  const { items, summary } = adventure
  const [editing, setEditing] = useState<Item | null>(null)
  const [closeEditor] = useState(() => () => setEditing(null))
  const [name, setName] = useState('')
  const [category, setCategory] = useState('Gear')
  const add = useAction(() => api.post(`/adventures/${summary.id}/items`, { name, category, quantity: 1 }), REFRESH, { onSuccess: () => setName('') })
  const categories = [...new Set(items.map((i) => i.category))]
  return (
    <Card component="section"><CardContent>
      <Typography variant="h5" component="h2" gutterBottom>Shared backpack</Typography>
      <PackingBar checked={summary.checkedCount} total={summary.itemCount} />
      {categories.map((c) => (
        <Box key={c} sx={{ mt: 2 }}>
          <Typography variant="h6" component="h3">{c}</Typography>
          {items.filter((i) => i.category === c).map((i) => <ItemRow key={i.id} item={i} creatorId={summary.creator.id} editable={editable} onEdit={setEditing} />)}
        </Box>
      ))}
      {editable && (
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} component="form" sx={{ mt: 2 }} onSubmit={(e) => { e.preventDefault(); if (name.trim() && category.trim()) add.mutate() }}>
          <TextField label="Add an item" value={name} onChange={(e) => setName(e.target.value)} slotProps={{ htmlInput: { maxLength: 120 } }} />
          <TextField label="Category" value={category} onChange={(e) => setCategory(e.target.value)} sx={{ maxWidth: { sm: 180 } }} slotProps={{ htmlInput: { maxLength: 60 } }} />
          <Button type="submit" variant="contained" disabled={!name.trim()} loading={add.isPending}>Add</Button>
        </Stack>
      )}
      {editing && <ItemDialog item={editing} onClose={closeEditor} />}
    </CardContent></Card>
  )
}

function Notes({ adventure, editable }: { adventure: AdventureDetail; editable: boolean }) {
  // The version is fixed when editing starts, so the server can tell if someone else saved in between.
  const [draft, setDraft] = useState<{ text: string; version: number } | null>(null)
  const save = useAction(() => api.patch(`/adventures/${adventure.summary.id}/notes`, { notes: draft!.text, version: draft!.version }), REFRESH, { success: 'Notes saved', onSuccess: () => setDraft(null) })
  const changed = draft !== null && draft.version !== adventure.notesVersion
  return (
    <Card component="section"><CardContent>
      <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
        <Typography variant="h5" component="h2">Trip notes</Typography>
        {editable && !draft && <Button size="small" onClick={() => setDraft({ text: adventure.notes ?? '', version: adventure.notesVersion ?? 0 })}>Edit</Button>}
      </Stack>
      {draft ? (
        <Stack spacing={1} sx={{ mt: 1 }}>
          {changed && <Alert severity="warning">Someone else saved these notes while you were writing. Their version: “{adventure.notes}”. Copy what you need, then discard and edit again.</Alert>}
          <TextField multiline minRows={5} label="Notes" value={draft.text} onChange={(e) => setDraft({ ...draft, text: e.target.value })} slotProps={{ htmlInput: { maxLength: 20000 } }} />
          <Stack direction="row" spacing={1}><Button variant="contained" disabled={changed} loading={save.isPending} onClick={() => save.mutate()}>Save</Button><Button onClick={() => setDraft(null)}>Discard</Button></Stack>
        </Stack>
      ) : adventure.notes ? <Typography sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere', mt: 1 }}>{adventure.notes}</Typography> : <Empty>Meeting point, transport, plan B: write it here.</Empty>}
    </CardContent></Card>
  )
}

function RepeatDialog({ id, onClose }: { id: number; onClose: () => void }) {
  const navigate = useNavigate()
  const [start, setStart] = useState('')
  const [invite, setInvite] = useState(true)
  const repeat = useAction(() => api.post<AdventureDetail>(`/adventures/${id}/repeat`, { startAt: new Date(start).toISOString(), inviteParticipants: invite }), REFRESH, { success: 'New adventure created', onSuccess: (a) => { onClose(); navigate(`/adventures/${a.summary.id}`) } })
  return (
    <FormDialog title="Repeat this adventure" submit="Create" disabled={!start} pending={repeat.isPending} onClose={onClose} onSubmit={() => repeat.mutate()}>
      <Typography>The plan, notes and packing list are copied. Nothing is claimed or packed yet.</Typography>
      <TextField required type="datetime-local" label="New start" value={start} onChange={(e) => setStart(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
      <FormControlLabel control={<Checkbox checked={invite} onChange={(e) => setInvite(e.target.checked)} />} label="Invite the same people" />
    </FormDialog>
  )
}

function Adventure({ adventure }: { adventure: AdventureDetail }) {
  const s = adventure.summary
  const { canWrite } = useSession()
  const navigate = useNavigate()
  const [repeating, setRepeating] = useState(false)
  const [username, setUsername] = useState('')
  const wildlife = useWildlife(s.trailId ?? undefined).data ?? []
  const invite = useAction(() => api.post(`/adventures/${s.id}/invites`, { username: username.trim() }), REFRESH, { success: 'Invitation sent', onSuccess: () => setUsername('') })
  const leave = useAction(() => api.post(`/adventures/${s.id}/leave`), ['adventures'], { success: 'You left the adventure', onSuccess: () => navigate('/adventures') })
  const member = s.myStatus === 'ACCEPTED'
  const editable = member && canWrite && s.status === 'UPCOMING'
  const alone = s.participantCount === 1
  const daysLeft = (new Date(s.startAt).getTime() - Date.now()) / 86_400_000
  return (
    <>
      <PageHeader title={s.title} subtitle={`${s.regionName}, ${formatDateTime(s.startAt)}`}>
        {member && canWrite && <Button variant="outlined" onClick={() => setRepeating(true)}>Repeat</Button>}
        {member && <Button color="error" onClick={() => window.confirm(alone ? 'You are the only one here, so leaving deletes this adventure. Continue?' : 'Leave this adventure? Items you claimed become free again.') && leave.mutate()}>Leave</Button>}
      </PageHeader>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'minmax(0, 1fr) 360px' }, gap: 2, alignItems: 'start' }}>
        <Stack spacing={2}>
          {!member && <InviteCard adventure={s} />}
          <Card><CardContent>
            <Stack direction="row" sx={{ alignItems: 'center', gap: 2, flexWrap: 'wrap' }}>
              <Typography sx={{ fontWeight: 800, fontSize: '1.6rem' }}>{s.status === 'ARCHIVED' ? 'Finished' : countdown(s.startAt)}</Typography>
              {s.trailId && <Link component={RouterLink} to={`/trails/${s.trailId}`}>{s.trailName}</Link>}
            </Stack>
            {adventure.description && <Typography sx={{ mt: 1, whiteSpace: 'pre-wrap' }}>{adventure.description}</Typography>}
          </CardContent></Card>
          {member && <><Backpack adventure={adventure} editable={editable} /><Notes adventure={adventure} editable={editable} /></>}
        </Stack>
        <Stack spacing={2}>
          <Card><CardContent>
            <Typography variant="h6" component="h2">Who is coming</Typography>
            {adventure.participants.map((p) => (
              <UserRow key={p.id} user={p.user}>
                {p.user.id === s.creator.id ? <Chip size="small" label="Organiser" /> : p.status === 'PENDING' && <Chip size="small" variant="outlined" label="Invited" />}
              </UserRow>
            ))}
            {editable && (
              <Stack direction="row" spacing={1} component="form" sx={{ mt: 1 }} onSubmit={(e) => { e.preventDefault(); if (username.trim()) invite.mutate() }}>
                <TextField label="Invite by @username" value={username} onChange={(e) => setUsername(e.target.value)} slotProps={{ htmlInput: { maxLength: 31 } }} />
                <Button type="submit" variant="contained" disabled={!username.trim()} loading={invite.isPending}>Invite</Button>
              </Stack>
            )}
          </CardContent></Card>
          {s.status === 'UPCOMING' && <WeatherCard regionId={s.regionId} title={daysLeft < 7 ? 'Forecast up to your trip' : 'Current weather (your trip is beyond the 7-day forecast)'} forecast={daysLeft < 7} />}
          {s.trailId && wildlife.length > 0 && <Stack spacing={1}><Typography variant="h6" component="h2">Wildlife near the route</Typography>{wildlife.map((r) => <WildlifeCard key={r.id} report={r} />)}</Stack>}
        </Stack>
      </Box>
      {repeating && <RepeatDialog id={s.id} onClose={() => setRepeating(false)} />}
    </>
  )
}

export default function AdventurePage() {
  const { id } = useParams()
  // Polling keeps other people's locks, claims and ticks up to date.
  const query = useQuery({ queryKey: ['adventure', id], refetchInterval: 5000, queryFn: () => api.get<AdventureDetail>(`/adventures/${id}`) })
  return <QueryView query={query}>{(a) => <Adventure key={a.summary.id} adventure={a} />}</QueryView>
}
