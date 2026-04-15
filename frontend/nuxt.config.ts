// https://nuxt.com/docs/api/configuration/nuxt-config
export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',
  devtools: { enabled: true },
  ssr: false,
  modules: ['@element-plus/nuxt'],
  runtimeConfig: {
    public: {
      apiBase: 'http://localhost:8100',
      amapKey: '',
      amapSecurityJsCode: '',
      amapServiceHost: '/api/amap-service'
    }
  }
})
