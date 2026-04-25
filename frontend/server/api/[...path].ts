import { createError, getRequestURL, getRouterParam, proxyRequest } from 'h3'

export default defineEventHandler((event) => {
    const path = getRouterParam(event, 'path')

    if (!path) {
        throw createError({
            statusCode: 400,
            statusMessage: 'Missing backend proxy path.',
        })
    }

    const config = useRuntimeConfig()
    const baseURL = String(config.apiBase || 'http://backend:8100/api').replace(/\/$/, '')
    const search = getRequestURL(event).search

    return proxyRequest(event, `${baseURL}/${path}${search}`)
})
