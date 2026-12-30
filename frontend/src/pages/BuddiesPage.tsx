import { Button, Card, CardContent, Stack, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import type { Profile } from '../api/types'
import { IncomingRequest } from '../components/BuddyRequests'
import { Empty, PageHeader, QueryView, UserRow } from '../components/common'
import { PersonActions } from '../components/PersonActions'
import { useAction, useBuddies } from '../hooks'

export default function BuddiesPage() {
  const [text, setText] = useState('')
  const [q, setQ] = useState('')
  const people = useQuery({ queryKey: ['people', q], enabled: q !== '', queryFn: () => api.get<Profile[]>('/users/search', { q }) })
  const cancel = useAction((id: number) => api.post(`/buddies/requests/${id}/cancel`), ['buddies', 'people'])
  const unblock = useAction((username: string) => api.delete(`/blocks/${username}`), ['buddies', 'people', 'feed'])
  return (
    <Stack spacing={2} sx={{ maxWidth: 720 }}>
      <PageHeader title="Trail buddies" subtitle="Buddies see the posts you share with friends" />
      <Card><CardContent>
        <Stack direction="row" spacing={1} component="form" onSubmit={(e) => { e.preventDefault(); setQ(text.trim()) }}>
          <TextField label="Find people by name or @username" value={text} onChange={(e) => setText(e.target.value)} slotProps={{ htmlInput: { maxLength: 80 } }} />
          <Button type="submit" variant="contained">Search</Button>
        </Stack>
        {q && <QueryView query={people}>{(found) => found.length === 0 ? <Empty>Nobody found.</Empty> : found.map((p) => <UserRow key={p.user.id} user={p.user}><PersonActions profile={p} /></UserRow>)}</QueryView>}
      </CardContent></Card>
      <QueryView query={useBuddies()}>
        {(b) => <>
          {b.incoming.length > 0 && <Card><CardContent><Typography variant="h6" component="h2">Requests for you</Typography>{b.incoming.map((r) => <IncomingRequest key={r.id} request={r} />)}</CardContent></Card>}
          <Card><CardContent>
            <Typography variant="h6" component="h2">Your buddies ({b.buddies.length})</Typography>
            {b.buddies.length === 0 && <Empty>No buddies yet. Search for someone you hike with.</Empty>}
            {b.buddies.map((u) => <UserRow key={u.id} user={u} />)}
          </CardContent></Card>
          {b.outgoing.length > 0 && <Card><CardContent><Typography variant="h6" component="h2">Waiting for an answer</Typography>{b.outgoing.map((r) => <UserRow key={r.id} user={r.user}><Button size="small" onClick={() => cancel.mutate(r.id)}>Cancel request</Button></UserRow>)}</CardContent></Card>}
          {b.blocked.length > 0 && <Card><CardContent><Typography variant="h6" component="h2">Blocked</Typography>{b.blocked.map((u) => <UserRow key={u.id} user={u}><Button size="small" onClick={() => unblock.mutate(u.username)}>Unblock</Button></UserRow>)}</CardContent></Card>}
        </>}
      </QueryView>
    </Stack>
  )
}
