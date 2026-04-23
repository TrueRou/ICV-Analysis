export default defineNuxtRouteMiddleware(async (to) => {
    const auth = useAuth()
    auth.ensureHydrated()

    const isAdminRoute = to.path.startsWith('/admin')
    const isLoginRoute = to.path === '/auth/login'
    const isRegisterRoute = to.path === '/auth/register'

    if (!isAdminRoute && !isLoginRoute && !isRegisterRoute)
        return

    const isValid = await auth.ensureValidAccessToken()

    if (isAdminRoute && !isValid) {
        return navigateTo(`/auth/login?redirect=${encodeURIComponent(to.fullPath)}`)
    }

    if ((isLoginRoute || isRegisterRoute) && isValid) {
        const redirect = typeof to.query.redirect === 'string' && to.query.redirect
            ? to.query.redirect
            : '/admin'
        return navigateTo(redirect)
    }
})
