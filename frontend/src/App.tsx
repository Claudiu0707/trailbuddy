import { Box, Button, CircularProgress, Stack, Typography } from '@mui/material'
import { lazy, Suspense, type ReactNode } from 'react'
import { Link, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { Layout } from './components/Layout'
import { AuthPage } from './pages/AuthPage'
import { FeedPage } from './pages/FeedPage'
import { useSession } from './session'

const TrailsPage = lazy(() => import('./pages/TrailsPage'))
const TrailPage = lazy(() => import('./pages/TrailPage'))
const SafetyPage = lazy(() => import('./pages/SafetyPage'))
const AdventuresPage = lazy(() => import('./pages/AdventuresPage'))
const AdventurePage = lazy(() => import('./pages/AdventurePage'))
const BlogsPage = lazy(() => import('./pages/BlogsPage'))
const PostPage = lazy(() => import('./pages/PostPage'))
const BuddiesPage = lazy(() => import('./pages/BuddiesPage'))
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'))
const GuidesPage = lazy(() => import('./pages/GuidesPage'))
const ProfilePage = lazy(() => import('./pages/ProfilePage'))
const DecisionsPage = lazy(() => import('./pages/DecisionsPage'))
const SearchPage = lazy(() => import('./pages/SearchPage'))
const AdminPage = lazy(() => import('./pages/AdminPage'))

function Private({ children }: { children: ReactNode }) {
  const { me } = useSession()
  const location = useLocation()
  return me ? <>{children}</> : <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
}

function page(element: ReactNode, isPrivate = false) {
  const content = <Suspense fallback={<Box sx={{ display: 'grid', placeItems: 'center', py: 8 }}><CircularProgress aria-label="Loading" /></Box>}>{element}</Suspense>
  return isPrivate ? <Private>{content}</Private> : content
}

function NotFound() {
  return (
    <Stack spacing={2} sx={{ alignItems: 'center', py: 8 }}>
      <Typography variant="h4" component="h1">This page does not exist</Typography>
      <Button component={Link} to="/" variant="contained">Go to the feed</Button>
    </Stack>
  )
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<AuthPage mode="login" />} />
      <Route path="/register" element={<AuthPage mode="register" />} />
      <Route element={<Layout />}>
        <Route index element={<FeedPage />} />
        <Route path="/trails" element={page(<TrailsPage />)} />
        <Route path="/trails/:id" element={page(<TrailPage />)} />
        <Route path="/safety" element={page(<SafetyPage />)} />
        <Route path="/blogs" element={page(<BlogsPage />)} />
        <Route path="/posts/:id" element={page(<PostPage />)} />
        <Route path="/guides" element={page(<GuidesPage />)} />
        <Route path="/search" element={page(<SearchPage />)} />
        <Route path="/adventures" element={page(<AdventuresPage />, true)} />
        <Route path="/adventures/:id" element={page(<AdventurePage />, true)} />
        <Route path="/buddies" element={page(<BuddiesPage />, true)} />
        <Route path="/notifications" element={page(<NotificationsPage />, true)} />
        <Route path="/users/:username" element={page(<ProfilePage />, true)} />
        <Route path="/account/decisions" element={page(<DecisionsPage />, true)} />
        <Route path="/admin" element={page(<AdminPage />, true)} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
