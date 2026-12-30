import { useQueryClient } from '@tanstack/react-query'
import { Alert, Snackbar } from '@mui/material'
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, setSessionExpiredHandler, tokenStore } from './api/client'
import type { AuthResponse, Me } from './api/types'

interface Session {
  me: Me | null
  /** Signed in with an account that may post, report and plan. */
  canWrite: boolean
  isModerator: boolean
  isAdmin: boolean
  signIn: (response: AuthResponse) => void
  signOut: () => Promise<void>
  setMe: (me: Me) => void
  /** Shows a short message at the bottom of the screen. */
  notify: (message: string, severity?: 'success' | 'error' | 'info') => void
}

const SessionContext = createContext<Session | null>(null)

export function useSession() {
  const session = useContext(SessionContext)
  if (!session) throw new Error('useSession needs a SessionProvider')
  return session
}

export function SessionProvider({ children }: { children: ReactNode }) {
  const client = useQueryClient()
  const [me, setMe] = useState<Me | null>(null)
  const [ready, setReady] = useState(!tokenStore.get())
  const [toast, setToast] = useState<{ message: string; severity: 'success' | 'error' | 'info' } | null>(null)

  const notify = useCallback<Session['notify']>((message, severity = 'success') => setToast({ message, severity }), [])

  useEffect(() => {
    setSessionExpiredHandler(() => {
      setMe(null)
      void client.resetQueries()
    })
    if (tokenStore.get()) {
      api.get<Me>('/users/me').then(setMe)
        .catch((e: Error) => notify(e.message, 'error')).finally(() => setReady(true))
    }
  }, [client, notify])

  const value = useMemo<Session>(() => ({
    me,
    canWrite: me?.accountStatus === 'ACTIVE',
    isModerator: me?.accountStatus === 'ACTIVE' && me.role !== 'REGULAR',
    isAdmin: me?.accountStatus === 'ACTIVE' && me.role === 'ADMINISTRATOR',
    signIn: ({ token, user }) => {
      tokenStore.set(token)
      client.clear()
      setMe(user)
    },
    signOut: async () => {
      await api.post('/auth/logout').catch(() => {})
      tokenStore.clear()
      client.clear()
      setMe(null)
    },
    setMe,
    notify,
  }), [me, client, notify])

  return (
    <SessionContext value={value}>
      {ready && children}
      <Snackbar anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }} open={toast !== null} autoHideDuration={5000} onClose={(_, reason) => reason !== 'clickaway' && setToast(null)}>
        <Alert severity={toast?.severity ?? 'info'} variant="filled" onClose={() => setToast(null)}>{toast?.message}</Alert>
      </Snackbar>
    </SessionContext>
  )
}
