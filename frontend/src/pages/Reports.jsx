import { useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { getDailyOccupancy, getOccupancy, getRevenue } from '../api/reports.js'
import ErrorBanner from '../components/ErrorBanner.jsx'
import PageHeader from '../components/PageHeader.jsx'
import { dayName, daysFromToday, formatDate, rupees } from '../dates.js'
import { cardClass, inputClass, labelClass } from '../ui.js'
import DateInput from '../components/DateInput.jsx'

export default function Reports() {
  const [from, setFrom] = useState(daysFromToday(-7))
  const [to, setTo] = useState(daysFromToday(30))
  const [occupancy, setOccupancy] = useState(null)
  const [revenue, setRevenue] = useState(null)
  const [daily, setDaily] = useState([])
  const [error, setError] = useState(null)

  useEffect(() => {
    setError(null)
    Promise.all([getOccupancy(from, to), getRevenue(from, to), getDailyOccupancy(from, to)])
      .then(([occ, rev, days]) => {
        setOccupancy(occ)
        setRevenue(rev)
        setDaily(days)
      })
      .catch(setError)
  }, [from, to])

  // Recharts wants plain numbers: rupees for the bar chart.
  const revenueChart = revenue
    ? Object.entries(revenue.revenueByType).map(([type, money]) => ({ type, rupees: money.paise / 100 }))
    : []

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <PageHeader title="Reports" subtitle="Occupancy, revenue, ADR and RevPAR" />
        <div className="flex gap-2">
          <div>
            <label className={labelClass}>From</label>
            <DateInput value={from} onChange={setFrom} />
          </div>
          <div>
            <label className={labelClass}>To (exclusive)</label>
            <DateInput value={to} onChange={setTo} />
          </div>
        </div>
      </div>
      <ErrorBanner error={error} onClose={() => setError(null)} />

      {occupancy && revenue && (
        <div className="grid gap-4 sm:grid-cols-4">
          <Kpi label="Occupancy" value={occupancy.occupancyPercent + '%'}
               note={occupancy.roomNightsSold + ' of ' + occupancy.roomNightsAvailable + ' room-nights'} />
          <Kpi label="Room revenue" value={revenue.total.formatted} note="before tax" />
          <Kpi label="ADR" value={revenue.adr.formatted} note="revenue ÷ room-nights sold" />
          <Kpi label="RevPAR" value={revenue.revPar.formatted} note="revenue ÷ room-nights available" />
        </div>
      )}

      <div className="grid gap-4 lg:grid-cols-2">
        <div className={cardClass}>
          <h2 className="mb-3 font-display text-xl font-bold">Revenue by room type</h2>
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={revenueChart}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
              <XAxis dataKey="type" tick={{ fontSize: 12 }} axisLine={false} tickLine={false} />
              <YAxis tick={{ fontSize: 12 }} axisLine={false} tickLine={false} />
              <Tooltip formatter={(value) => rupees(value * 100)} />
              <Bar dataKey="rupees" name="Revenue" fill="#d4a853" radius={[8, 8, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
        <div className={cardClass}>
          <h2 className="mb-3 font-display text-xl font-bold">Occupancy per night</h2>
          <ResponsiveContainer width="100%" height={260}>
            <LineChart data={daily}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
              <XAxis dataKey="date" tickFormatter={(iso) => formatDate(iso).slice(0, 5)} tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
              <YAxis domain={[0, 100]} unit="%" tick={{ fontSize: 12 }} axisLine={false} tickLine={false} />
              <Tooltip formatter={(value) => value + '%'} labelFormatter={(iso) => dayName(iso) + ' ' + formatDate(iso)} />
              <Line type="monotone" dataKey="occupancyPercent" name="Occupancy" stroke="#6366f1" strokeWidth={3} dot={false} />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  )
}

function Kpi({ label, value, note }) {
  return (
    <div className={cardClass}>
      <div className="text-sm text-slate-500">{label}</div>
      <div className="font-display text-3xl font-bold">{value}</div>
      <div className="text-xs text-slate-400">{note}</div>
    </div>
  )
}
