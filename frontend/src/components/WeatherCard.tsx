import Air from '@mui/icons-material/Air'
import WarningAmber from '@mui/icons-material/WarningAmber'
import { Alert, Box, Button, Card, CardContent, Link, Stack, Typography } from '@mui/material'
import type { Weather } from '../api/types'
import { api } from '../api/client'
import { useAction, useWeather } from '../hooks'
import { formatWeekday, timeAgo, WARNING_COLOR } from '../labels'
import { useSession } from '../session'
import { QueryView } from './common'

export function WarningBox({ weather }: { weather: Weather }) {
  if (weather.warningLevel === 'NONE') return null
  return (
    <Box role="alert" sx={{ borderLeft: 6, borderColor: WARNING_COLOR[weather.warningLevel], bgcolor: 'background.default', borderRadius: 1, p: 1.5 }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
        <WarningAmber sx={{ color: WARNING_COLOR[weather.warningLevel] }} />
        <Typography sx={{ fontWeight: 700 }}>
          {weather.warningLevel.charAt(0) + weather.warningLevel.slice(1).toLowerCase()} warning
        </Typography>
      </Stack>
      <Typography variant="body2" sx={{ mt: 0.5 }}>{weather.warningMessage}</Typography>
      <Typography variant="caption" color="text.secondary">
        Worked out from the forecast. Check the official bulletin at{' '}
        <Link href="https://www.meteoromania.ro" target="_blank" rel="noreferrer">ANM</Link>.
      </Typography>
    </Box>
  )
}

export function WeatherCard({ regionId, title = 'Mountain weather', forecast = false }: { regionId: number; title?: string; forecast?: boolean }) {
  const query = useWeather(regionId)
  const { canWrite } = useSession()
  const refresh = useAction(() => api.post(`/weather/regions/${regionId}/refresh`), ['weather'])
  return (
    <Card>
      <CardContent>
        <Typography variant="h6" component="h2">{title}</Typography>
        <QueryView query={query}>
          {(w) => (
            <Stack spacing={1.5}>
              {w.simulated && (
                <Alert severity="warning">Example data only: the weather service is unavailable. Do not plan a trip with it.</Alert>
              )}
              {!w.simulated && w.stale && <Alert severity="info">This forecast is out of date ({timeAgo(w.lastUpdated)}).</Alert>}
              <WarningBox weather={w} />
              <Stack direction="row" spacing={2} sx={{ alignItems: 'baseline' }}>
                <Typography sx={{ fontSize: '2rem', fontWeight: 700 }}>{Math.round(w.temperature)}°C</Typography>
                <Box>
                  <Typography>{w.conditionSummary}</Typography>
                  <Typography variant="body2" color="text.secondary">{w.regionName}, summit level</Typography>
                </Box>
              </Stack>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <Air fontSize="small" color="action" />
                <Typography variant="body2">
                  Wind {Math.round(w.windSpeed)} km/h, {w.precipProb}% chance of rain or snow
                </Typography>
              </Stack>
              {forecast && (
                <Box sx={{ overflowX: 'auto' }}>
                  <Box component="table" sx={{ width: '100%', borderCollapse: 'collapse', fontSize: 13, '& th, & td': { textAlign: 'left', py: 0.75, pr: 1, borderTop: 1, borderColor: 'divider', verticalAlign: 'top' } }}>
                    <thead><tr><th>Day</th><th>Weather</th><th>Min / max</th><th>Gusts, km/h</th><th>Rain</th></tr></thead>
                    <tbody>
                      {w.forecast.map((d) => (
                        <tr key={d.date}>
                          <td style={{ whiteSpace: 'nowrap' }}>{formatWeekday(d.date)}</td>
                          <td>{d.warningLevel !== 'NONE' && <WarningAmber titleAccess={`${d.warningLevel.toLowerCase()} warning`} sx={{ fontSize: 16, mr: 0.5, verticalAlign: 'text-bottom', color: WARNING_COLOR[d.warningLevel] }} />}{d.summary}</td>
                          <td style={{ whiteSpace: 'nowrap' }}>{Math.round(d.minTemp)}° / {Math.round(d.maxTemp)}°</td>
                          <td>{Math.round(d.maxWindKmh)}</td>
                          <td>{d.precipProb}%</td>
                        </tr>
                      ))}
                    </tbody>
                  </Box>
                </Box>
              )}
              <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
                <Typography variant="caption" color="text.secondary">Updated {timeAgo(w.lastUpdated)}</Typography>
                {canWrite && <Button size="small" loading={refresh.isPending} onClick={() => refresh.mutate()}>Refresh</Button>}
              </Stack>
            </Stack>
          )}
        </QueryView>
      </CardContent>
    </Card>
  )
}
