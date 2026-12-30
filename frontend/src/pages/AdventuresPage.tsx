import { Box, Button, Card, CardActionArea, CardContent, Stack, Typography } from '@mui/material'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import type { AdventureSummary } from '../api/types'
import { countdown, InviteCard, PackingBar } from '../components/AdventureBits'
import { Empty, PageHeader, QueryView } from '../components/common'
import { AdventureDialog } from '../components/dialogs'
import { useAdventures } from '../hooks'
import { formatDateTime } from '../labels'
import { useSession } from '../session'

const grid = { display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(290px, 1fr))', gap: 2 }

function AdventureCard({ a }: { a: AdventureSummary }) {
  return (
    <Card><CardActionArea component={Link} to={`/adventures/${a.id}`}><CardContent>
      {a.status === 'UPCOMING' && <Typography variant="body2" color="primary" sx={{ fontWeight: 700 }}>{countdown(a.startAt)}</Typography>}
      <Typography variant="h6" component="h3">{a.title}</Typography>
      <Typography variant="body2" color="text.secondary" gutterBottom>{a.regionName}, {formatDateTime(a.startAt)}, {a.participantCount} {a.participantCount === 1 ? 'person' : 'people'}</Typography>
      <PackingBar checked={a.checkedCount} total={a.itemCount} />
    </CardContent></CardActionArea></Card>
  )
}

export default function AdventuresPage() {
  const { canWrite } = useSession()
  const [creating, setCreating] = useState(false)
  return (
    <>
      <PageHeader title="Adventures" subtitle="Trips you plan and pack for together">{canWrite && <Button variant="contained" onClick={() => setCreating(true)}>Plan an adventure</Button>}</PageHeader>
      <QueryView query={useAdventures()}>
        {(all) => {
          const invites = all.filter((a) => a.myStatus === 'PENDING' && a.status === 'UPCOMING')
          const mine = all.filter((a) => a.myStatus === 'ACCEPTED')
          const upcoming = mine.filter((a) => a.status === 'UPCOMING')
          const past = mine.filter((a) => a.status === 'ARCHIVED').reverse()
          return (
            <Stack spacing={3}>
              {invites.length > 0 && <Box sx={grid}>{invites.map((a) => <InviteCard key={a.id} adventure={a} />)}</Box>}
              <Box><Typography variant="h5" component="h2" gutterBottom>Upcoming</Typography>
                {upcoming.length === 0 ? <Empty>No trips planned.</Empty> : <Box sx={grid}>{upcoming.map((a) => <AdventureCard key={a.id} a={a} />)}</Box>}</Box>
              {past.length > 0 && <Box><Typography variant="h5" component="h2" gutterBottom>Past</Typography><Box sx={grid}>{past.map((a) => <AdventureCard key={a.id} a={a} />)}</Box></Box>}
            </Stack>
          )
        }}
      </QueryView>
      {creating && <AdventureDialog onClose={() => setCreating(false)} />}
    </>
  )
}
