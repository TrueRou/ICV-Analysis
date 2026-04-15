# Front-end A Handoff

## What this part covers

This folder contains the Front-end A implementation for the right-side map area:

- AMap loading and map container
- Vehicle current position rendering
- Historical trajectory rendering
- Playback controls and timeline
- Analysis panel for selected time point targets
- Login, current user info, and access summary
- GNSS / lidar / millimeter-wave data source status

The current implementation is now wired for real backend APIs first, with the monitoring UI centered on:

- `GET /gnss/data`
- `GET /gnss/data/range`
- `POST /auth/token`
- `GET /users/me`
- `GET /users/me/access`

## Recommended merge target

If Front-end B keeps the same Nuxt structure shown in the screenshot, these folders are the main ones to merge:

- `frontend/app/pages`
- `frontend/app/components`
- `frontend/app/composables`
- `frontend/app/types`

## Main files

### Pages

- `app/pages/index.vue`
  - Main monitoring page entry
- `app/pages/playback.vue`
  - Playback-first entry page

### Components

- `app/components/MonitorWorkspace.vue`
  - Main split layout aligned with the prototype style
  - Left side contains account status and control area
  - Right side is the Front-end A map work area
- `app/components/AmapMonitorMap.vue`
  - AMap rendering and trajectory overlays
- `app/components/ControlPanel.vue`
  - Left-side account login, backend status, vehicle status, and key-event panel
- `app/components/TimelineBar.vue`
  - Bottom playback bar

### Logic

- `app/composables/useMonitorLive.ts`
  - Real backend-driven monitoring logic
- `app/composables/useBackendApi.ts`
  - Frontend API request layer
- `app/composables/useAmap.ts`
  - AMap SDK loader
- `app/types/api.ts`
  - Backend response types
- `app/types/monitor.ts`
  - Shared types for monitor data

## Runtime config

Please create `.env` in `frontend/` and configure:

```env
NUXT_PUBLIC_API_BASE=http://localhost:8100
NUXT_PUBLIC_AMAP_KEY=your_amap_web_key
NUXT_PUBLIC_AMAP_SECURITY_JS_CODE=your_amap_security_js_code
NUXT_PUBLIC_AMAP_SERVICE_HOST=/api/amap-service
```

Notes:

- Frontend dev server runs on `http://localhost:3000`
- Backend API server runs on `http://localhost:8100`
- So the browser opens `3000`, but frontend requests should target `8100`

## Integration suggestion with Front-end B

If Front-end B already owns the left-side video/control layout:

1. Keep `AmapMonitorMap.vue`, `TimelineBar.vue`, `useMonitorLive.ts`, `useBackendApi.ts`, `useAmap.ts`, and `monitor.ts`
2. Copy the right-side map stage structure from `MonitorWorkspace.vue`
3. Keep `ControlPanel.vue` if account status and data source summary are useful in the merged UI

If Front-end B wants to keep the current full-page shell:

1. Mount `MonitorWorkspace.vue` directly
2. Or extract only the right-side `<main class="workspace__right"> ... </main>` area

## Data replacement points later

## Data/API alignment checklist

### With Front-end B

- Page slot ownership: left-side video area belongs to Front-end B, right-side map area belongs to Front-end A
- Shared layout boundary: `MonitorWorkspace.vue`
- Whether Front-end B wants to keep the current page shell or only embed the map-stage section
- Shared display states:
  - current playback time
  - selected analysis point
  - current vehicle status
  - whether page is in realtime / playback / analysis mode

### With backend teammates

- Auth flow:
  - `POST /auth/token`
  - `GET /users/me`
  - `GET /users/me/access`
- GNSS fields:
  - `id`
  - `timestamp`
  - `latitude`
  - `longitude`
  - `heading`
  - `v`
  - `status`
  - `nsv1`
  - `nsv2`
- Playback query contract:
  - `GET /gnss/data/range?startTime=...&endTime=...`
  - time format must stay `yyyy-MM-dd HH:mm:ss`
- Optional analysis-side summaries:
  - `GET /lidar/laser/scans`
  - `GET /lidar/mw/scans`

### Current status

- Build verified locally with `pnpm build`
- Frontend A page is ready to submit as a feature branch
