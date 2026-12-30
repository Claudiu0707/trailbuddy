import { Box } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Post } from '../api/types'
import { QueryView } from '../components/common'
import { PostCard } from '../components/PostCard'

export default function PostPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const query = useQuery({ queryKey: ['post', id], queryFn: () => api.get<Post>(`/posts/${id}`) })
  return <Box sx={{ maxWidth: 820 }}><QueryView query={query}>{(post) => <PostCard post={post} full onDeleted={() => navigate('/')} />}</QueryView></Box>
}
