import {
  keepPreviousData,
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from '@tanstack/react-query'
import type { components } from './social.schema'
import { ApiError, socialApi } from './client'
import { usePeriod } from '@/lib/choices'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf } from '@/lib/period'

export type Profile = components['schemas']['ProfileResponseDTO']
export type Sharing = components['schemas']['SharingResponseDTO']
export type ProfileChange = components['schemas']['ProfileUpdateDTO']
export type Person = components['schemas']['PersonResponseDTO']
export type PersonPage = components['schemas']['PersonPageResponseDTO']
export type PersonNumbers = components['schemas']['PersonNumbersResponseDTO']
export type Post = components['schemas']['PostResponseDTO']
export type PostShare = components['schemas']['PostShareResponseDTO']
export type OfferedTrade = components['schemas']['OfferedTradeResponseDTO']
export type Suggestion = components['schemas']['SuggestionResponseDTO']
export type Comment = components['schemas']['CommentResponseDTO']
export type SharedAccount = components['schemas']['SharedAccountResponseDTO']
export type Notification = components['schemas']['NotificationResponseDTO']
export type AccountNumbers = components['schemas']['AccountNumbersResponseDTO']
/** Without a partner or an invitation these are null, which the generated types can't say about an object */
export type Household = Omit<components['schemas']['HouseholdResponseDTO'], 'partner' | 'invited' | 'sharing'> & {
  partner: Person | null
  invited: Person | null
  /** What the user shares with the partner, or with the one they invited */
  sharing: HouseholdSharing
}

export type HouseholdLevel = NonNullable<components['schemas']['HouseholdAccountDTO']['level']>
/** What a partner sees. An account that isn't listed isn't shared. */
export type HouseholdSharing = { followerView: boolean; accounts: { accountId: string; level: HouseholdLevel }[] }

/** Everything that comes from social-service */
export const socialKey = ['social']
/** The partner and everything the two share */
export const householdKey = [...socialKey, 'household']
const profileKey = [...socialKey, 'profile']

/** The user's own profile, or null before they've made one */
export const useProfile = () => {
  return useQuery({
    queryKey: profileKey,
    queryFn: async () => {
      try {
        const { data } = await socialApi.GET('/api/profile')
        return data!
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) return null
        throw error
      }
    },
  })
}

/** Makes the profile the first time, and changes it after */
export const useSaveProfile = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (change: ProfileChange) => {
      const { data } = await socialApi.PUT('/api/profile', { body: change })
      return data!
    },
    onSuccess: (profile) => queryClient.setQueryData(profileKey, profile),
  })
}

/** Turns one or more of what followers see on or off */
export const useUpdateSharing = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (change: Partial<Sharing>) => {
      const { data } = await socialApi.PATCH('/api/profile/sharing', {
        body: change,
      })
      return data!
    },
    onSuccess: (profile) => queryClient.setQueryData(profileKey, profile),
  })
}

/** What's offered to post about changes with the accounts shared, so the rest of social is asked again */
const afterSharing = async (queryClient: QueryClient, profile: Profile) => {
  queryClient.setQueryData(profileKey, profile)
  await queryClient.invalidateQueries({ queryKey: socialKey, predicate: ({ queryKey }) => queryKey[1] !== 'profile' })
}

/**
 * Shares an investment account with followers, or renames one that's shared. It changes what's offered to post about
 * too, so everything social is asked again.
 */
export const useShareAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ accountId, publicName }: { accountId: string; publicName: string | null }) => {
      const { data } = await socialApi.PUT('/api/profile/accounts/{accountId}', {
        params: { path: { accountId } },
        body: { publicName },
      })
      return data!
    },
    onSuccess: (profile) => afterSharing(queryClient, profile),
  })
}

export const useStopSharingAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (accountId: string) => {
      const { data } = await socialApi.DELETE('/api/profile/accounts/{accountId}', {
        params: { path: { accountId } },
      })
      return data!
    },
    onSuccess: (profile) => afterSharing(queryClient, profile),
  })
}

/** Someone's page by handle, or null when nobody has it or either of the two blocked the other */
export const usePerson = (handle: string) => {
  return useQuery({
    queryKey: [...socialKey, 'person', handle.toLowerCase()],
    queryFn: async () => {
      try {
        const { data } = await socialApi.GET('/api/people/{handle}', { params: { path: { handle } } })
        return data!
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) return null
        throw error
      }
    },
  })
}

