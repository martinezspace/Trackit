import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useNavigate, useParams } from 'react-router'
import { useDeletePost, useEditPost, usePost, type Post } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PostCard } from '@/components/PostCard'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { Comments } from './Comments'
import { PostEditor } from './PostEditor'

/** One post on its own page, where the author changes or deletes it */
export const PostPage = () => {
  const { t } = useTranslation()
  const id = useParams().id!
  const post = usePost(id)
  return (
    <Page title={t('posts.title')} back={{ to: '/social', text: t('nav.social') }}>
      <div className="grid max-w-[860px] gap-4">
        <QueryState query={post}>
          {(found) => (
            <>
              <PostCard post={found} onItsPage />
              <Comments postId={found.id} />
            </>
          )}
        </QueryState>
      </div>
      <LogoCredit always />
      <Outlet />
    </Page>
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
      <Button type="submit" className="justify-self-start" disabled={edit.isPending || !body.trim()}>
        {t('posts.save')}
      </Button>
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
      <div className="flex flex-wrap gap-2.5">
        <Button
          variant="destructive"
          disabled={remove.isPending}
          onClick={() =>
            remove.mutate(id, { onSuccess: () => navigate('/social', { state: { confirmation: t('posts.deleted') } }) })
          }
        >
          {t('posts.delete')}
        </Button>
        <Button variant="outline" onClick={close}>
          {t('people.cancel')}
        </Button>
      </div>
    </Window>
  )
}
