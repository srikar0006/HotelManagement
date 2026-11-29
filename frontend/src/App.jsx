import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from './context/AuthContext.jsx'
import Navbar from './components/Navbar.jsx'
import Login from './pages/Login.jsx'
import Dashboard from './pages/Dashboard.jsx'
import RoomSearch from './pages/RoomSearch.jsx'
import NewBooking from './pages/NewBooking.jsx'
import BookingList from './pages/BookingList.jsx'
import BookingDetail from './pages/BookingDetail.jsx'
import RoomBoard from './pages/RoomBoard.jsx'
import Guests from './pages/Guests.jsx'
import Housekeeping from './pages/Housekeeping.jsx'
import Reports from './pages/Reports.jsx'

export default function App() {
  const { user, checking } = useAuth()
  const location = useLocation()

  if (checking) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <div className="h-10 w-10 animate-spin rounded-full border-4 border-gold-300 border-t-ink-800" />
      </div>
    )
  }
  if (!user) {
    return <Login />
  }

  return (
    <div className="min-h-screen">
      <Navbar />
      <main className="px-4 py-8 sm:px-8 lg:ml-64">
        {/* The key makes React re-create this div on every page change, which replays the fade-in. */}
        <div key={location.pathname} className="animate-fade-up mx-auto max-w-6xl space-y-6">
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/rooms" element={<RoomBoard />} />
            <Route path="/search" element={<RoomSearch />} />
            <Route path="/bookings" element={<BookingList />} />
            <Route path="/bookings/new" element={<NewBooking />} />
            <Route path="/bookings/:id" element={<BookingDetail />} />
            <Route path="/guests" element={<Guests />} />
            <Route path="/housekeeping" element={<Housekeeping />} />
            <Route path="/reports" element={<Reports />} />
            <Route path="*" element={<Navigate to="/" />} />
          </Routes>
        </div>
      </main>
    </div>
  )
}
