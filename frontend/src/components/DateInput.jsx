import Icon from './Icon.jsx'
import { formatDate } from '../dates.js'

// A date field that always SHOWS day/month/year, whatever language the browser uses.
// How: the real <input type="date"> sits invisibly on top (so clicking opens the normal calendar),
// and underneath we draw the chosen date ourselves as dd/mm/yyyy. The value stays "yyyy-mm-dd" for the API.
export default function DateInput({ value, onChange }) {
  return (
    <div className="relative">
      <div className="input pointer-events-none flex items-center justify-between">
        <span className={value ? '' : 'text-slate-400'}>{value ? formatDate(value) : 'dd/mm/yyyy'}</span>
        <Icon name="calendar" className="h-4 w-4 text-slate-400" />
      </div>
      <input
        type="date"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        onClick={(e) => e.target.showPicker?.()}
        className="absolute inset-0 h-full w-full cursor-pointer opacity-0"
      />
    </div>
  )
}
