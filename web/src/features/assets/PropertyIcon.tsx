import { Building2, House, Trees, Warehouse } from 'lucide-react'
import type { Property } from '@/api/assets'

const icons = { FLAT: Building2, HOUSE: House, LAND: Trees, OTHER: Warehouse }

export const PropertyIcon = ({ type }: { type: Property['type'] }) => {
  const Icon = icons[type]
  return (
    <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-muted text-muted-foreground">
      <Icon size={18} aria-hidden />
    </span>
  )
}
