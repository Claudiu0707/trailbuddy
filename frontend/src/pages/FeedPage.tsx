import { Box, Button, Card, CardContent, Link, MenuItem, Stack, Tab, Tabs, TextField, Typography } from '@mui/material'
import { useState } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import { countdown, InviteCard, PackingBar } from '../components/AdventureBits'
import { IncomingRequest } from '../components/BuddyRequests'
import { Empty } from '../components/common'
import { FeedPostForm } from '../components/dialogs'
import { PostList } from '../components/PostList'
import { HazardCard } from '../components/Reports'
import { WeatherCard } from '../components/WeatherCard'
import { useAdventures, useBuddies, useHazards, useRegions } from '../hooks'
import { useSession } from '../session'

type FeedTab = 'buddies' | 'public' | 'blogs'
const EMPTY: Record<FeedTab, string> = {
  buddies: 'Nothing from your trail buddies yet. Add some to fill this feed.',
  public: 'No posts yet. Be the first to share a hike.',
  blogs: 'No blog posts yet.',
}

function RightRail() {
  const regions = useRegions().data ?? []
  const upcoming = useAdventures().data?.find((a) => a.status === 'UPCOMING' && a.myStatus === 'ACCEPTED')
  const requests = useBuddies().data?.incoming ?? []
  const hazards = useHazards().data ?? []
  const [picked, setPicked] = useState<number | null>(null)
  // Weather for the next trip matters most.
  const regionId = picked ?? upcoming?.regionId ?? regions[0]?.id
  return (
    <Stack spacing={2}>
      {upcoming && (
        <Card><CardContent>
          <Typography variant="h6" component="h2">Next adventure</Typography>
          <Link component={RouterLink} to={`/adventures/${upcoming.id}`}>{upcoming.title}</Link>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>{countdown(upcoming.startAt)}</Typography>
          <PackingBar checked={upcoming.checkedCount} total={upcoming.itemCount} />
        </CardContent></Card>
      )}
      {regionId !== undefined && (
        <Stack spacing={1}>
          <TextField select label="Mountains" value={regionId} onChange={(e) => setPicked(Number(e.target.value))}>
            {regions.map((r) => <MenuItem key={r.id} value={r.id}>{r.name}</MenuItem>)}
          </TextField>
          <WeatherCard regionId={regionId} title="Weather and wind" />
        </Stack>
      )}
      {requests.length > 0 && (
        <Card><CardContent>
          <Typography variant="h6" component="h2">Buddy requests</Typography>
          {requests.slice(0, 3).map((r) => <IncomingRequest key={r.id} request={r} />)}
        </CardContent></Card>
      )}
      <Card><CardContent>
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
          <Typography variant="h6" component="h2">Latest hazards</Typography>
          <Button size="small" component={RouterLink} to="/safety">Open map</Button>
        </Stack>
        <Stack spacing={1}>
          {hazards.length === 0 && <Empty>No active hazards.</Empty>}
          {hazards.slice(0, 3).map((h) => <HazardCard key={h.id} hazard={h} actions={false} />)}
        </Stack>
      </CardContent></Card>
    </Stack>
  )
}

export function FeedPage() {
  const { me, canWrite } = useSession()
  const [tab, setTab] = useState<FeedTab>(me ? 'buddies' : 'public')
  const invites = (useAdventures().data ?? []).filter((a) => a.myStatus === 'PENDING' && a.status === 'UPCOMING')
  const topHazard = (useHazards().data ?? [])[0]
  const active = me ? tab : tab === 'buddies' ? 'public' : tab
  return (
    <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'minmax(0, 1fr) 340px' }, gap: 3 }}>
      <Stack spacing={2}>
        <Typography variant="h4" component="h1">Feed</Typography>
        {canWrite && <Card><CardContent><FeedPostForm /></CardContent></Card>}
        {!me && (
          <Card><CardContent>
            <Typography variant="h5" component="h2">Hike with people you trust</Typography>
            <Typography sx={{ my: 1 }}>See what others report from the trail, plan trips together, and share one packing list.</Typography>
            <Button component={RouterLink} to="/register" variant="contained">Create an account</Button>
          </CardContent></Card>
        )}
        <Tabs value={active} onChange={(_, v: FeedTab) => setTab(v)}>
          {me && <Tab value="buddies" label="Buddies" />}
          <Tab value="public" label="Public" />
          <Tab value="blogs" label="Blogs" />
        </Tabs>
        {active !== 'blogs' && invites.map((a) => <InviteCard key={a.id} adventure={a} />)}
        {active === 'public' && topHazard && <HazardCard hazard={topHazard} />}
        <PostList tab={active} empty={EMPTY[active]} />
      </Stack>
      <Box component="aside"><RightRail /></Box>
    </Box>
  )
}
