import type { UseQueryResult } from '@tanstack/react-query'
import { Alert, Avatar, Box, Button, Chip, CircularProgress, Link, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import type { Difficulty, Risk, UserSummary } from '../api/types'
import { DIFFICULTY, RISK } from '../labels'

export function UserAvatar({ user, size = 40 }: { user: UserSummary; size?: number }) {
  return (
    <Avatar src={user.avatarUrl ?? undefined} alt="" sx={{ width: size, height: size, bgcolor: 'primary.light', fontSize: size * 0.4 }}>
      {user.displayName.slice(0, 1).toUpperCase()}
    </Avatar>
  )
}

export function UserLink({ user }: { user: UserSummary }) {
  return (
    <Link component={RouterLink} to={`/users/${user.username}`} underline="hover" color="inherit" sx={{ fontWeight: 600 }}>
      {user.displayName}
    </Link>
  )
}

/** Avatar and names on the left, actions on the right. */
export function UserRow({ user, detail, children }: { user: UserSummary; detail?: ReactNode; children?: ReactNode }) {
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', py: 0.75 }}>
      <UserAvatar user={user} />
      <Box sx={{ flex: 1, minWidth: 0 }}>
        <UserLink user={user} />
        <Typography variant="body2" color="text.secondary" noWrap>{detail ?? `@${user.username}`}</Typography>
      </Box>
      {children}
    </Stack>
  )
}

export function PageHeader({ title, subtitle, children }: { title: string; subtitle?: string; children?: ReactNode }) {
  return (
    <Stack direction="row" sx={{ mb: 2, gap: 2, flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between' }}>
      <Box>
        <Typography variant="h4" component="h1">{title}</Typography>
        {subtitle && <Typography color="text.secondary">{subtitle}</Typography>}
      </Box>
      <Stack direction="row" spacing={1}>{children}</Stack>
    </Stack>
  )
}

export function Empty({ children }: { children: ReactNode }) {
  return <Typography color="text.secondary" sx={{ py: 3, textAlign: 'center' }}>{children}</Typography>
}

/** Loading, failure and success of a query in one place. */
export function QueryView<T>({ query, children }: { query: UseQueryResult<T>; children: (data: T) => ReactNode }) {
  if (query.data !== undefined) return <>{children(query.data)}</>
  if (query.isError) {
    return (
      <Alert severity="error" action={<Button color="inherit" onClick={() => void query.refetch()}>Try again</Button>}>
        {query.error.message}
      </Alert>
    )
  }
  return <Box sx={{ display: 'grid', placeItems: 'center', py: 4 }}><CircularProgress aria-label="Loading" /></Box>
}

export function RiskChip({ risk, size = 'small' }: { risk: Risk; size?: 'small' | 'medium' }) {
  const { label, color } = RISK[risk.level]
  return <Chip size={size} label={label} color={color} variant={risk.level === 'EXTREME' ? 'filled' : 'outlined'} />
}

export function DifficultyChip({ difficulty }: { difficulty: Difficulty }) {
  return <Chip size="small" label={DIFFICULTY[difficulty]} />
}
