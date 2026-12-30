import { Alert, Box, Checkbox, FormControlLabel, MenuItem, Slider, Stack, TextField, ToggleButton, ToggleButtonGroup, Typography } from '@mui/material'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import type { Difficulty, Page, TrailSummary } from '../api/types'
import { Empty, PageHeader, QueryView } from '../components/common'
import { FitTo, MapView, TrailLines } from '../components/MapView'
import { TrailCard } from '../components/TrailCard'
import { useRegions } from '../hooks'
import { DIFFICULTY, entries } from '../labels'

const MAX_LENGTH = 30
const MAX_GAIN = 2500

export default function TrailsPage() {
  const regions = useRegions().data ?? []
  const [view, setView] = useState<'split' | 'list'>('split')
  const [region, setRegion] = useState<number | ''>('')
  const [difficulty, setDifficulty] = useState<Difficulty[]>([])
  const [length, setLength] = useState<number[]>([0, MAX_LENGTH])
  const [gain, setGain] = useState(MAX_GAIN)
  const [marking, setMarking] = useState('')
  const [openOnly, setOpenOnly] = useState(false)
  const [sort, setSort] = useState('name')
  const [selected, setSelected] = useState<number | null>(null)
  // Sliders report every pixel; only the released value goes to the server.
  const [applied, setApplied] = useState<{ length: number[]; gain: number }>({ length: [0, MAX_LENGTH], gain: MAX_GAIN })

  const filters = {
    region, difficulty, marking: marking.trim(), openOnly, sort, size: 100,
    minLen: applied.length[0] || undefined, maxLen: applied.length[1] < MAX_LENGTH ? applied.length[1] : undefined,
    elevGain: applied.gain < MAX_GAIN ? applied.gain : undefined,
  }
  const query = useQuery({ queryKey: ['trails', filters], placeholderData: keepPreviousData, queryFn: () => api.get<Page<TrailSummary>>('/trails', filters) })

  return (
    <>
      <PageHeader title="Explore trails" subtitle="Lines are coloured by current risk: green is low, orange moderate, red high">
        <ToggleButtonGroup exclusive size="small" value={view} onChange={(_, v) => v && setView(v)} aria-label="View">
          <ToggleButton value="split">Map and list</ToggleButton>
          <ToggleButton value="list">List</ToggleButton>
        </ToggleButtonGroup>
      </PageHeader>
      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: 2, alignItems: 'center', mb: 2 }}>
        <TextField select label="Region" value={region} onChange={(e) => setRegion(e.target.value === '' ? '' : Number(e.target.value))} slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}>
          <MenuItem value="">All regions</MenuItem>
          {regions.map((r) => <MenuItem key={r.id} value={r.id}>{r.name}</MenuItem>)}
        </TextField>
        <TextField select label="Difficulty" value={difficulty} onChange={(e) => setDifficulty(e.target.value as unknown as Difficulty[])}
          slotProps={{ inputLabel: { shrink: true }, select: { multiple: true, displayEmpty: true, renderValue: (v) => (v as Difficulty[]).map((d) => DIFFICULTY[d]).join(', ') || 'Any' } }}>
          {entries(DIFFICULTY).map(([k, v]) => <MenuItem key={k} value={k}>{v}</MenuItem>)}
        </TextField>
        <TextField label="Marking" placeholder="red stripe" value={marking} onChange={(e) => setMarking(e.target.value)} />
        <TextField select label="Sort by" value={sort} onChange={(e) => setSort(e.target.value)}>
          <MenuItem value="name">Name</MenuItem><MenuItem value="safety">Safest first</MenuItem>
          <MenuItem value="length">Shortest first</MenuItem><MenuItem value="rating">Best rated</MenuItem>
        </TextField>
        <Box sx={{ px: 1 }}>
          <Typography variant="body2">Length: {length[0]} to {length[1] === MAX_LENGTH ? 'any' : length[1]} km</Typography>
          <Slider size="small" value={length} max={MAX_LENGTH} getAriaLabel={(i) => (i ? 'Longest' : 'Shortest')} onChange={(_, v) => setLength(v as number[])} onChangeCommitted={(_, v) => setApplied({ ...applied, length: v as number[] })} />
        </Box>
        <Box sx={{ px: 1 }}>
          <Typography variant="body2">Climb: {gain === MAX_GAIN ? 'any' : `up to ${gain} m`}</Typography>
          <Slider size="small" value={gain} min={100} max={MAX_GAIN} step={100} aria-label="Most climb" onChange={(_, v) => setGain(v as number)} onChangeCommitted={(_, v) => setApplied({ ...applied, gain: v as number })} />
        </Box>
        <FormControlLabel control={<Checkbox checked={openOnly} onChange={(e) => setOpenOnly(e.target.checked)} />} label="Open trails only" />
      </Box>
      <QueryView query={query}>
        {(page) => {
          const chosen = page.items.find((t) => t.id === selected)
          const list = page.items.length === 0 ? <Empty>No trails match these filters.</Empty>
            : page.items.map((t) => <TrailCard key={t.id} trail={t} selected={t.id === selected} onSelect={view === 'split' ? () => setSelected(t.id) : undefined} />)
          return <>
            {page.hasMore && <Alert severity="info" sx={{ mb: 2 }}>Showing the first {page.items.length} of {page.total} trails. Narrow the filters to see others.</Alert>}
            {view === 'list'
              ? <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(300px, 1fr))', gap: 2 }}>{list}</Box>
              : (
                <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: '360px minmax(0, 1fr)' }, gap: 2 }}>
                  <Stack spacing={1.5} sx={{ order: { xs: 2, md: 1 }, maxHeight: { md: 'calc(100vh - 170px)' }, overflowY: 'auto', '& > *': { flexShrink: 0 } }}>{list}</Stack>
                  <Box sx={{ order: { xs: 1, md: 2 }, height: { xs: 340, md: 'calc(100vh - 170px)' }, position: { md: 'sticky' }, top: 80 }}>
                    <MapView>
                      <TrailLines trails={page.items} selected={selected} onSelect={setSelected} />
                      <FitTo points={chosen ? chosen.route : page.items.flatMap((t) => t.route)} />
                    </MapView>
                  </Box>
                </Box>
              )}
          </>
        }}
      </QueryView>
    </>
  )
}
