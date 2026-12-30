import ChatBubbleOutlined from '@mui/icons-material/ChatBubbleOutlineOutlined'
import Favorite from '@mui/icons-material/Favorite'
import FavoriteBorder from '@mui/icons-material/FavoriteBorder'
import Terrain from '@mui/icons-material/Terrain'
import { Box, Button, Card, CardContent, Chip, Link, Stack, TextField, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link as RouterLink } from 'react-router-dom'
import { api } from '../api/client'
import type { Comment, Page, Post } from '../api/types'
import { useAction } from '../hooks'
import { timeAgo, VISIBILITY } from '../labels'
import { useSession } from '../session'
import { Empty, QueryView, UserAvatar, UserLink } from './common'

export function Comments({ url, deleteUrl, refresh, ownerId }: { url: string; deleteUrl: (id: number) => string; refresh: string[]; ownerId?: number }) {
  const { me, canWrite, isModerator } = useSession()
  const [body, setBody] = useState('')
  const query = useQuery({ queryKey: ['comments', url], queryFn: () => api.get<Page<Comment>>(url, { size: 100 }) })
  const add = useAction(() => api.post(url, { body }), ['comments', ...refresh], { onSuccess: () => setBody('') })
  const remove = useAction((id: number) => api.delete(deleteUrl(id)), ['comments', ...refresh])
  return (
    <Stack spacing={1.5}>
      <QueryView query={query}>
        {(page) => page.items.length === 0 ? <Empty>No comments yet.</Empty> : [...page.items].sort((a, b) => a.id - b.id).map((c) => (
          <Stack key={c.id} direction="row" spacing={1}>
            <UserAvatar user={c.author} size={30} />
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography variant="body2"><UserLink user={c.author} /> <Box component="span" sx={{ color: 'text.secondary' }}>{timeAgo(c.createdAt)}</Box></Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{c.body}</Typography>
            </Box>
            {me && (me.id === c.author.id || me.id === ownerId || isModerator) && (
              <Button size="small" color="inherit" onClick={() => remove.mutate(c.id)}>Delete</Button>
            )}
          </Stack>
        ))}
      </QueryView>
      {canWrite && (
        <Stack direction="row" spacing={1} component="form" onSubmit={(e) => { e.preventDefault(); if (body.trim()) add.mutate() }}>
          <TextField label="Write a comment" value={body} onChange={(e) => setBody(e.target.value)} slotProps={{ htmlInput: { maxLength: 2000 } }} />
          <Button type="submit" variant="contained" disabled={!body.trim()} loading={add.isPending}>Send</Button>
        </Stack>
      )}
    </Stack>
  )
}

/** Small safe subset of Markdown: headings, bullet lists and paragraphs. Rendered as elements, never as HTML. */
function Prose({ text }: { text: string }) {
  return text.split(/\n{2,}/).map((block, i) => {
    const heading = /^#{1,3}\s+(.*)$/.exec(block)
    if (heading) return <Typography key={i} variant="h5" component="h2" sx={{ mt: 3, mb: 1 }}>{heading[1]}</Typography>
    const lines = block.split('\n')
    if (lines.every((l) => /^[-*]\s/.test(l))) return <ul key={i}>{lines.map((l, j) => <li key={j}>{l.slice(2)}</li>)}</ul>
    return <Typography key={i} sx={{ mb: 2, whiteSpace: 'pre-wrap', lineHeight: 1.65 }}>{block}</Typography>
  })
}

export function PostCard({ post, full = false, onDeleted }: { post: Post; full?: boolean; onDeleted?: () => void }) {
  const { me, canWrite, isModerator } = useSession()
  const [open, setOpen] = useState(full)
  const refresh = ['feed', 'post']
  const like = useAction(() => (post.likedByMe ? api.delete(`/posts/${post.id}/like`) : api.post(`/posts/${post.id}/like`)), refresh)
  const remove = useAction(() => api.delete(`/posts/${post.id}`), refresh, { success: 'Post deleted', onSuccess: onDeleted })
  const moderate = useAction((reason: string) => api.post(`/moderation/posts/${post.id}/remove`, { reason }), refresh, { success: 'Post removed', onSuccess: onDeleted })
  const mine = me?.id === post.author.id
  return (
    <Card component="article">
      {post.imageUrl && <Box component="img" src={post.imageUrl} alt="" loading="lazy" sx={{ width: '100%', maxHeight: full ? 460 : 340, objectFit: 'cover', display: 'block' }} />}
      <CardContent>
        <Stack direction="row" spacing={1.5} sx={{ mb: 1.5, alignItems: 'center' }}>
          <UserAvatar user={post.author} />
          <Box sx={{ flex: 1 }}>
            <UserLink user={post.author} />
            <Typography variant="body2" color="text.secondary">
              {timeAgo(post.createdAt)}{post.visibility !== 'PUBLIC' && `, visible to ${VISIBILITY[post.visibility].toLowerCase()}`}
            </Typography>
          </Box>
          {post.type === 'BLOG' && <Chip size="small" label="Blog" />}
        </Stack>
        {post.title && (full
          ? <Typography variant="h4" component="h1" gutterBottom>{post.title}</Typography>
          : <Typography variant="h5" component="h2" gutterBottom><Link component={RouterLink} to={`/posts/${post.id}`} color="inherit" underline="hover">{post.title}</Link></Typography>)}
        {post.summary && <Typography color="text.secondary" sx={{ mb: 1 }}>{post.summary}</Typography>}
        {post.body && <Typography sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{post.body}</Typography>}
        {full && post.content && <Prose text={post.content} />}
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.75, mt: 1 }}>
          {post.trailId && <Chip size="small" icon={<Terrain />} label={post.trailName} component={RouterLink} to={`/trails/${post.trailId}`} clickable />}
          {post.tags.map((t) => <Chip key={t} size="small" variant="outlined" label={`#${t}`} />)}
        </Stack>
        <Stack direction="row" spacing={1} sx={{ mt: 1.5 }}>
          <Button size="small" disabled={!canWrite || like.isPending} aria-pressed={post.likedByMe} startIcon={post.likedByMe ? <Favorite /> : <FavoriteBorder />} onClick={() => like.mutate()}>
            {post.likeCount} {post.likeCount === 1 ? 'like' : 'likes'}
          </Button>
          <Button size="small" startIcon={<ChatBubbleOutlined />} aria-expanded={open} onClick={() => setOpen(!open)}>
            {post.commentCount} {post.commentCount === 1 ? 'comment' : 'comments'}
          </Button>
          <Box sx={{ flex: 1 }} />
          {mine && <Button size="small" color="error" onClick={() => window.confirm('Delete this post?') && remove.mutate()}>Delete</Button>}
          {!mine && isModerator && (
            <Button size="small" color="error" onClick={() => { const reason = window.prompt('Why are you removing this post? The author will see this.'); if (reason?.trim()) moderate.mutate(reason.trim()) }}>Remove</Button>
          )}
        </Stack>
        {open && <Box sx={{ mt: 2 }}><Comments url={`/posts/${post.id}/comments`} deleteUrl={(id) => `/comments/${id}`} refresh={refresh} ownerId={post.author.id} /></Box>}
      </CardContent>
    </Card>
  )
}
