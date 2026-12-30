import Pets from '@mui/icons-material/Pets'
import WarningAmber from '@mui/icons-material/WarningAmber'
import { Box, Button, Card, CardContent, Chip, Link, Rating, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import type { TrailSummary } from '../api/types'
import { DifficultyChip, RiskChip } from './common'

export function TrailFacts({ trail }: { trail: TrailSummary }) {
  return (
    <Typography variant="body2">
      {trail.lengthKm.toFixed(1)} km{trail.elevationGainM !== null && `, ${trail.elevationGainM} m climb`}{trail.maxAltitudeM !== null && `, up to ${trail.maxAltitudeM} m`}
    </Typography>
  )
}

export function TrailCard({ trail, selected = false, onSelect, children }: { trail: TrailSummary; selected?: boolean; onSelect?: () => void; children?: ReactNode }) {
  return (
    <Card sx={{ borderColor: selected ? 'primary.main' : undefined, boxShadow: selected ? 2 : 0 }}>
      <CardContent sx={{ '&:last-child': { pb: 2 } }}>
        <Typography variant="body2" color="text.secondary">{trail.regionName}{trail.marking && `, marked ${trail.marking}`}</Typography>
        <Link component={RouterLink} to={`/trails/${trail.id}`} variant="h6" color="inherit" underline="hover">{trail.name}</Link>
        <TrailFacts trail={trail} />
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.75, my: 1, alignItems: 'center' }}>
          <DifficultyChip difficulty={trail.difficulty} />
          <RiskChip risk={trail.risk} />
          {trail.status !== 'OPEN' && <Chip size="small" color={trail.status === 'CLOSED' ? 'error' : 'warning'} label={trail.status === 'CLOSED' ? 'Closed' : 'Warning'} />}
          {trail.hazardCount > 0 && <Chip size="small" variant="outlined" icon={<WarningAmber />} label={`${trail.hazardCount} ${trail.hazardCount === 1 ? 'hazard' : 'hazards'}`} />}
          {trail.wildlifeCount > 0 && <Chip size="small" variant="outlined" icon={<Pets />} label={`${trail.wildlifeCount} wildlife`} />}
        </Stack>
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
          {trail.averageRating !== null
            ? <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}><Rating value={trail.averageRating} precision={0.5} readOnly size="small" /><Typography variant="body2">({trail.reviewCount})</Typography></Stack>
            : <Typography variant="body2" color="text.secondary">No reviews yet</Typography>}
          <Box>{children}{onSelect && <Button size="small" onClick={onSelect}>Show on map</Button>}</Box>
        </Stack>
      </CardContent>
    </Card>
  )
}
