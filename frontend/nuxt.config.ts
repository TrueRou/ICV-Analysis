import tailwindcss from '@tailwindcss/vite'

export default defineNuxtConfig({
    compatibilityDate: '2025-07-15',
    devtools: { enabled: true },
    ssr: false,
    css: ['~/assets/css/main.css'],
    vite: {
        plugins: [tailwindcss()],
        optimizeDeps: {
            include: [
                'dayjs', // CJS
                'dayjs/plugin/*.js',
                'lodash-unified',
                '@element-plus/icons-vue',
                '@vue/devtools-core',
                '@vue/devtools-kit',
            ],
        },
    },
    modules: ['@element-plus/nuxt', '@nuxt/eslint'],
    eslint: {
        config: {
            standalone: false, // <---
        },
    },
    runtimeConfig: {
        public: {
            wsBase: 'http://localhost:8100',
            amapKey: '',
            amapSecurityJsCode: '',
            amapServiceHost: '/api/amap-service',
        },
    },
    nitro: {
        devProxy: {
            '/api': {
                target: 'http://localhost:8100',
                changeOrigin: true,
                prependPath: false,
            },
            '/py-api': {
                target: 'http://localhost:8000',
                changeOrigin: true,
                prependPath: false,
            },
        },
    },
    experimental: {
        serverAppConfig: false,
    },
})
