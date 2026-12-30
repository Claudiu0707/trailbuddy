import ExpandMore from '@mui/icons-material/ExpandMore'
import { Accordion, AccordionDetails, AccordionSummary, Alert, Box, Button, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { api } from '../api/client'
import type { Guide } from '../api/types'
import { PageHeader, QueryView } from '../components/common'
import { SALVAMONT } from '../labels'

const CATEGORY: Record<string, string> = { SURVIVAL: 'In an emergency', FIRST_AID: 'First aid', WILDLIFE: 'Wildlife', WEATHER: 'Weather' }

export default function GuidesPage() {
  const query = useQuery({ queryKey: ['guides'], staleTime: Infinity, queryFn: () => api.get<Guide[]>('/guides') })
  return (
    <Box sx={{ maxWidth: 820 }}>
      <PageHeader title="Survival guides" subtitle="Read them at home. They do not replace a first aid course." />
      <Alert severity="error" sx={{ mb: 2 }} action={<Button color="inherit" href={`tel:${SALVAMONT.replaceAll(' ', '')}`}>Call</Button>}>Someone in danger? Call Salvamont: <strong>{SALVAMONT}</strong>, or 112.</Alert>
      <QueryView query={query}>
        {(guides) => [...new Set(guides.map((g) => g.category))].map((c) => (
          <Box key={c} sx={{ mb: 3 }}>
            <Typography variant="h5" component="h2" gutterBottom>{CATEGORY[c] ?? c}</Typography>
            {guides.filter((g) => g.category === c).map((g) => (
              <Accordion key={g.slug} variant="outlined" disableGutters>
                <AccordionSummary expandIcon={<ExpandMore />}><Box><Typography sx={{ fontWeight: 650 }}>{g.title}</Typography><Typography variant="body2" color="text.secondary">{g.summary}</Typography></Box></AccordionSummary>
                <AccordionDetails><Box component="ol" sx={{ m: 0, pl: 3, '& li': { mb: 1 } }}>{g.steps.map((s, i) => <li key={i}>{s}</li>)}</Box></AccordionDetails>
              </Accordion>
            ))}
          </Box>
        ))}
      </QueryView>
    </Box>
  )
}
