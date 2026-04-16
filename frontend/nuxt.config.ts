import tailwindcss from '@tailwindcss/vite'

export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',
  devtools: { enabled: true },
  ssr: false,
  css: ['~/assets/css/main.css'],
  vite: {
    plugins: [tailwindcss()]
  },
  modules: ['@element-plus/nuxt'],
  runtimeConfig: {
    public: {
      apiBase: process.env.NUXT_PUBLIC_API_BASE || '/api',
      amapKey: process.env.NUXT_PUBLIC_AMAP_KEY || '',
      amapSecurityJsCode: process.env.NUXT_PUBLIC_AMAP_SECURITY_JS_CODE || '',
      amapServiceHost: '/api/amap-service'
    }
  },
  nitro: {
    devProxy: {
      '/api': {
        target: 'http://localhost:8100',
        changeOrigin: true,
        prependPath: false
      }
    }
  }
})
