import { useEffect, useState } from 'react'
import { finishCleaning, getTasks, startCleaning } from '../api/housekeeping.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import StatusBadge from '../components/StatusBadge.jsx'
import { cardClass, secondaryButtonClass } from '../ui.js'
import { formatDateTime } from '../dates.js'

export default function Housekeeping() {
  const [tasks, setTasks] = useState([])
  const [error, setError] = useState(null)

  function load() {
    getTasks().then(setTasks).catch(setError)
  }

  useEffect(load, [])

  async function run(action) {
    setError(null)
    try {
      await action()
      load()
    } catch (e) {
      setError(e)
    }
  }

  return (
    <div className="space-y-4">
      <PageHeader title="Housekeeping" subtitle="Rooms waiting to be cleaned after check-out" />
      <ErrorBanner error={error} onClose={() => setError(null)} />
      {tasks.length === 0 && <p className="text-slate-500">All rooms are clean. 🎉</p>}

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {tasks.map((task) => (
          <div key={task.roomId} className={cardClass}>
            <div className="flex items-center justify-between">
              <span className="text-lg font-bold">Room {task.roomNumber}</span>
              <StatusBadge status={task.status} />
            </div>
            <p className="text-xs text-slate-500">
              Since {formatDateTime(task.createdAt)}
              {task.assignedTo ? ' · ' + task.assignedTo : ''}
            </p>
            <div className="mt-3 flex gap-2">
              <button className={secondaryButtonClass} disabled={task.status !== 'PENDING'}
                      onClick={() => run(() => startCleaning(task.roomNumber))}>Start cleaning</button>
              <button className={secondaryButtonClass} disabled={task.status !== 'IN_PROGRESS'}
                      onClick={() => run(() => finishCleaning(task.roomNumber))}>Done</button>
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}
