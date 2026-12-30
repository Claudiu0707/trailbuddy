import Terrain from '@mui/icons-material/Terrain'
import { Alert, Button, Card, CardContent, Container, Link, Stack, TextField, Typography } from '@mui/material'
import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import { Link as RouterLink, Navigate, useLocation } from 'react-router-dom'
import { api, ApiError } from '../api/client'
import type { AuthResponse } from '../api/types'
import { useSession } from '../session'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { me, signIn } = useSession()
  const location = useLocation()
  const [form, setForm] = useState({ username: '', email: '', displayName: '', password: '' })
  const register = mode === 'register'
  const submit = useMutation({
    mutationFn: () => register
      ? api.post<AuthResponse>('/auth/register', form)
      : api.post<AuthResponse>('/auth/login', { usernameOrEmail: form.username, password: form.password }),
    onSuccess: signIn,
  })
  if (me) return <Navigate to={(location.state as { from?: string } | null)?.from ?? '/'} replace />
  const fields = submit.error instanceof ApiError ? submit.error.fields : {}
  const field = (key: keyof typeof form, label: string, extra: object = {}) => (
    <TextField required label={label} value={form[key]} error={!!fields[key]} helperText={fields[key]} onChange={(e) => setForm({ ...form, [key]: e.target.value })} {...extra} />
  )
  return (
    <Container maxWidth="xs" sx={{ py: 8 }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', justifyContent: 'center', mb: 3, color: 'primary.main' }}>
        <Terrain fontSize="large" /><Typography sx={{ fontWeight: 800, fontSize: '1.6rem' }}>TrailBuddy</Typography>
      </Stack>
      <Card>
        <CardContent>
          <Stack component="form" spacing={2} onSubmit={(e) => { e.preventDefault(); submit.mutate() }}>
            <Typography variant="h5" component="h1">{register ? 'Create your account' : 'Sign in'}</Typography>
            {submit.isError && <Alert severity="error">{submit.error.message}</Alert>}
            {register ? <>
              {field('displayName', 'Name', { autoComplete: 'name' })}
              {field('username', 'Username', { autoComplete: 'username' })}
              {field('email', 'Email', { type: 'email', autoComplete: 'email' })}
              {field('password', 'Password', { type: 'password', autoComplete: 'new-password', helperText: fields.password ?? 'At least 8 characters' })}
            </> : <>
              {field('username', 'Username or email', { autoComplete: 'username' })}
              {field('password', 'Password', { type: 'password', autoComplete: 'current-password' })}
            </>}
            <Button type="submit" variant="contained" size="large" loading={submit.isPending}>{register ? 'Create account' : 'Sign in'}</Button>
            <Typography variant="body2">
              {register ? 'Already have an account? ' : 'New here? '}
              <Link component={RouterLink} to={register ? '/login' : '/register'} state={location.state} onClick={() => submit.reset()}>{register ? 'Sign in' : 'Create an account'}</Link>
            </Typography>
            <Link component={RouterLink} to="/" variant="body2">Browse without an account</Link>
          </Stack>
        </CardContent>
      </Card>
    </Container>
  )
}