/** People whose handle starts with the text or whose name contains it. Nothing is asked for under 2 letters. */
export const usePeopleSearch = (query: string) => {
  const text = query.trim()
  return useQuery({
    queryKey: [...socialKey, 'search', text.toLowerCase()],
    enabled: text.replace(/^@/, '').length >= 2,
    // The list stays while the next letter is looked up, so it doesn't flicker
    placeholderData: keepPreviousData,
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/people', { params: { query: { query: text } } })
      return data!
    },
  })
}

/** The user's followers, everyone they follow or asked to, requests waiting for them, or whom they blocked */
export type PeopleList = 'followers' | 'following' | 'requests' | 'blocked'

const listPaths = {
  followers: '/api/followers',
  following: '/api/following',
  requests: '/api/follow-requests',
  blocked: '/api/blocks',
} as const

export const usePeople = (list: PeopleList) => {
  return useQuery({
    queryKey: [...socialKey, 'list', list],
    queryFn: async () => {
      const { data } = await socialApi.GET(listPaths[list])
      return data!
    },
  })
}

/** The user's partner, whom they invited, and who invited them */
export const useHousehold = () => {
  return useQuery({
    queryKey: householdKey,
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/household')
      return data as Household
    },
  })
}

/** Everything that can be done about someone else. Each one changes nothing when it's done twice. */
export type PersonAction =
  | 'follow'
  | 'unfollow'
  | 'accept'
  | 'decline'
  | 'removeFollower'
  | 'block'
  | 'unblock'
  | 'invitePartner'
  | 'acceptPartner'
  /** Withdraws the user's invitation, or declines theirs */
  | 'removeInvitation'
  | 'endHousehold'

const send = async (action: PersonAction, id: string, sharing?: HouseholdSharing) => {
  switch (action) {
    case 'follow':
      return socialApi.POST('/api/follows/{otherId}', { params: { path: { otherId: id } } })
    case 'unfollow':
      return socialApi.DELETE('/api/follows/{otherId}', { params: { path: { otherId: id } } })
    case 'accept':
      return socialApi.POST('/api/follow-requests/{followerId}/accept', { params: { path: { followerId: id } } })
    case 'decline':
      return socialApi.DELETE('/api/follow-requests/{followerId}', { params: { path: { followerId: id } } })
    case 'removeFollower':
      return socialApi.DELETE('/api/followers/{followerId}', { params: { path: { followerId: id } } })
    case 'block':
      return socialApi.PUT('/api/blocks/{otherId}', { params: { path: { otherId: id } } })
    case 'unblock':
      return socialApi.DELETE('/api/blocks/{otherId}', { params: { path: { otherId: id } } })
    case 'invitePartner':
      return socialApi.POST('/api/partner-invitations/{otherId}', { params: { path: { otherId: id } }, body: sharing })
    case 'acceptPartner':
      return socialApi.POST('/api/partner-invitations/{inviterId}/accept', {
        params: { path: { inviterId: id } },
        body: sharing,
      })
    case 'removeInvitation':
      return socialApi.DELETE('/api/partner-invitations/{otherId}', { params: { path: { otherId: id } } })
    case 'endHousehold':
      return socialApi.DELETE('/api/household')
  }
}

/** Follows, answers, removes or blocks someone, then asks again for everything social, since counts change too */
export const usePersonAction = () => {
  const queryClient = useQueryClient()
  return useMutation({
    // What to share goes with inviting a partner and accepting them
    mutationFn: async ({ action, person, sharing }: { action: PersonAction; person: Person; sharing?: HouseholdSharing }) => {
      await send(action, person.userId, sharing)
    },
    // Not waited for: a page that the action leaves, such as blocking, is gone before its answer comes
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: socialKey }),
  })
}

/** What someone the user follows shares, for the period in the address, else this year, in the user's main currency */
export const usePersonNumbers = (handle: string) => {
  const { period } = usePeriod()
  const dates = datesOf(period)
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...socialKey, 'numbers', handle.toLowerCase(), dates, currency],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/people/{handle}/numbers', {
        params: { path: { handle }, query: { ...dates, currency } },
      })
      return data!
    },
    // Worked out from everything they own, and shown next to their name on every visit to Social
    staleTime: 5 * 60_000,
  })
}

