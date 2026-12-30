import { Box, Button, Card, CardContent, Chip, Stack, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Me, Profile } from '../api/types'
import { QueryView, UserAvatar } from '../components/common'
import { FormDialog } from '../components/dialogs'
import { ImageField } from '../components/ImageField'
import { PersonActions } from '../components/PersonActions'
import { SanctionDialog } from '../components/SanctionDialog'
import { useAction } from '../hooks'
import { formatDate } from '../labels'
import { useSession } from '../session'

function EditProfile({ me, onClose }: { me: Me; onClose: () => void }) {
  const { setMe } = useSession()
  const [form, setForm] = useState({ displayName: me.displayName, bio: me.bio ?? '', homeLocation: me.homeLocation ?? '', avatarUrl: me.avatarUrl })
  const save = useAction(() => api.put<Me>('/users/me', form), ['profile', 'feed'], { success: 'Profile saved', onSuccess: (updated) => { setMe(updated); onClose() } })
  return (
    <FormDialog title="Edit profile" submit="Save" pending={save.isPending} onClose={onClose} onSubmit={() => save.mutate()}>
      <ImageField value={form.avatarUrl} onChange={(avatarUrl) => setForm({ ...form, avatarUrl })} />
      <TextField required label="Name" value={form.displayName} onChange={(e) => setForm({ ...form, displayName: e.target.value })} slotProps={{ htmlInput: { maxLength: 80 } }} />
      <TextField label="Where you live" value={form.homeLocation} onChange={(e) => setForm({ ...form, homeLocation: e.target.value })} slotProps={{ htmlInput: { maxLength: 120 } }} />
      <TextField label="About you" multiline minRows={3} value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} slotProps={{ htmlInput: { maxLength: 500 } }} />
    </FormDialog>
  )
}

export default function ProfilePage() {
  const { username } = useParams()
  const { me, canWrite, isModerator } = useSession()
  const navigate = useNavigate()
  const [dialog, setDialog] = useState<'edit' | 'moderate' | null>(null)
  const query = useQuery({ queryKey: ['profile', username], queryFn: () => api.get<Profile>(`/users/${username}`) })
  const block = useAction(() => api.post(`/blocks/${username}`), ['buddies', 'people', 'feed', 'post', 'comments'], { success: 'Blocked. You no longer see each other.', onSuccess: () => navigate('/buddies') })
  return (
    <Box sx={{ maxWidth: 720 }}>
      <QueryView query={query}>
        {(p) => (
          <Card><CardContent>
            <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
              <UserAvatar user={p.user} size={80} />
              <Box sx={{ minWidth: 0 }}>
                <Typography variant="h4" component="h1">{p.user.displayName}</Typography>
                <Typography color="text.secondary">@{p.user.username}{p.homeLocation && `, ${p.homeLocation}`}</Typography>
                <Typography variant="body2" color="text.secondary">Member since {formatDate(p.memberSince)}</Typography>
                {p.role && <Stack direction="row" spacing={1} sx={{ mt: 1 }}><Chip size="small" label={p.role.toLowerCase()} /><Chip size="small" label={p.accountStatus?.toLowerCase().replace('_', ' ')} /></Stack>}
              </Box>
            </Stack>
            {p.bio && <Typography sx={{ my: 2, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{p.bio}</Typography>}
            <Stack direction="row" spacing={1} sx={{ mt: 2 }}>
              <PersonActions profile={p} />
              {p.relation === 'SELF' && canWrite && <Button variant="outlined" onClick={() => setDialog('edit')}>Edit profile</Button>}
              {p.relation !== 'SELF' && <Button size="small" color="error" onClick={() => window.confirm(`Block ${p.user.displayName}? You will not see each other's posts and stop being buddies.`) && block.mutate()}>Block</Button>}
              {p.relation !== 'SELF' && isModerator && <Button size="small" color="error" onClick={() => setDialog('moderate')}>Moderate</Button>}
            </Stack>
            {dialog === 'edit' && me && <EditProfile me={me} onClose={() => setDialog(null)} />}
            {dialog === 'moderate' && <SanctionDialog user={p.user} onClose={() => setDialog(null)} />}
          </CardContent></Card>
        )}
      </QueryView>
    </Box>
  )
}
