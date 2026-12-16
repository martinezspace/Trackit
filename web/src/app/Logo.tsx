import { Link } from 'react-router'

export const Logo = () => {
  return (
    <Link
      className="flex min-h-11 items-center gap-2 self-start rounded-md text-[1.06rem] font-semibold tracking-tight desktop:min-h-0 desktop:gap-3 desktop:px-2 desktop:text-[1.31rem]"
      to="/"
    >
      <svg className="size-6.5 desktop:size-8" viewBox="0 0 34 34" aria-hidden="true">
        <path className="fill-primary" d="M2 27 12 12l6 8 4-5 10 12Z" />
        <circle className="fill-blue" cx="25" cy="8" r="4" />
      </svg>
      TrackIt
    </Link>
  )
}
