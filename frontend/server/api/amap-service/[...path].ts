import { createError, getRequestURL, getRouterParam, proxyRequest } from 'h3'

export default defineEventHandler(async (event) => {
    const path = getRouterParam(event, 'path')

    if (!path) {
        throw createError({
            statusCode: 400,
            statusMessage: 'Missing AMap proxy path.',
        })
    }

    const search = getRequestURL(event).search
    const target = `https://restapi.amap.com/${path}${search}`

    return proxyRequest(event, target)
})
