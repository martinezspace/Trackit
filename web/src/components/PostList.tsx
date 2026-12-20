import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { Post } from '@/api/social'
import { PostCard } from './PostCard'
import { QueryState } from './QueryState'
import { Button } from './ui/button'

type Props = {
  posts: UseInfiniteQueryResult<InfiniteData<{ posts: Post[]; older: string | null }>>
  /** Said when there are none */
  empty: ReactNode
  label: string
}

/** Posts, the newest first, with a button for older ones */
export const PostList = ({ posts, empty, label }: Props) => {
  const { t } = useTranslation()
  return (
    <QueryState query={posts}>
      {(loaded) => {
        const all = loaded.pages.flatMap((page) => page.posts)
        if (!all.length) return <div className="rounded-2xl bg-card px-4 py-5 desktop:px-6">{empty}</div>
        return (
          <div className="grid gap-3.5 desktop:gap-4">
            <div className="grid gap-3.5 desktop:gap-4" role="feed" aria-label={label} aria-busy={posts.isFetching}>
              {all.map((post) => (
                <PostCard key={post.id} post={post} />
              ))}
            </div>
            {posts.hasNextPage && (
              <Button
                variant="outline"
                className="justify-self-center"
                disabled={posts.isFetchingNextPage}
                onClick={() => posts.fetchNextPage()}
              >
                {t('posts.older')}
              </Button>
            )}
          </div>
        )
      }}
    </QueryState>
  )
}
