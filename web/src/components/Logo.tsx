import { Link } from 'react-router'

/** The line is what's tracked, the circle what's owned. It leaves through the middle of the gap. */
export const LogoSign = ({ className = '' }: { className?: string }) => (
  <svg className={className} viewBox="0 0 34 34" fill="none" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
    <path className="stroke-primary" d="M29.69 14.16A13 13 0 1 1 20.63 4.52" strokeWidth={4} />
    <path className="stroke-blue" d="M9.8 21.6 14.8 16.4 18.4 19.6 26.5 8.1" strokeWidth={3.8} />
  </svg>
)

/** Without its name where there's only room for the sign */
export const Logo = ({ short = false }: { short?: boolean }) => (
  <Link
    className="flex min-h-11 items-center gap-2.25 self-start rounded-md text-lg font-semibold tracking-tight wide:gap-2.75 wide:text-[1.31rem]"
    to="/"
    aria-label={short ? 'TrackOwn' : undefined}
  >
    <LogoSign className="size-6.5 wide:size-8" />
    {!short && 'TrackOwn'}
  </Link>
)
