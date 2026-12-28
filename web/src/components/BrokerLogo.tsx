import { findBroker } from '@/lib/brokers'
import { Initials } from './Initials'

export const BrokerLogo = ({ name, small }: { name: string; small?: boolean }) => {
  const broker = findBroker(name)
  return <Initials letters={broker?.letters ?? name.charAt(0).toUpperCase()} colour={broker?.colour ?? 'bg-other-broker'} small={small} />
}
