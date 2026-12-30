import { Box, Button, Card, List, ListItemButton, ListItemText } from '@mui/material'
import { useNavigate } from 'react-router-dom'
import { api } from '../api/client'
import type { Notification } from '../api/types'
import { Empty, PageHeader, QueryView } from '../components/common'
import { useAction, useNotifications } from '../hooks'
import { timeAgo } from '../labels'

function target(n: Notification) {
  switch (n.referenceType) {
    case 'ADVENTURE': return `/adventures/${n.referenceId}`
    case 'BUDDY_REQUEST': return '/buddies'
    case 'MODERATION_ACTION': return '/account/decisions'
    default: return n.actor ? `/users/${n.actor.username}` : null
  }
}

export default function NotificationsPage() {
  const navigate = useNavigate()
  const query = useNotifications(100)
  const read = useAction((id: number) => api.post(`/notifications/${id}/read`), ['notifications'])
  const readAll = useAction(() => api.post('/notifications/read-all'), ['notifications'])
  return (
    <Box sx={{ maxWidth: 720 }}>
      <PageHeader title="Notifications">{(query.data?.unread ?? 0) > 0 && <Button onClick={() => readAll.mutate()}>Mark all as read</Button>}</PageHeader>
      <QueryView query={query}>
        {({ page }) => page.items.length === 0 ? <Empty>Nothing here yet.</Empty> : (
          <Card><List disablePadding>
            {page.items.map((n) => (
              <ListItemButton key={n.id} divider sx={{ bgcolor: n.read ? undefined : 'action.selected' }} onClick={() => { if (!n.read) read.mutate(n.id); const to = target(n); if (to) navigate(to) }}>
                <ListItemText primary={n.message} secondary={`${timeAgo(n.createdAt)}${n.read ? '' : ', unread'}`} slotProps={{ primary: { sx: { fontWeight: n.read ? 400 : 650 } } }} />
              </ListItemButton>
            ))}
          </List></Card>
        )}
      </QueryView>
    </Box>
  )
}
