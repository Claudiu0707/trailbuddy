import { Button } from '@mui/material'
import { api } from '../api/client'
import type { Profile } from '../api/types'
import { useAction } from '../hooks'
import { useSession } from '../session'

const REFRESH = ['buddies', 'profile', 'people', 'feed']

export function PersonActions({ profile }: { profile: Profile }) {
  const { canWrite } = useSession()
  const { username } = profile.user
  const post = useAction((path: string) => api.post(path), REFRESH)
  const remove = useAction(() => api.delete(`/buddies/${username}`), REFRESH)
  const busy = post.isPending || remove.isPending || !canWrite
  switch (profile.relation) {
    case 'SELF': return null
    case 'BUDDIES': return <Button size="small" disabled={remove.isPending} onClick={() => window.confirm(`Remove ${profile.user.displayName} from your trail buddies?`) && remove.mutate()}>Remove buddy</Button>
    case 'REQUEST_SENT': return <Button size="small" disabled={post.isPending} onClick={() => post.mutate(`/buddies/requests/${profile.requestId}/cancel`)}>Cancel request</Button>
    case 'REQUEST_RECEIVED': return <Button size="small" variant="contained" disabled={busy} onClick={() => post.mutate(`/buddies/requests/${profile.requestId}/accept`)}>Accept request</Button>
    default: return <Button size="small" variant="contained" disabled={busy} onClick={() => post.mutate(`/buddies/requests/${username}`)}>Add buddy</Button>
  }
}
