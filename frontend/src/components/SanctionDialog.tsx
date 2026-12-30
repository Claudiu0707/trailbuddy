import { MenuItem, TextField } from '@mui/material'
import { useState } from 'react'
import { api } from '../api/client'
import type { UserSummary } from '../api/types'
import { useAction } from '../hooks'
import { FormDialog } from './dialogs'

export function SanctionDialog({ user, onClose }: { user: UserSummary; onClose: () => void }) {
  const [kind, setKind] = useState('restrict')
  const [days, setDays] = useState(7)
  const [reason, setReason] = useState('')
  const apply = useAction(() => api.post(`/moderation/users/${user.id}/${kind}`, kind === 'perm-ban' ? { reason } : { reason, days }), ['people', 'profile', 'actions'], { success: 'Decision recorded', onSuccess: onClose })
  return (
    <FormDialog title={`Moderate ${user.displayName}`} submit="Apply" pending={apply.isPending} onClose={onClose} onSubmit={() => apply.mutate()}>
      <TextField select label="Decision" value={kind} onChange={(e) => setKind(e.target.value)}>
        <MenuItem value="restrict">Restrict to read-only</MenuItem><MenuItem value="temp-ban">Ban for a while</MenuItem><MenuItem value="perm-ban">Ban permanently</MenuItem>
      </TextField>
      {kind !== 'perm-ban' && <TextField required type="number" label="Days" value={days} onChange={(e) => setDays(Number(e.target.value))} slotProps={{ htmlInput: { min: 1 } }} />}
      <TextField required multiline minRows={2} label="Reason (the user sees this)" value={reason} onChange={(e) => setReason(e.target.value)} slotProps={{ htmlInput: { maxLength: 500 } }} />
    </FormDialog>
  )
}
