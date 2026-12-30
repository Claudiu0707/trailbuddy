import { Button } from '@mui/material'
import { api } from '../api/client'
import type { BuddyRequest } from '../api/types'
import { useAction } from '../hooks'
import { timeAgo } from '../labels'
import { UserRow } from './common'

export function IncomingRequest({ request }: { request: BuddyRequest }) {
  const respond = useAction((answer: 'accept' | 'deny') => api.post(`/buddies/requests/${request.id}/${answer}`), ['buddies', 'profile', 'feed', 'people'])
  return (
    <UserRow user={request.user} detail={timeAgo(request.createdAt)}>
      <Button size="small" variant="contained" disabled={respond.isPending} onClick={() => respond.mutate('accept')}>Accept</Button>
      <Button size="small" disabled={respond.isPending} onClick={() => respond.mutate('deny')}>Decline</Button>
    </UserRow>
  )
}
