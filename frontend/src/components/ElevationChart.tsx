import WarningAmber from '@mui/icons-material/WarningAmber'
import { Alert, Box, Button, Stack, Typography } from '@mui/material'
import { useState } from 'react'
import { Area, AreaChart, CartesianGrid, ReferenceDot, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { Elevation, HazardType } from '../api/types'
import { HAZARD } from '../labels'

const GREEN = '#1f6b4a'
const INK = '#55615a'

function heightAt(points: Elevation['points'], km: number) {
  const i = Math.max(1, points.findIndex((p) => p.distanceKm >= km))
  const [a, b] = [points[i - 1], points[i]]
  const f = b.distanceKm === a.distanceKm ? 0 : Math.min(1, Math.max(0, (km - a.distanceKm) / (b.distanceKm - a.distanceKm)))
  return a.elevationM + f * (b.elevationM - a.elevationM)
}

interface DotProps { cx?: number; cy?: number }
const HazardShape = ({ cx = 0, cy = 0 }: DotProps) => (
  <g transform={`translate(${cx},${cy - 14})`}>
    <path d="M0-9 9 7H-9z" fill="#b45309" stroke="#fff" strokeWidth={2} />
    <text y={4} textAnchor="middle" fontSize={10} fontWeight={700} fill="#fff">!</text>
  </g>
)

export function ElevationChart({ data }: { data: Elevation }) {
  const [table, setTable] = useState(false)
  const { points, markers } = data
  if (points.length < 2) return <Typography color="text.secondary">No elevation data for this trail.</Typography>
  const label = (m: Elevation['markers'][number]) => (m.kind === 'HAZARD' ? HAZARD[m.label as HazardType] : m.label)
  const hazards = markers.filter((m) => m.kind === 'HAZARD')
  const step = Math.max(1, Math.floor(points.length / 12))
  const rows = points.filter((_, i) => i % step === 0 || i === points.length - 1)
  return (
    <Stack spacing={1}>
      {data.source === 'SIMULATED' && <Alert severity="warning">Example shape only: no elevation data is available for this route yet.</Alert>}
      {data.source === 'WAYPOINTS' && <Alert severity="info">Approximate: drawn between waypoints with a known altitude.</Alert>}
      {table ? (
        <Box component="table" sx={{ fontSize: 14, borderCollapse: 'collapse', '& th, & td': { textAlign: 'left', p: 0.5, borderBottom: 1, borderColor: 'divider' } }}>
          <thead><tr><th>Distance</th><th>Altitude</th></tr></thead>
          <tbody>{rows.map((p, i) => <tr key={i}><td>{p.distanceKm.toFixed(1)} km</td><td>{Math.round(p.elevationM)} m</td></tr>)}</tbody>
        </Box>
      ) : (
        <Box sx={{ height: 260 }} role="img" aria-label={`Elevation profile from ${Math.round(points[0].elevationM)} m to ${Math.round(points.at(-1)!.elevationM)} m`}>
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={points} margin={{ top: 28, right: 16, bottom: 4, left: 0 }}>
              <CartesianGrid vertical={false} stroke="#e4e8e2" />
              <XAxis dataKey="distanceKm" type="number" domain={[0, 'dataMax']} unit=" km" tickCount={6} tick={{ fontSize: 12, fill: INK }} axisLine={{ stroke: '#c9d0c8' }} tickLine={false} />
              <YAxis domain={[(min: number) => Math.floor((min - 50) / 100) * 100, (max: number) => Math.ceil((max + 50) / 100) * 100]} unit=" m" width={64} tick={{ fontSize: 12, fill: INK }} axisLine={false} tickLine={false} />
              <Tooltip cursor={{ stroke: INK, strokeWidth: 1 }} isAnimationActive={false}
                labelFormatter={(km) => `${Number(km).toFixed(1)} km`} formatter={(m) => [`${Math.round(Number(m))} m`, 'Altitude']} />
              <Area dataKey="elevationM" type="monotone" stroke={GREEN} strokeWidth={2} fill={GREEN} fillOpacity={0.12} isAnimationActive={false} activeDot={{ r: 4 }} />
              {markers.map((m, i) => (
                <ReferenceDot key={i} x={m.distanceKm} y={heightAt(points, m.distanceKm)} r={5} fill="#12352a" stroke="#fff" strokeWidth={2}
                  shape={m.kind === 'HAZARD' ? HazardShape : undefined} />
              ))}
            </AreaChart>
          </ResponsiveContainer>
        </Box>
      )}
      <Stack component="ul" direction="row" sx={{ flexWrap: 'wrap', columnGap: 2, rowGap: 0.5, m: 0, p: 0, listStyle: 'none' }}>
        {markers.map((m, i) => (
          <Stack component="li" direction="row" key={i} spacing={0.5} sx={{ alignItems: 'center' }}>
            {m.kind === 'HAZARD' ? <WarningAmber color="warning" sx={{ fontSize: 16 }} /> : <Box sx={{ width: 9, height: 9, borderRadius: '50%', bgcolor: 'primary.dark' }} />}
            <Typography variant="body2">{label(m)} <Box component="span" sx={{ color: 'text.secondary' }}>at {m.distanceKm.toFixed(1)} km</Box></Typography>
          </Stack>
        ))}
      </Stack>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="caption" color="text.secondary">{hazards.length === 0 ? 'No active hazards on this route.' : ''}</Typography>
        <Button size="small" onClick={() => setTable(!table)}>{table ? 'Show chart' : 'Show as table'}</Button>
      </Stack>
    </Stack>
  )
}
