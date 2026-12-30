import { Box, Button, Card, CardContent, LinearProgress, Link, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { api } from '../api/client'
import type { AdventureSummary } from '../api/types'
import { useAction } from '../hooks'
import { formatDateTime } from '../labels'

export function PackingBar({ checked, total }: { checked: number; total: number }) {
  return (
    <Box>
      <Typography variant="body2">{total === 0 ? 'Nothing on the packing list yet' : `${checked} of ${total} items packed`}</Typography>
      <LinearProgress variant="determinate" value={total === 0 ? 0 : (checked / total) * 100} aria-label="Packing progress" sx={{ height: 8, borderRadius: 4, mt: 0.5 }} />
    </Box>
  )
}

export function countdown(startAt: string) {
  const hours = (new Date(startAt).getTime() - Date.now()) / 3_600_000
  if (hours <= 0) return 'Under way'
  if (hours < 24) return `Starts in ${Math.ceil(hours)} h`
  const days = Math.floor(hours / 24)
  return `Starts in ${days} ${days === 1 ? 'day' : 'days'}`
}

export function InviteCard({ adventure }: { adventure: AdventureSummary }) {
  const respond = useAction((answer: 'accept' | 'deny') => api.post(`/adventures/participations/${adventure.participationId}/${answer}`), ['adventures', 'adventure', 'notifications'])
  return (
    <Card sx={{ borderColor: 'primary.main' }}>
      <CardContent>
        <Typography variant="body2" color="text.secondary">{adventure.creator.displayName}'s adventure: you are invited</Typography>
        <Link component={RouterLink} to={`/adventures/${adventure.id}`} variant="h6" color="inherit" underline="hover">{adventure.title}</Link>
        <Typography variant="body2">{adventure.regionName}, {formatDateTime(adventure.startAt)}</Typography>
        <Stack direction="row" spacing={1} sx={{ mt: 1.5 }}>
          <Button size="small" variant="contained" disabled={respond.isPending} onClick={() => respond.mutate('accept')}>Join</Button>
          <Button size="small" disabled={respond.isPending} onClick={() => respond.mutate('deny')}>Decline</Button>
        </Stack>
      </CardContent>
    </Card>
  )
}
