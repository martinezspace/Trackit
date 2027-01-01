import type { TFunction } from 'i18next'
import type { Post } from '@/api/social'
import { publicNameOf } from './accountNames'

/** What happened, such as "Bought more Norvik Robotics" */
export const postTitle = (post: Pick<Post, 'label' | 'instrumentName'>, t: TFunction) =>
  t(`posts.headline.${post.label}`, { name: post.instrumentName })

/** The account as followers know it. Posts from before accounts were shared one by one are of the whole portfolio. */
export const postAccount = (post: Pick<Post, 'accountType' | 'broker' | 'accountName'>, t: TFunction) =>
  post.accountType && post.broker
    ? publicNameOf(t, { accountType: post.accountType, broker: post.broker, accountName: post.accountName })
    : t('posts.wholePortfolio')

/** What the author did, in the words of the user's own trades */
export const sideOf = ({ side }: Pick<Post, 'side'>) => (side === 'SELL' ? 'SELL' : 'BUY')
