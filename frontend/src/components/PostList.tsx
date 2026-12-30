import { Button, Stack } from '@mui/material'
import { useInfiniteQuery } from '@tanstack/react-query'
import { api } from '../api/client'
import type { Page, Post } from '../api/types'
import { Empty, QueryView } from './common'
import { PostCard } from './PostCard'

export function PostList({ tab, empty }: { tab: 'buddies' | 'public' | 'blogs'; empty: string }) {
  const query = useInfiniteQuery({
    queryKey: ['feed', tab], initialPageParam: 0,
    queryFn: ({ pageParam }) => api.get<Page<Post>>('/feed', { tab, page: pageParam }),
    getNextPageParam: (last) => (last.hasMore ? last.page + 1 : undefined),
  })
  return (
    <QueryView query={query}>
      {(data) => {
        // A new post shifts the pages, so the same one can arrive twice.
        const posts = [...new Map(data.pages.flatMap((p) => p.items).map((p) => [p.id, p])).values()]
        return (
          <Stack spacing={2}>
            {posts.length === 0 && <Empty>{empty}</Empty>}
            {posts.map((p) => <PostCard key={p.id} post={p} />)}
            {query.hasNextPage && <Button loading={query.isFetchingNextPage} onClick={() => void query.fetchNextPage()}>Show more</Button>}
          </Stack>
        )
      }}
    </QueryView>
  )
}
