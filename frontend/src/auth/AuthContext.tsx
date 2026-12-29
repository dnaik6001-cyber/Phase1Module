import { createContext, useContext, useEffect, useMemo, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { api } from '../api/client'

type User = { id: string; firstName: string; lastName: string; email: string; onboardingCompleted: boolean }
type AuthContextValue = { user: User | null; loading: boolean; completeSocialLogin: (accessToken: string, refreshToken: string) => Promise<void>; login: (email: string, password: string) => Promise<void>; register: (firstName: string, lastName: string, email: string, password: string) => Promise<void>; logout: () => Promise<void>; refreshUser: () => Promise<void> }
const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: PropsWithChildren) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)
  const save = (data: { accessToken: string; refreshToken: string; user: User }) => {
    localStorage.setItem('accessToken', data.accessToken)
    localStorage.setItem('refreshToken', data.refreshToken)
    setUser(data.user)
  }
  useEffect(() => {
    const clear = () => setUser(null)
    window.addEventListener('finpilot:unauthorized', clear)
    const restore = async () => {
      try {
        const refreshToken = localStorage.getItem('refreshToken')
        if (refreshToken) {
          const { data } = await api.post('/auth/refresh', { refreshToken })
          save(data.data ?? data)
          const me = await api.get('/users/me')
          setUser(me.data.data ?? me.data)
        }
      } catch {
        localStorage.removeItem('accessToken')
        localStorage.removeItem('refreshToken')
      } finally { setLoading(false) }
    }
    void restore()
    return () => window.removeEventListener('finpilot:unauthorized', clear)
  }, [])
  const value = useMemo<AuthContextValue>(() => ({
    user, loading,
    completeSocialLogin: async (accessToken, refreshToken) => {
      localStorage.setItem('accessToken', accessToken)
      localStorage.setItem('refreshToken', refreshToken)
      const { data } = await api.get('/users/me')
      setUser(data.data ?? data)
    },
    login: async (email, password) => { const { data } = await api.post('/auth/login', { email, password }); save(data.data ?? data) },
    register: async (firstName, lastName, email, password) => { await api.post('/auth/register', { firstName, lastName, email, password }) },
    logout: async () => {
      const refreshToken = localStorage.getItem('refreshToken')
      try { await api.post('/auth/logout', { refreshToken }) } finally {
        localStorage.removeItem('accessToken'); localStorage.removeItem('refreshToken'); setUser(null)
      }
    },
    refreshUser: async () => { const { data } = await api.get('/users/me'); setUser(data.data ?? data) },
  }), [user, loading])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used within AuthProvider')
  return value
}