/** People followed by those the user follows */
export const useSuggestions = () => {
  return useQuery({
    queryKey: [...socialKey, 'suggestions'],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/people/suggestions')
      return data!
    },
  })
}

/** Trades of the last 14 days without a post, the newest first */
export const useOfferedTrades = () => {
  return useQuery({
    queryKey: [...socialKey, 'offered'],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/offered-trades')
      return data!
    },
  })
}

/** Posts 20 at a time, the newest first: the feed, or one person's */
type PostPage = { posts: Post[]; older: string | null }

const usePosts = (key: unknown[], load: (before: string | undefined) => Promise<PostPage>) =>
  useInfiniteQuery({
    queryKey: [...socialKey, 'posts', ...key],
    queryFn: ({ pageParam }) => load(pageParam),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.older ?? undefined,
  })

export const useFeed = () =>
  usePosts(['feed'], async (before) => {
    const { data } = await socialApi.GET('/api/feed', { params: { query: { before } } })
    return data!
  })

export const usePersonPosts = (handle: string) =>
  usePosts([handle.toLowerCase()], async (before) => {
    const { data } = await socialApi.GET('/api/people/{handle}/posts', {
      params: { path: { handle }, query: { before } },
    })
    return data!
  })

export const usePost = (id: string) => {
  return useQuery({
    queryKey: [...socialKey, 'post', id],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/posts/{id}', { params: { path: { id } } })
      return data!
    },
  })
}

/** Publishing, editing, deleting, dismissing and comments change the feed, so everything social is asked again */
const usePostChange = <Input,>(send: (input: Input) => Promise<unknown>) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: send,
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: socialKey }),
  })
}

export const usePublishPost = () =>
  usePostChange(async (post: { tradeId: string; body: string }) => {
    const { data } = await socialApi.POST('/api/posts', { body: post })
    return data!
  })

export const useEditPost = () =>
  usePostChange(async ({ id, body }: { id: string; body: string }) => {
    const { data } = await socialApi.PATCH('/api/posts/{id}', { params: { path: { id } }, body: { body } })
    return data!
  })

export const useDeletePost = () =>
  usePostChange((id: string) => socialApi.DELETE('/api/posts/{id}', { params: { path: { id } } }))

export const useDismissTrades = () =>
  usePostChange((tradeIds: string[]) => socialApi.POST('/api/offered-trades/dismiss', { body: { tradeIds } }))

/** A post's comments, the oldest first */
export const useComments = (postId: string) => {
  return useQuery({
    queryKey: [...socialKey, 'comments', postId],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/posts/{id}/comments', { params: { path: { id: postId } } })
      return data!
    },
  })
}

export const useWriteComment = (postId: string) =>
  usePostChange(async (body: string) => {
    const { data } = await socialApi.POST('/api/posts/{id}/comments', {
      params: { path: { id: postId } },
      body: { body },
    })
    return data!
  })

export const useEditComment = () =>
  usePostChange(async ({ id, body }: { id: string; body: string }) => {
    const { data } = await socialApi.PATCH('/api/comments/{id}', { params: { path: { id } }, body: { body } })
    return data!
  })

export const useDeleteComment = () =>
  usePostChange((id: string) => socialApi.DELETE('/api/comments/{id}', { params: { path: { id } } }))

const notificationsKey = [...socialKey, 'notifications']
const newNotificationsKey = [...notificationsKey, 'new']

/** Asked again every minute while the page is in view, since nothing tells the browser about them */
const everyMinute = 60_000

/** How many notifications the user hasn't seen, at most 100 */
export const useNewNotifications = () => {
  return useQuery({
    queryKey: newNotificationsKey,
    refetchInterval: everyMinute,
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/notifications/new')
      return data!.count
    },
  })
}

/** The newest first, 20 at a time */
export const useNotifications = () => {
  return useInfiniteQuery({
    queryKey: [...notificationsKey, 'list'],
    refetchInterval: everyMinute,
    // Every visit starts from what the backend has, or what was new the last time would be marked as new again
    gcTime: 0,
    queryFn: async ({ pageParam }) => {
      const { data } = await socialApi.GET('/api/notifications', { params: { query: { before: pageParam } } })
      return data!
    },
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.older ?? undefined,
  })
}

/** Everything up to the time of the newest one shown stops counting as new */
export const useMarkSeen = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (until: string) => socialApi.PUT('/api/notifications/seen', { body: { until } }),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: newNotificationsKey }),
  })
}
