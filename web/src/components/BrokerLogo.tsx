import { findBroker } from '@/lib/brokers'

/** The broker's initials on its colour. The name is always written next to it. */
export const BrokerLogo = ({ name, small = false }: { name: string; small?: boolean }) => {
  const broker = findBroker(name)
  return (
    <span
      className={`grid shrink-0 place-items-center font-semibold text-white ${small ? 'size-6.5 rounded-sm text-[0.65rem]' : 'size-9 rounded-lg text-sm'} ${broker?.colour ?? 'bg-other-broker'}`}
      aria-hidden
    >
      {broker?.letters ?? name.charAt(0).toUpperCase()}
    </span>
  )
}
