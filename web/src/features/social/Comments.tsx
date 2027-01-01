import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import {
  useComments,
  useDeleteComment,
  useEditComment,
  useProfile,
  useWriteComment,
  type Comment,
} from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Markdown } from '@/components/Markdown'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useFormat } from '@/lib/format'

/** The conversation under a post, the oldest first, and a box to add to it */
export const Comments = ({ postId }: { postId: string }) => {
  const { t } = useTranslation()
  const comments = useComments(postId)
  const count = comments.data?.length ?? 0

  return (
    <Panel title={count ? t('comments.count', { count }) : t('comments.title')}>
      <QueryState query={comments}>
        {(found) =>
          found.length ? (
            <ul className="grid gap-4" aria-label={t('comments.title')}>
              {found.map((comment) => (
                <CommentItem key={comment.id} comment={comment} />
              ))}
            </ul>
          ) : (
            <p className="text-muted-foreground">{t('comments.none')}</p>
          )
        }
      </QueryState>
      <WriteComment postId={postId} />
    </Panel>
  )
}

const CommentItem = ({ comment }: { comment: Comment }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [editing, setEditing] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const { author } = comment
  // A notification leads to its comment, which loads after the page opened
  const address = `comment-${comment.id}`
  const item = useRef<HTMLLIElement>(null)
  const led = useLocation().hash === `#${address}`
  useEffect(() => {
    if (led) item.current?.scrollIntoView({ block: 'center' })
  }, [led])

  return (
    <li id={address} ref={item} className="flex scroll-mt-18 gap-3">
      <Avatar name={author.displayName} handle={author.handle} />
      <div className="grid min-w-0 flex-1 gap-0.5">
        <p className="flex flex-wrap items-baseline gap-x-2">
          <Link to={comment.mine ? '/profile' : `/people/${author.handle}`} className="font-semibold hover:underline">
            {author.displayName}
          </Link>
          <span className="text-sm text-muted-foreground">
            <time dateTime={comment.writtenAt}>{format.ago(comment.writtenAt)}</time>
            {comment.editedAt && ` · ${t('posts.edited')}`}
          </span>
        </p>
        {editing ? (
          <EditComment comment={comment} onDone={() => setEditing(false)} />
        ) : (
          <>
            <div className="max-w-[62ch] text-soft">
              <Markdown text={comment.body} />
            </div>
            {(comment.mine || comment.canDelete) && (
              <div className="-ml-2.5 flex gap-1">
                {comment.mine && (
                  <Button variant="plain" size="sm" onClick={() => setEditing(true)}>
                    {t('posts.edit')}
                  </Button>
                )}
                <Button
                  variant="plain"
                  size="sm"
                  aria-label={t('comments.deleteOf', { name: author.displayName })}
                  onClick={() => setDeleting(true)}
                >
                  {t('posts.delete')}
                </Button>
              </div>
            )}
          </>
        )}
      </div>
      {deleting && <DeleteComment comment={comment} onClose={() => setDeleting(false)} />}
    </li>
  )
}

const longest = 2000
// Grows with what's written in it
const field = 'field-sizing-content min-h-11 w-full min-w-0 flex-1 rounded-lg border border-input bg-transparent px-3.5 py-2.5'

const WriteComment = ({ postId }: { postId: string }) => {
  const { t } = useTranslation()
  const profile = useProfile().data
  const [body, setBody] = useState('')
  const write = useWriteComment(postId)
  if (!profile) return null

  const submit = (event: FormEvent) => {
    event.preventDefault()
    write.mutate(body, { onSuccess: () => setBody('') })
  }

  return (
    <form className="grid gap-2 pt-1" onSubmit={submit}>
      <div className="flex items-start gap-3">
        <Avatar name={profile.displayName} handle={profile.handle} />
        <textarea
          rows={1}
          maxLength={longest}
          value={body}
          aria-label={t('comments.label')}
          placeholder={t('comments.placeholder')}
          onChange={(event) => setBody(event.target.value)}
          className={field}
        />
        <Button type="submit" className="desktop:h-11" disabled={write.isPending || !body.trim()}>
          {t('comments.send')}
        </Button>
      </div>
      <ErrorMessage error={write.error} />
    </form>
  )
}

const EditComment = ({ comment, onDone }: { comment: Comment; onDone: () => void }) => {
  const { t } = useTranslation()
  const [body, setBody] = useState(comment.body)
  const edit = useEditComment()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    edit.mutate({ id: comment.id, body }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-2" onSubmit={submit}>
      <textarea
        rows={2}
        maxLength={longest}
        value={body}
        aria-label={t('comments.editLabel')}
        onChange={(event) => setBody(event.target.value)}
        className={field}
      />
      <ErrorMessage error={edit.error} />
      <div className="flex gap-2">
        <Button type="submit" size="sm" disabled={edit.isPending || !body.trim()}>
          {t('posts.save')}
        </Button>
        <Button type="button" size="sm" variant="plain" onClick={onDone}>
          {t('window.cancel')}
        </Button>
      </div>
    </form>
  )
}

/** Gone for everyone, so it's asked first */
const DeleteComment = ({ comment, onClose }: { comment: Comment; onClose: () => void }) => {
  const { t } = useTranslation()
  const remove = useDeleteComment()
  return (
    <Window
      title={t('comments.deleteTitle')}
      description={comment.mine ? undefined : t('comments.deleteTheirs')}
      onClose={onClose}
    >
      <ErrorMessage error={remove.error} />
      <WindowActions onCancel={onClose}>
        <Button
          variant="destructive"
          disabled={remove.isPending}
          onClick={() => remove.mutate(comment.id, { onSuccess: onClose })}
        >
          {t('posts.delete')}
        </Button>
      </WindowActions>
    </Window>
  )
}
