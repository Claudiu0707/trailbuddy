import { Box, Button, Card, CardContent, Stack, TextField } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import type { ModerationAction } from '../api/types'
import { ActionRow } from '../components/ActionRow'
import { Empty, PageHeader, QueryView } from '../components/common'
import { useAction } from '../hooks'

function AppealForm({ actionId }: { actionId: number }) {
  const [message, setMessage] = useState('')
  const send = useAction(() => api.post('/appeals', { actionId, message }), ['decisions'], { success: 'Appeal sent. An administrator will review it.' })
  return (
    <Stack direction="row" spacing={1} component="form" sx={{ mt: 1 }} onSubmit={(e) => { e.preventDefault(); if (message.trim()) send.mutate() }}>
      <TextField multiline label="Why should this be reversed?" value={message} onChange={(e) => setMessage(e.target.value)} slotProps={{ htmlInput: { maxLength: 2000 } }} />
      <Button type="submit" variant="contained" disabled={!message.trim()} loading={send.isPending}>Appeal</Button>
    </Stack>
  )
}

export default function DecisionsPage() {
  const query = useQuery({ queryKey: ['decisions'], queryFn: () => api.get<ModerationAction[]>('/appeals') })
  return (
    <Box sx={{ maxWidth: 760 }}>
      <PageHeader title="Moderation decisions" subtitle="Decisions about your account and posts. You can appeal each one once." />
      <QueryView query={query}>
        {(actions) => actions.length === 0 ? <Empty>No decisions about your account.</Empty> : (
          <Card><CardContent>{actions.map((a) => <ActionRow key={a.id} action={a}>{!a.appeal && !a.revokedAt && <AppealForm actionId={a.id} />}</ActionRow>)}</CardContent></Card>
        )}
      </QueryView>
    </Box>
  )
}
