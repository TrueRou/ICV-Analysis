import type { UserAccessResponse, UserResponse } from '~/composables/useICVApi'
import { computed } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

interface AuthStorageData {
    accessToken: string
    refreshToken: string
    expiresAt: number
}

const AUTH_STORAGE_KEY = 'icv.auth'

export function useAuth() {
    const api = useICVApi()

    const accessToken = useState<string | null>('auth.accessToken', () => null)
    const refreshTokenValue = useState<string | null>('auth.refreshToken', () => null)
    const expiresAt = useState<number>('auth.expiresAt', () => 0)
    const user = useState<UserResponse | null>('auth.user', () => null)
    const access = useState<UserAccessResponse | null>('auth.access', () => null)
    const hydrated = useState<boolean>('auth.hydrated', () => false)

    const saveToStorage = () => {
        if (!import.meta.client)
            return

        if (!accessToken.value || !refreshTokenValue.value) {
            localStorage.removeItem(AUTH_STORAGE_KEY)
            return
        }

        const payload: AuthStorageData = {
            accessToken: accessToken.value,
            refreshToken: refreshTokenValue.value,
            expiresAt: expiresAt.value,
        }

        localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(payload))
    }

    const ensureHydrated = () => {
        if (!import.meta.client || hydrated.value)
            return

        hydrated.value = true
        const raw = localStorage.getItem(AUTH_STORAGE_KEY)
        if (!raw)
            return

        try {
            const parsed = JSON.parse(raw) as Partial<AuthStorageData>
            accessToken.value = parsed.accessToken || null
            refreshTokenValue.value = parsed.refreshToken || null
            expiresAt.value = parsed.expiresAt || 0
        }
        catch {
            localStorage.removeItem(AUTH_STORAGE_KEY)
        }
    }

    const clearAuth = () => {
        accessToken.value = null
        refreshTokenValue.value = null
        expiresAt.value = 0
        user.value = null
        access.value = null
        saveToStorage()
    }

    const setTokenData = (payload: { accessToken: string, refreshToken: string, expiresIn: number }) => {
        accessToken.value = payload.accessToken
        refreshTokenValue.value = payload.refreshToken
        expiresAt.value = Date.now() + payload.expiresIn * 1000
        saveToStorage()
    }

    const isAuthenticated = computed(() => Boolean(accessToken.value))

    const isAccessTokenExpired = () => {
        if (!expiresAt.value)
            return true
        return Date.now() >= expiresAt.value - 10_000
    }

    const refresh = async () => {
        ensureHydrated()
        if (!refreshTokenValue.value)
            return false

        const tokenData = await api.refreshToken(refreshTokenValue.value)
        setTokenData(tokenData)
        return true
    }

    const ensureValidAccessToken = async () => {
        ensureHydrated()
        if (!accessToken.value)
            return false

        if (!isAccessTokenExpired())
            return true

        try {
            return await refresh()
        }
        catch {
            clearAuth()
            return false
        }
    }

    const loadProfile = async () => {
        ensureHydrated()
        if (!accessToken.value)
            return

        const currentUser = await api.getCurrentUser()
        user.value = currentUser

        try {
            access.value = await api.getCurrentUserAccess()
        }
        catch {
            // 某些角色可能没有 user:access 权限，这里不阻断登录态
            access.value = null
        }
    }

    const login = async (username: string, password: string) => {
        const tokenData = await api.loginByPassword(username, password)
        setTokenData(tokenData)
        await loadProfile()
    }

    const register = async (payload: { username: string, email: string, password: string }) => {
        await api.registerUser({
            username: payload.username,
            email: payload.email,
            password: payload.password,
        })
        await login(payload.username, payload.password)
    }

    const logout = () => {
        clearAuth()
    }

    const hasRole = (roleCode: string) => {
        return access.value?.roles?.some(role => role.code === roleCode) || false
    }

    const hasPermission = (permissionCode: string) => {
        if (hasRole('admin'))
            return true
        return access.value?.permissions?.includes(permissionCode) || false
    }

    return {
        accessToken,
        refreshToken: refreshTokenValue,
        expiresAt,
        user,
        access,
        isAuthenticated,
        ensureHydrated,
        ensureValidAccessToken,
        login,
        register,
        loadProfile,
        refresh,
        logout,
        clearAuth,
        hasRole,
        hasPermission,
    }
}
