import Pets from '@mui/icons-material/Pets'
import WarningAmber from '@mui/icons-material/WarningAmber'
import { Box, Button, Card, CardContent, Link, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { api } from '../api/client'
import type { Hazard, Wildlife } from '../api/types'
import { useAction } from '../hooks'
import { ACTIVITY, ANIMAL, HAZARD, timeAgo } from '../labels'
import { useSession } from '../session'

const freshness = (value: number) => (value > 0.7 ? 'Recent' : value > 0.35 ? 'Getting old' : 'Probably out of date')

function Details({ report }: { report: Hazard | Wildlife }) {
  return (
    <>
      {report.trailId && (
        <Link component={RouterLink} to={`/trails/${report.trailId}`} variant="body2">{report.trailName}</Link>
      )}
      {report.description && <Typography variant="body2" sx={{ overflowWrap: 'anywhere' }}>{report.description}</Typography>}
      {report.photoUrl && <Box component="img" src={report.photoUrl} alt="" loading="lazy" sx={{ maxWidth: '100%', maxHeight: 220, borderRadius: 1, mt: 1 }} />}
      <Typography variant="caption" color="text.secondary" component="p">
        {freshness(report.freshness)}, {report.confirmationsCount === 0 ? 'reported' : `confirmed ${report.confirmationsCount} ${report.confirmationsCount === 1 ? 'time' : 'times'}, last`} {timeAgo(report.lastConfirmedAt)}.
        Reported by {report.reporter.displayName}.
      </Typography>
    </>
  )
}

const REFRESH = ['hazards', 'wildlife', 'trails', 'trail', 'elevation']

export function HazardCard({ hazard, actions = true }: { hazard: Hazard; actions?: boolean }) {
  const { me, canWrite, isModerator } = useSession()
  const act = useAction((action: string) => api.post(`/safety/hazards/${hazard.id}/${action}`), REFRESH, { success: 'Thank you, the report is updated' })
  const remove = useAction(() => api.delete(`/safety/hazards/${hazard.id}`), REFRESH, { success: 'Report deleted' })
  const mine = me?.id === hazard.reporter.id
  return (
    <Card>
      <CardContent sx={{ '&:last-child': { pb: 1.5 } }}>
        <Stack direction="row" spacing={1.5}>
          <WarningAmber color="warning" />
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography sx={{ fontWeight: 650 }}>{HAZARD[hazard.type]}</Typography>
            <Details report={hazard} />
            {actions && canWrite && (
              <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.5, mt: 0.5 }}>
                {!mine && <>
                  <Button size="small" variant="outlined" disabled={act.isPending} onClick={() => act.mutate('confirm')}>Still there</Button>
                  <Button size="small" disabled={act.isPending} onClick={() => act.mutate('not-seen')}>Not seen</Button>
                  <Button size="small" disabled={act.isPending} onClick={() => act.mutate('bump')}>Bump{hazard.bumpCount > 0 && ` (${hazard.bumpCount})`}</Button>
                </>}
                {(mine || isModerator) && <>
                  <Button size="small" disabled={act.isPending} onClick={() => act.mutate('resolve')}>Resolved</Button>
                  <Button size="small" color="error" disabled={remove.isPending} onClick={() => remove.mutate()}>Delete</Button>
                </>}
              </Stack>
            )}
          </Box>
        </Stack>
      </CardContent>
    </Card>
  )
}

export function WildlifeCard({ report, actions = true }: { report: Wildlife; actions?: boolean }) {
  const { me, canWrite, isModerator } = useSession()
  const confirm = useAction(() => api.post(`/safety/wildlife/${report.id}/confirm`), REFRESH, { success: 'Sighting confirmed' })
  const remove = useAction(() => api.delete(`/safety/wildlife/${report.id}`), REFRESH, { success: 'Report deleted' })
  const mine = me?.id === report.reporter.id
  return (
    <Card>
      <CardContent sx={{ '&:last-child': { pb: 1.5 } }}>
        <Stack direction="row" spacing={1.5}>
          <Pets color="secondary" />
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography sx={{ fontWeight: 650 }}>{ANIMAL[report.animal]}: {ACTIVITY[report.activity].toLowerCase()}</Typography>
            <Details report={report} />
            {actions && canWrite && (
              <Stack direction="row" sx={{ gap: 0.5, mt: 0.5 }}>
                {!mine && <Button size="small" variant="outlined" disabled={confirm.isPending} onClick={() => confirm.mutate()}>Confirm</Button>}
                {(mine || isModerator) && <Button size="small" color="error" disabled={remove.isPending} onClick={() => remove.mutate()}>Delete</Button>}
              </Stack>
            )}
          </Box>
        </Stack>
      </CardContent>
    </Card>
  )
}
