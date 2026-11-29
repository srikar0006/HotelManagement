import Icon from './Icon.jsx'

// Shows an error message from the backend (or nothing if there is no error).
export default function ErrorBanner({ error, onClose }) {
  if (!error) {
    return null
  }
  const message = typeof error === 'string' ? error : error.message
  return (
    <div className="animate-fade-up flex items-start gap-3 rounded-2xl border border-rose-200 bg-rose-50/90 p-4 text-rose-800 shadow-sm">
      <Icon name="alert" className="mt-0.5 h-5 w-5 shrink-0 text-rose-500" />
      <span className="flex-1">{message}</span>
      {onClose && (
        <button onClick={onClose} className="cursor-pointer text-rose-400 hover:text-rose-700" aria-label="Close">
          <Icon name="close" className="h-4 w-4" />
        </button>
      )}
    </div>
  )
}
