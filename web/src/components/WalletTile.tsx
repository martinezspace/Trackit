import { Wallet } from 'lucide-react'

/** Before a bank account's name, where a broker's logo would be */
export const WalletTile = () => (
  <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-secondary text-soft">
    <Wallet size={17} aria-hidden />
  </span>
)
