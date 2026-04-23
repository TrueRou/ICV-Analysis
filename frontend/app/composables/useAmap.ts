interface AMapInstance {
    destroy?: () => void
    addControl?: (control: unknown) => void
}

interface AMapNamespace {
    Map: new (container: HTMLElement, options?: Record<string, unknown>) => AMapInstance
    ToolBar?: new () => unknown
    Scale?: new () => unknown
}

declare global {
    interface Window {
        _AMapSecurityConfig?: {
            securityJsCode?: string
            serviceHost?: string
        }
        AMap?: AMapNamespace
    }
}

let amapLoaderPromise: Promise<AMapNamespace> | null = null

function loadAmapScript(key: string): Promise<AMapNamespace> {
    if (window.AMap) {
        return Promise.resolve(window.AMap)
    }

    if (amapLoaderPromise) {
        return amapLoaderPromise
    }

    amapLoaderPromise = new Promise((resolve, reject) => {
        const script = document.createElement('script')
        script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(key)}&plugin=AMap.ToolBar,AMap.Scale,AMap.MoveAnimation`
        script.async = true
        script.defer = true

        script.onload = () => {
            if (window.AMap) {
                resolve(window.AMap)
                return
            }

            amapLoaderPromise = null
            reject(new Error('AMap SDK loaded but window.AMap is unavailable.'))
        }

        script.onerror = () => {
            amapLoaderPromise = null
            reject(new Error('Failed to load the AMap SDK script.'))
        }

        document.head.appendChild(script)
    })

    return amapLoaderPromise
}

export async function useAmap() {
    const config = useRuntimeConfig()
    const amapKey = config.public.amapKey
    const securityJsCode = config.public.amapSecurityJsCode
    const serviceHost = config.public.amapServiceHost

    if (!amapKey) {
        throw new Error('Missing NUXT_PUBLIC_AMAP_KEY runtime config.')
    }

    window._AMapSecurityConfig = {
        securityJsCode: securityJsCode || undefined,
        serviceHost: serviceHost || undefined,
    }

    return loadAmapScript(amapKey)
}
