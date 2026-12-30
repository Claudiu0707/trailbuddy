import { Box } from '@mui/material'
import { PageHeader } from '../components/common'
import { PostList } from '../components/PostList'

export default function BlogsPage() {
  return (
    <Box sx={{ maxWidth: 820 }}>
      <PageHeader title="Blogs" subtitle="Longer stories, trip reports and advice" />
      <PostList tab="blogs" empty="No blog posts yet." />
    </Box>
  )
}
