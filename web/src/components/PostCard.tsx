import { MessageCircle, Pencil, Trash2 } from 'lucide-react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Post } from '@/api/social'
import { publicNameOf } from '@/lib/accountNames'
import { useFormat } from '@/lib/format'
import { Avatar } from './Avatar'
import { ButtonLink } from './ButtonLink'
import { InstrumentTile } from './InstrumentTile'
import { Markdown } from './Markdown'
import { PostSplit } from './PostSplit'

const labelTones = {
  NEW: 'text-profit',
  INCREASED: 'text-profit',
  REDUCED: 'text-loss',
  SOLD: 'text-loss',
} as const

/** Posts from before accounts were shared one by one are of the whole portfolio */
const ofWhat = (post: Post, t: TFunction) => {
  if (!post.accountType || !post.broker) {
    return post.mine ? t('posts.ofYourPortfolio') : t('posts.ofTheirPortfolio', { name: post.author.displayName })
  }
  const account = publicNameOf(t, { accountType: post.accountType, broker: post.broker, accountName: post.accountName })
  if (post.mine) return t('posts.ofYourAccount', { account })
  return t('posts.ofTheirAccount', { name: post.author.displayName, account })
}

type Props = {
  post: Post
  /** On the post's own page the comments are below it, so there's no link to them */
  onItsPage?: boolean
}

/** A post about a trade: who, when, what it did to their portfolio in percent, and why */
export const PostCard = ({ post, onItsPage = false }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { author } = post
  const percent = (value: string | null) => (value === null ? '–' : format.share(Number(value) / 100))

  return (
    <article
      className="grid min-w-0 gap-3.5 rounded-2xl bg-card px-4 py-4 desktop:px-6 desktop:py-5"
      aria-labelledby={`post-${post.id}`}
      data-tour="social"
    >
      <header className="flex items-center gap-3">
        <Avatar name={author.displayName} handle={author.handle} />
        <div className="grid min-w-0 flex-1">
          <Link
            id={`post-${post.id}`}
            to={post.mine ? '/profile' : `/people/${author.handle}`}
            className="truncate font-semibold hover:underline"
          >
            {author.displayName}
          </Link>
          <span className="text-sm text-muted-foreground">
            <time dateTime={post.publishedAt}>{format.ago(post.publishedAt)}</time>
            {post.editedAt && ` · ${t('posts.edited')}`}
          </span>
        </div>
        <span className={`rounded-full bg-accent px-2.5 py-1 text-xs font-semibold ${labelTones[post.label]}`}>
          {t(`posts.label.${post.label}`)}
        </span>
      </header>
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1.5">
        <div className="flex min-w-0 items-center gap-3">
          <InstrumentTile id={post.instrumentId} name={post.instrumentName} />
          <span className="grid min-w-0">
            <span className="truncate font-semibold">{post.instrumentName}</span>
            {post.ticker && <span className="text-sm text-muted-foreground">{post.ticker}</span>}
          </span>
        </div>
        <p className="flex items-baseline gap-2">
          <span className="text-lg tabular-nums text-muted-foreground">{percent(post.percentBefore)}</span>
          <span className="text-muted-foreground" aria-label={t('posts.to')}>
            →
          </span>
          <span className="text-2xl font-semibold tabular-nums">{percent(post.percentAfter)}</span>
          <span className="text-sm text-muted-foreground">
            {ofWhat(post, t)}
          </span>
        </p>
      </div>
      {post.split.length > 0 && <PostSplit post={post} />}
      <Markdown text={post.body} />
      {(!onItsPage || post.mine) && (
        <footer className="-ml-3 flex flex-wrap gap-1">
          {!onItsPage && (
            <ButtonLink variant="ghost" className="text-primary" to={`/social/posts/${post.id}`}>
              <MessageCircle aria-hidden />
              {post.comments ? t('comments.count', { count: post.comments }) : t('comments.write')}
            </ButtonLink>
          )}
          {post.mine && (
            <>
              <ButtonLink variant="ghost" className="text-primary" to={`/social/posts/${post.id}/edit`}>
                <Pencil aria-hidden />
                {t('posts.edit')}
              </ButtonLink>
              <ButtonLink variant="ghost" className="text-primary" to={`/social/posts/${post.id}/delete`}>
                <Trash2 aria-hidden />
                {t('posts.delete')}
              </ButtonLink>
            </>
          )}
        </footer>
      )}
    </article>
  )
}

