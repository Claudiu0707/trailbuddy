import { Alert, Box, Button, Card, CardContent, Chip, MenuItem, Stack, Tab, Tabs, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import type { Health, ModerationAction, ModerationConfig, Page, Profile, Role } from '../api/types'
import { ActionRow } from '../components/ActionRow'
import { Empty, PageHeader, QueryView, UserRow } from '../components/common'
import { SanctionDialog } from '../components/SanctionDialog'
import { useAction, useRegions } from '../hooks'
import { timeAgo } from '../labels'
import { useSession } from '../session'

function Users() {
  const { isAdmin, me } = useSession()
  const [text, setText] = useState('')
  const [q, setQ] = useState('')
  const [target, setTarget] = useState<Profile | null>(null)
  const people = useQuery({ queryKey: ['people', q], enabled: q !== '', queryFn: () => api.get<Profile[]>('/users/search', { q }) })
  const role = useAction(({ id, role }: { id: number; role: Role }) => api.patch(`/admin/users/${id}/role`, { role }), ['people', 'profile'], { success: 'Role changed' })
  return (
    <Stack spacing={2}>
      <Stack direction="row" spacing={1} component="form" onSubmit={(e) => { e.preventDefault(); setQ(text.trim()) }}>
        <TextField label="Name or @username" value={text} onChange={(e) => setText(e.target.value)} /><Button type="submit" variant="contained">Search</Button>
      </Stack>
      {q && <QueryView query={people}>{(found) => found.length === 0 ? <Empty>Nobody found.</Empty> : found.map((p) => (
        <UserRow key={p.user.id} user={p.user}>
          {p.accountStatus !== 'ACTIVE' && <Chip size="small" color="error" label={p.accountStatus?.toLowerCase().replace('_', ' ')} />}
          {isAdmin && p.user.id !== me?.id
            ? <TextField select label="Role" value={p.role} sx={{ width: 160 }} onChange={(e) => role.mutate({ id: p.user.id, role: e.target.value as Role })}><MenuItem value="REGULAR">Regular</MenuItem><MenuItem value="MODERATOR">Moderator</MenuItem><MenuItem value="ADMINISTRATOR">Administrator</MenuItem></TextField>
            : <Chip size="small" label={p.role?.toLowerCase()} />}
          <Button size="small" color="error" onClick={() => setTarget(p)}>Moderate</Button>
        </UserRow>
      ))}</QueryView>}
      {target && <SanctionDialog user={target.user} onClose={() => setTarget(null)} />}
    </Stack>
  )
}

function History() {
  const query = useQuery({ queryKey: ['actions'], queryFn: () => api.get<Page<ModerationAction>>('/moderation/actions', { size: 100 }) })
  return <QueryView query={query}>{(page) => page.items.length === 0 ? <Empty>No moderation decisions yet.</Empty> : page.items.map((a) => <ActionRow key={a.id} action={a} staff />)}</QueryView>
}

function AppealDecision({ appealId }: { appealId: number }) {
  const [note, setNote] = useState('')
  const resolve = useAction((overturn: boolean) => api.post(`/admin/appeals/${appealId}/resolve`, { overturn, note: note.trim() || null }), ['appeals', 'actions'], { success: 'Appeal decided' })
  return (
    <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} sx={{ mt: 1 }}>
      <TextField label="Note to the user (optional)" value={note} onChange={(e) => setNote(e.target.value)} slotProps={{ htmlInput: { maxLength: 1000 } }} />
      <Button variant="contained" disabled={resolve.isPending} onClick={() => resolve.mutate(true)}>Reverse</Button>
      <Button color="error" disabled={resolve.isPending} onClick={() => resolve.mutate(false)}>Keep</Button>
    </Stack>
  )
}

function Appeals() {
  const query = useQuery({ queryKey: ['appeals'], queryFn: () => api.get<ModerationAction[]>('/admin/appeals') })
  return <QueryView query={query}>{(items) => items.length === 0 ? <Empty>No appeals are waiting.</Empty> : items.map((a) => <ActionRow key={a.id} action={a} staff><AppealDecision appealId={a.appeal!.id} /></ActionRow>)}</QueryView>
}

