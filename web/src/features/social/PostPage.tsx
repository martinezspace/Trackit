import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useNavigate, useParams } from 'react-router'
import { useDeletePost, useEditPost, usePost, type Post } from '@/api/social'
import { BackBar } from '@/components/BackBar'
import { ErrorMessage } from '@/components/ErrorMessage'
import { HoldingShares } from '@/components/HoldingShares'
import { LogoCredit } from '@/components/LogoCredit'
import { PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PostCard } from '@/components/PostCard'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { postAccount, postTitle } from '@/lib/posts'
import { Comments } from './Comments'
import { PostEditor } from './PostEditor'

/** One post with its comments, and what the whole account looks like after the trade when the author shows it */
export const PostPage = () => {
  const { t } = useTranslation()
  const id = useParams().id!
  const post = usePost(id)
  return (
    <>
      <PageTitle>{post.data ? postTitle(post.data, t) : t('posts.title')}</PageTitle>
      <BackBar to="/social" text={t('posts.title')} />
      {post.data ? (
        <div className="cells beside:grid-cols-[minmax(0,17fr)_minmax(0,10fr)]">
          <div className="divide-y">
            <PostCard post={post.data} onItsPage />
            <Comments postId={post.data.id} />
          </div>
          <div className="divide-y">
            <AccountAfter post={post.data} />
            <Panel title={t('posts.aboutNumbers')}>
              <p className="text-muted-foreground">{t('posts.aboutNumbersText')}</p>
            </Panel>
          </div>
        </div>
      ) : (
        <div className="px-4 py-5 desktop:px-7">
          <QueryState query={post}>{() => null}</QueryState>
        </div>
      )}
      <LogoCredit always />
      <Outlet />
    </>
  )
}

const AccountAfter = ({ post }: { post: Post }) => {
  const { t } = useTranslation()
  const held = post.split.filter(({ percentAfter }) => Number(percentAfter ?? 0) > 0)
  if (!held.length) return null
  const account = postAccount(post, t)
  const title = post.mine ? t('posts.yoursAfter', { account }) : t('posts.theirsAfter', { account, name: post.author.displayName })
  return (
    <Panel title={title}>
      <HoldingShares
        label={title}
        holdings={held
          .map(({ instrumentId, name, ticker, percentAfter }) => ({ id: instrumentId, name, ticker, share: Number(percentAfter) / 100 }))
          .toSorted((a, b) => b.share - a.share)}
      />
    </Panel>
  )
}

const useClose = () => {
  const navigate = useNavigate()
  const id = useParams().id!
  return () => navigate(`/social/posts/${id}`, { preventScrollReset: true })
}

export const EditPostWindow = () => {
  const { t } = useTranslation()
  const post = usePost(useParams().id!)
  const close = useClose()
  return (
    <Window title={t('posts.editTitle')} onClose={close}>
      <QueryState query={post}>{(found) => <Edit post={found} onDone={close} />}</QueryState>
    </Window>
  )
}

const Edit = ({ post, onDone }: { post: Post; onDone: () => void }) => {
  const { t } = useTranslation()
  const [body, setBody] = useState(post.body)
  const edit = useEditPost()
  const submit = (event: FormEvent) => {
    event.preventDefault()
    edit.mutate({ id: post.id, body }, { onSuccess: onDone })
  }
  return (
    <form className="grid gap-4" onSubmit={submit}>
      <PostEditor value={body} onChange={setBody} />
      <ErrorMessage error={edit.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={edit.isPending || !body.trim()}>
          {t('posts.save')}
        </Button>
      </WindowActions>
    </form>
  )
}

/** Deleting can't be undone, so it's asked first */
export const DeletePostWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const id = useParams().id!
  const close = useClose()
  const remove = useDeletePost()
  return (
    <Window title={t('posts.deleteTitle')} description={t('posts.deleteText')} onClose={close}>
      <ErrorMessage error={remove.error} />
      <WindowActions onCancel={close}>
        <Button
          variant="destructive"
          disabled={remove.isPending}
          onClick={() =>
            remove.mutate(id, { onSuccess: () => navigate('/social', { state: { confirmation: t('posts.deleted') } }) })
          }
        >
          {t('posts.delete')}
        </Button>
      </WindowActions>
    </Window>
  )
}
