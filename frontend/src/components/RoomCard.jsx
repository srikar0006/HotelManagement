import StatusBadge from './StatusBadge.jsx'

// Little picture strip per room type, so cards are easy to tell apart at a glance.
const TYPE_STYLE = {
  SINGLE: 'from-sky-400 to-indigo-500',
  DOUBLE: 'from-violet-400 to-fuchsia-500',
  SUITE: 'from-gold-400 to-amber-600',
}

// One room as a card: number, type, status and amenities.
export default function RoomCard({ room, onSelect, selected }) {
  return (
    <div
      onClick={onSelect ? () => onSelect(room) : undefined}
      className={
        'card card-hover overflow-hidden p-0 ' +
        (onSelect ? 'cursor-pointer ' : '') +
        (selected ? 'ring-2 ring-gold-500' : '')
      }
    >
      <div className={'h-2 bg-linear-to-r ' + (TYPE_STYLE[room.type] || 'from-slate-300 to-slate-400')} />
      <div className="p-4">
        <div className="flex items-center justify-between">
          <span className="font-display text-2xl font-bold">{room.number}</span>
          <StatusBadge status={room.status} />
        </div>
        <div className="mt-1 text-sm text-slate-500">
          <span className="font-semibold text-ink-700">{room.type.toLowerCase()}</span> · floor {room.floor} · sleeps{' '}
          {room.maxOccupancy}
          {room.extraBedAllowed ? ' (+1)' : ''}
        </div>
        <div className="mt-3 flex flex-wrap gap-1.5">
          {room.amenities.map((amenity) => (
            <span key={amenity} className="rounded-full bg-slate-100 px-2 py-0.5 text-[0.7rem] font-medium text-slate-600">
              {amenity.replace('_', ' ').toLowerCase()}
            </span>
          ))}
        </div>
        {onSelect && <div className="mt-3 text-sm font-semibold text-gold-600">Book this room type →</div>}
      </div>
    </div>
  )
}
