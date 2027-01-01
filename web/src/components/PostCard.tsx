import { MessageCircle, Pencil, Trash2 } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Post } from '@/api/social'
import { useFormat } from '@/lib/format'
import { postAccount, postTitle } from '@/lib/posts'
import { Avatar } from './Avatar'
import { ButtonLink } from './ButtonLink'
import { Markdown } from './Markdown'
import { PostPrice } from './PostPrice'
import { TwoRings } from './TwoRings'

type Props = {
  post: Post
  /** On the post's own page the comments are below it, and its author can change it */
  onItsPage?: boolean
}

/** A post about a trade: who, what they did, why, and what it did to their account in percent */
export const PostCard = ({ post, onItsPage = false }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { author } = post
  const title = postTitle(post, t)
  const address = `/social/posts/${post.id}`

  return (
    <article
      className="grid min-w-0 content-start gap-3.5 px-4 py-4.5 desktop:px-7 desktop:py-5"
      aria-labelledby={`post-${post.id}`}
      data-tour="social"
    >
      <header className="flex items-center gap-3">
        <Avatar name={author.displayName} handle={author.handle} />
        <div className="grid min-w-0 flex-1 leading-snug">
          <Link to={post.mine ? '/profile' : `/people/${author.handle}`} className="truncate font-semibold hover:underline">
            {author.displayName}
          </Link>
          <span className="block truncate text-sm text-muted-foreground first-letter:uppercase">
            <time dateTime={post.publishedAt}>{format.ago(post.publishedAt)}</time>
            {`, ${t('posts.inAccount', { account: postAccount(post, t) })}`}
            {post.editedAt && `, ${t('posts.edited')}`}
          </span>
        </div>
        <span className="rounded-lg bg-secondary px-2.5 py-1 text-sm font-semibold whitespace-nowrap">{t(`posts.label.${post.label}`)}</span>
      </header>
      <h2 id={`post-${post.id}`} className="text-xl font-semibold tracking-tight break-words">
        {onItsPage ? (
          title
        ) : (
          <Link className="hover:underline" to={address}>
            {title}
          </Link>
        )}
      </h2>
      <div className="max-w-[62ch] text-soft">
        <Markdown text={post.body} />
      </div>
      <div className="@container">
        <div className="grid items-center gap-x-10 gap-y-3 @[34rem]:grid-cols-[auto_minmax(0,1fr)]">
          <TwoRings post={post} />
          <PostPrice post={post} />
        </div>
      </div>
      {!onItsPage && (
        <Link
          className="-my-1.5 inline-flex min-h-11 items-center gap-2 justify-self-start text-muted-foreground transition-colors hover:text-foreground desktop:min-h-9"
          to={address}
        >
          <MessageCircle size={18} aria-hidden />
          {post.comments ? t('comments.count', { count: post.comments }) : t('comments.write')}
        </Link>
      )}
      {onItsPage && post.mine && (
        <footer className="-mx-3 flex flex-wrap gap-1">
          <ButtonLink variant="plain" to={`${address}/edit`}>
            <Pencil aria-hidden />
            {t('posts.edit')}
          </ButtonLink>
          <ButtonLink variant="plain" to={`${address}/delete`}>
            <Trash2 aria-hidden />
            {t('posts.delete')}
          </ButtonLink>
        </footer>
      )}
    </article>
  )
}
