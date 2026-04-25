import { createError, getRequestURL, getRouterParam, proxyRequest } from 'h3'

export default defineEventHandler((event) => {
    const path = getRouterParam(event, 'path')

    if (!path) {
        throw createError({
            statusCode: 400,
            statusMessage: 'Missing Python backend proxy path.',
        })
    }

    const config = useRuntimeConfig()
    const baseURL = String(config.pyApiBase || 'http://backend-py:8000').replace(/\/$/, '')
    const search = getRequestURL(event).search

    return proxyRequest(event, `${baseURL}/${path}${search}`)
})
