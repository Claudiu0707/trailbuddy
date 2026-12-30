import { Alert, Box, Chip, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import type { ModerationAction } from '../api/types'
import { formatDateTime } from '../labels'
import { UserLink } from './common'

const TYPE = { REMOVE_POST: 'Post removed', RESTRICT: 'Read-only', TEMP_BAN: 'Temporary ban', PERM_BAN: 'Permanent ban' }
const APPEAL = { PENDING: 'Appeal waiting', UPHELD: 'Appeal rejected', OVERTURNED: 'Reversed on appeal' }

export function ActionRow({ action, staff = false, children }: { action: ModerationAction; staff?: boolean; children?: ReactNode }) {
  return (
    <Box sx={{ borderBottom: 1, borderColor: 'divider', py: 1.5 }}>
      <Stack direction="row" sx={{ gap: 1, flexWrap: 'wrap', alignItems: 'center' }}>
        <Typography sx={{ fontWeight: 650 }}>{TYPE[action.type]}</Typography>
        {staff && <Typography><UserLink user={action.target} />{action.moderator && <> by <UserLink user={action.moderator} /></>}</Typography>}
        {action.appeal && <Chip size="small" label={APPEAL[action.appeal.status]} />}
      </Stack>
      <Typography variant="body2" color="text.secondary">{formatDateTime(action.createdAt)}{action.expiresAt && `, until ${formatDateTime(action.expiresAt)}`}</Typography>
      <Typography sx={{ overflowWrap: 'anywhere' }}>Reason: {action.reason}</Typography>
      {action.appeal && <Alert severity="info" icon={false} sx={{ mt: 1 }}>“{action.appeal.message}”{action.appeal.resolutionNote && <Typography variant="body2" sx={{ mt: 0.5 }}>Answer: {action.appeal.resolutionNote}</Typography>}</Alert>}
      {children}
    </Box>
  )
}
