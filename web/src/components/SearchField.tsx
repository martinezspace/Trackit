import { Search } from 'lucide-react'
import { Input } from '@/components/ui/input'

type Props = { label: string; hint?: string; value: string; onChange: (value: string) => void; className?: string }

/** Finds something in the list under it, as it's typed. */
export const SearchField = ({ label, hint = label, value, onChange, className = 'desktop:w-80' }: Props) => (
  <label className={`relative block w-full shrink-0 ${className}`}>
    <span className="sr-only">{label}</span>
    <Search className="absolute top-1/2 left-3.5 -translate-y-1/2 text-muted-foreground" size={17} aria-hidden />
    <Input type="search" className="pl-10" placeholder={hint} value={value} onChange={(event) => onChange(event.target.value)} />
  </label>
)
