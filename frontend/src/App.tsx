import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MotionConfig } from 'motion/react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { ApiError } from './api/client'
import { ToastProvider } from './components/toast'
import { CustomerLayout, StaffLayout } from './layouts'
import { DraftProvider } from './state/draft'
import { SessionProvider } from './state/session'
import SearchPage from './pages/customer/Search'
import ResultsPage from './pages/customer/Results'
import ExtrasPage from './pages/customer/Extras'
import DriverPage from './pages/customer/Driver'
import ReviewPage from './pages/customer/Review'
import BookingPage from './pages/customer/Booking'
import FleetPage from './pages/staff/Fleet'
import VehiclePage from './pages/staff/Vehicle'
import CustomersPage from './pages/staff/Customers'
import PricingPage from './pages/staff/Pricing'
import BookingsPage from './pages/staff/Bookings'
import InspectionPage from './pages/staff/Inspection'
import StaffLoginPage from './pages/staff/Login'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      // 4xx answers won't change on retry; only retry network and server errors, once.
      retry: (count, err) => !(err instanceof ApiError && err.status >= 400 && err.status < 500) && count < 1,
    },
  },
})

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      {/* reducedMotion="user": springs and slides become cross-fades when the OS asks for less motion */}
      <MotionConfig reducedMotion="user">
        <ToastProvider>
          <SessionProvider>
          <DraftProvider>
            <BrowserRouter>
              <Routes>
                <Route element={<CustomerLayout />}>
                  <Route index element={<SearchPage />} />
                  <Route path="cars" element={<ResultsPage />} />
                  <Route path="book/extras" element={<ExtrasPage />} />
                  <Route path="book/driver" element={<DriverPage />} />
                  <Route path="book/review" element={<ReviewPage />} />
                  <Route path="bookings/:ref" element={<BookingPage />} />
                </Route>
                <Route path="staff/login" element={<StaffLoginPage />} />
                <Route path="staff" element={<StaffLayout />}>
                  <Route index element={<Navigate to="fleet" replace />} />
                  <Route path="fleet" element={<FleetPage />} />
                  <Route path="fleet/:unit" element={<VehiclePage />} />
                  <Route path="customers" element={<CustomersPage />} />
                  <Route path="pricing" element={<PricingPage />} />
                  <Route path="bookings" element={<BookingsPage />} />
                  <Route path="bookings/:ref/inspect" element={<InspectionPage />} />
                </Route>
              </Routes>
            </BrowserRouter>
          </DraftProvider>
          </SessionProvider>
        </ToastProvider>
      </MotionConfig>
    </QueryClientProvider>
  )
}
