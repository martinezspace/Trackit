import { Info } from 'lucide-react'
import { Link } from 'react-router'

export type Notice = { key: string; text: string; links?: { to: string; text: string }[] }

/** Why some numbers are missing or only an estimate, and what to do about it. */
export const NoticeList = ({ notices }: { notices: Notice[] }) => {
  if (notices.length === 0) return null
  return (
    <ul className="divide-y border-b">
      {notices.map(({ key, text, links = [] }) => (
        <li key={key} className="flex items-start gap-3 px-4 py-3 desktop:px-7">
          <Info className="mt-0.5 shrink-0 text-primary" size={18} aria-hidden />
          <p>
            {text}
            {links.map((link) => (
              <Link
                key={link.to}
                className="ml-2.5 inline-flex min-h-11 items-center font-semibold text-primary hover:underline desktop:min-h-0"
                to={link.to}
                preventScrollReset
              >
                {link.text}
              </Link>
            ))}
          </p>
        </li>
      ))}
    </ul>
  )
}
