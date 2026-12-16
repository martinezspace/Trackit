import { findBroker } from '@/lib/brokers'

/** The broker's initials on its colour. The name is always written next to it. */
export const BrokerLogo = ({ name }: { name: string }) => {
  const broker = findBroker(name)
  return (
    <span
      className={`grid size-9 shrink-0 place-items-center rounded-lg text-sm font-semibold text-white ${broker?.colour ?? 'bg-other-broker'}`}
      aria-hidden
    >
      {broker?.letters ?? name.charAt(0).toUpperCase()}
    </span>
  )
}
