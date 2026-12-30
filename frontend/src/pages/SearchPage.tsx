import { Box, Card, CardContent, Link, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { Link as RouterLink, useSearchParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Page, Place, Profile, TrailSummary } from '../api/types'
import { Empty, PageHeader, QueryView, UserRow } from '../components/common'
import { PersonActions } from '../components/PersonActions'
import { TrailCard } from '../components/TrailCard'
import { useSession } from '../session'

export default function SearchPage() {
  const q = useSearchParams()[0].get('q') ?? ''
  const { me, canWrite } = useSession()
  const trails = useQuery({ queryKey: ['trails', 'search', q], queryFn: () => api.get<Page<TrailSummary>>('/trails', { q, size: 20 }) })
  const people = useQuery({ queryKey: ['people', q], enabled: me !== null, queryFn: () => api.get<Profile[]>('/users/search', { q }) })
  const places = useQuery({ queryKey: ['places', q], enabled: canWrite, queryFn: () => api.get<Place[]>('/geocode', { q }) })
  const otherPlaces = places.data?.filter((p) => p.kind !== 'TRAIL') ?? []
  return (
    <Stack spacing={3}>
      <PageHeader title={`Results for “${q}”`} />
      <Box>
        <Typography variant="h5" component="h2" gutterBottom>Trails</Typography>
        <QueryView query={trails}>{(page) => page.items.length === 0 ? <Empty>No trails found.</Empty> : <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(300px, 1fr))', gap: 2 }}>{page.items.map((t) => <TrailCard key={t.id} trail={t} />)}</Box>}</QueryView>
      </Box>
      {otherPlaces.length > 0 && (
        <Box>
          <Typography variant="h5" component="h2" gutterBottom>Places</Typography>
          <Card><CardContent>{otherPlaces.map((p, i) => <Typography key={i} sx={{ py: 0.5 }}><Link component={RouterLink} to={`/safety?lat=${p.lat}&lng=${p.lng}`}>{p.name}</Link></Typography>)}</CardContent></Card>
        </Box>
      )}
      {me && (
        <Box>
          <Typography variant="h5" component="h2" gutterBottom>People</Typography>
          <QueryView query={people}>{(found) => found.length === 0 ? <Empty>Nobody found.</Empty> : <Card><CardContent>{found.map((p) => <UserRow key={p.user.id} user={p.user}><PersonActions profile={p} /></UserRow>)}</CardContent></Card>}</QueryView>
        </Box>
      )}
    </Stack>
  )
}
