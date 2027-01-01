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
  if (!posts.data) return <div className="px-4 py-4.5 desktop:px-7 desktop:py-5"><QueryState query={posts}>{() => null}</QueryState></div>

  const all = posts.data.pages.flatMap((page) => page.posts)
  if (!all.length) return <div className="px-4 py-4.5 desktop:px-7 desktop:py-5">{empty}</div>
  return (
    <>
      <div className="divide-y" role="feed" aria-label={label} aria-busy={posts.isFetching}>
        {all.map((post) => (
          <PostCard key={post.id} post={post} />
        ))}
      </div>
      {posts.hasNextPage && (
        <div className="border-t px-4 py-4 text-center desktop:px-7">
          <Button variant="outline" disabled={posts.isFetchingNextPage} onClick={() => posts.fetchNextPage()}>
            {t('posts.older')}
          </Button>
        </div>
      )}
    </>
  )
}
