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
      amapKey: '',
      amapSecurityJsCode: '',
      amapServiceHost: '/api/amap-service'
    }
  }
})