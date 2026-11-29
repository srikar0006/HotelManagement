// A soft coloured pill with a dot, for booking, room and task statuses.
const STYLES = {
  PENDING: 'bg-amber-50 text-amber-700 ring-amber-200 [--dot:var(--color-amber-500)]',
  CONFIRMED: 'bg-sky-50 text-sky-700 ring-sky-200 [--dot:var(--color-sky-500)]',
  CHECKED_IN: 'bg-emerald-50 text-emerald-700 ring-emerald-200 [--dot:var(--color-emerald-500)]',
  CHECKED_OUT: 'bg-slate-100 text-slate-600 ring-slate-200 [--dot:var(--color-slate-400)]',
  CANCELLED: 'bg-rose-50 text-rose-700 ring-rose-200 [--dot:var(--color-rose-500)]',
  NO_SHOW: 'bg-violet-50 text-violet-700 ring-violet-200 [--dot:var(--color-violet-500)]',
  AVAILABLE: 'bg-emerald-50 text-emerald-700 ring-emerald-200 [--dot:var(--color-emerald-500)]',
  OCCUPIED: 'bg-indigo-50 text-indigo-700 ring-indigo-200 [--dot:var(--color-indigo-500)]',
  DIRTY: 'bg-rose-50 text-rose-700 ring-rose-200 [--dot:var(--color-rose-500)]',
  CLEANING: 'bg-amber-50 text-amber-700 ring-amber-200 [--dot:var(--color-amber-500)]',
  MAINTENANCE: 'bg-slate-100 text-slate-600 ring-slate-200 [--dot:var(--color-slate-500)]',
  IN_PROGRESS: 'bg-amber-50 text-amber-700 ring-amber-200 [--dot:var(--color-amber-500)]',
  DONE: 'bg-emerald-50 text-emerald-700 ring-emerald-200 [--dot:var(--color-emerald-500)]',
}

export default function StatusBadge({ status }) {
  const style = STYLES[status] || 'bg-slate-100 text-slate-600 ring-slate-200 [--dot:var(--color-slate-400)]'
  return (
    <span className={'inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ' + style}>
      <span className="h-1.5 w-1.5 rounded-full bg-(--dot)" />
      {status.replace('_', ' ').toLowerCase()}
    </span>
  )
}
