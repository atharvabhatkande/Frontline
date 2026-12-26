import { Link } from 'react-router-dom'

export function Brand({ compact = false, to = '/' }: { compact?: boolean; to?: string }) {
  return (
    <Link to={to} aria-label="Frontline home" className="inline-flex items-center gap-2.5 rounded-md outline-none focus-visible:ring-2 focus-visible:ring-ring">
      <span aria-hidden="true" className="brand-mark"><i /><i /><i /></span>
      {!compact && <span className="text-[20px] font-bold tracking-[-0.055em]">Frontline<span className="text-primary">.</span></span>}
    </Link>
  )
}
