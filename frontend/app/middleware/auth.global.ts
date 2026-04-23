export default defineNuxtRouteMiddleware(async (to) => {
    const auth = useAuth()
    auth.ensureHydrated()

    const isAuthRoute = to.path === '/auth/login' || to.path === '/auth/register'
    const isValid = await auth.ensureValidAccessToken()

    if (isAuthRoute && isValid) {
        const redirect = typeof to.query.redirect === 'string' && to.query.redirect
            ? to.query.redirect
            : '/'
        return navigateTo(redirect)
    }

    if (!isAuthRoute && !isValid) {
        return navigateTo(`/auth/login?redirect=${encodeURIComponent(to.fullPath)}`)
    }
})