function ConfigForm({ config }: { config: ModerationConfig }) {
  const [form, setForm] = useState(config)
  const save = useAction(() => api.put('/admin/config', form), ['config'], { success: 'Limits saved' })
  return (
    <Stack spacing={2} component="form" sx={{ maxWidth: 360 }} onSubmit={(e) => { e.preventDefault(); save.mutate() }}>
      <Typography variant="h6" component="h2">Longest allowed sanctions</Typography>
      <TextField required type="number" label="Read-only, days" value={form.maxRestrictionDays} onChange={(e) => setForm({ ...form, maxRestrictionDays: Number(e.target.value) })} slotProps={{ htmlInput: { min: 1, max: 3650 } }} />
      <TextField required type="number" label="Temporary ban, days" value={form.maxBanDays} onChange={(e) => setForm({ ...form, maxBanDays: Number(e.target.value) })} slotProps={{ htmlInput: { min: 1, max: 3650 } }} />
      <Button type="submit" variant="contained" loading={save.isPending} sx={{ alignSelf: 'flex-start' }}>Save</Button>
    </Stack>
  )
}

function TrailImport() {
  const regions = useRegions().data ?? []
  const [regionId, setRegionId] = useState<number | ''>('')
  const sync = useAction(() => api.post<{ imported: number; updated: number; skipped: number }>('/trails/sync/overpass', { regionId }), ['trails'])
  return (
    <Stack spacing={2} sx={{ maxWidth: 420 }}>
      <Typography variant="h6" component="h2">Import hiking routes from OpenStreetMap</Typography>
      <TextField select label="Region" value={regionId} onChange={(e) => setRegionId(Number(e.target.value))}>{regions.map((r) => <MenuItem key={r.id} value={r.id}>{r.name}</MenuItem>)}</TextField>
      <Button variant="contained" disabled={!regionId} loading={sync.isPending} onClick={() => sync.mutate()} sx={{ alignSelf: 'flex-start' }}>Import</Button>
      <Typography variant="body2" color="text.secondary">This can take a minute. Names and difficulty you edited here are kept.</Typography>
      {sync.data && <Alert severity="success">{sync.data.imported} new, {sync.data.updated} updated, {sync.data.skipped} skipped.</Alert>}
    </Stack>
  )
}

function System() {
  const config = useQuery({ queryKey: ['config'], queryFn: () => api.get<ModerationConfig>('/admin/config') })
  const health = useQuery({ queryKey: ['health'], refetchInterval: 30_000, queryFn: () => api.get<Health>('/admin/health') })
  return (
    <Stack spacing={4}>
      <QueryView query={config}>{(c) => <ConfigForm config={c} />}</QueryView>
      <TrailImport />
      <QueryView query={health}>
        {(h) => (
          <Stack spacing={1}>
            <Typography variant="h6" component="h2">System health</Typography>
            <Alert severity={h.databaseUp ? 'success' : 'error'}>{h.databaseUp ? `Database is up, PostGIS ${h.postgisVersion}` : 'Database is down'}</Alert>
            <Typography>{Object.entries(h.counts).map(([k, v]) => `${k}: ${v}`).join(', ')}</Typography>
            <Typography>{Object.entries(h.integrations).map(([k, v]) => `${k}: ${v.toLowerCase()}`).join(', ')}</Typography>
            {h.jobs.map((j) => <Typography key={j.name} variant="body2" color={j.ok ? 'text.secondary' : 'error'}>{j.name}: {j.ok ? j.detail : `failed (${j.detail})`}, {timeAgo(j.finishedAt)}</Typography>)}
          </Stack>
        )}
      </QueryView>
    </Stack>
  )
}

export default function AdminPage() {
  const { isModerator, isAdmin } = useSession()
  const [tab, setTab] = useState('users')
  if (!isModerator) return <Alert severity="error">Only moderators can open this page.</Alert>
  return (
    <Box sx={{ maxWidth: 900 }}>
      <PageHeader title="Moderation" />
      <Card>
        <Tabs value={tab} onChange={(_, v: string) => setTab(v)}>
          <Tab value="users" label="Users" /><Tab value="history" label="History" />
          {isAdmin && <Tab value="appeals" label="Appeals" />}{isAdmin && <Tab value="system" label="System" />}
        </Tabs>
        <CardContent>{tab === 'users' ? <Users /> : tab === 'history' ? <History /> : tab === 'appeals' ? <Appeals /> : <System />}</CardContent>
      </Card>
    </Box>
  )
}
