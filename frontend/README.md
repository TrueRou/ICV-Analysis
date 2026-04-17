# ICV Analysis Frontend

## Current scope

This frontend now includes a demo-ready monitoring dashboard for Front-end A:

- AMap loading and proxy configuration
- Real-time vehicle position display
- Historical trajectory playback
- Timeline-based analysis mode for key moments

The current data source is local mock data in `app/composables/useMonitorDemo.ts`, so the UI can be demonstrated before backend GNSS and replay APIs are ready.

## Setup

1. Install dependencies:

```bash
pnpm install
```

2. Create a local env file from the example:

```bash
cp .env.example .env
```

3. Fill in your AMap credentials in `.env`:

```env
NUXT_PUBLIC_AMAP_KEY=your_amap_web_key
NUXT_PUBLIC_AMAP_SECURITY_JS_CODE=your_amap_security_js_code
NUXT_PUBLIC_AMAP_SERVICE_HOST=/api/amap-service
```

## Development

Run the local dev server on `http://localhost:3000`:

```bash
pnpm dev
```

## Production build

```bash
pnpm build
pnpm preview
```
