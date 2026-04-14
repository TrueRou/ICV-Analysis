// https://nuxt.com/docs/api/configuration/nuxt-config
export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',
  devtools: { enabled: true },
  ssr: false,
  modules: ['@element-plus/nuxt'],
  runtimeConfig: {
    public: {
      apiBase: '/api',
      amapKey: '',
      amapSecurityJsCode: '',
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