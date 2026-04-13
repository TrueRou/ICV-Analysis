# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

### Backend (Spring Boot / Gradle)
- Install/build: `cd backend && ./gradlew build`
- Run app locally: `cd backend && ./gradlew bootRun`
- Run all tests: `cd backend && ./gradlew test`
- Run a single test class: `cd backend && ./gradlew test --tests 'com.example.YourTest'`
- Run a single test method: `cd backend && ./gradlew test --tests 'com.example.YourTest.testMethod'`
- Build jar: `cd backend && ./gradlew bootJar`

### Frontend (Nuxt 4)
- Install deps: `cd frontend && pnpm install`
- Run dev server: `cd frontend && pnpm dev`
- Build production bundle: `cd frontend && pnpm build`
- Preview production build: `cd frontend && pnpm preview`
- Generate static output: `cd frontend && pnpm generate`

### Configuration
- Backend runtime config is driven by environment variables in `backend/.env.example` and defaults in `backend/src/main/resources/application.yml`.
- Default local ports: backend `8100`, frontend `3000`.

## Architecture

### Repository shape
- `backend/` is a Spring Boot 3.5 application using Java 21 and Gradle.
- `frontend/` is a Nuxt 4 app with Vue 3, Element Plus, Tailwind CSS v4, and DaisyUI.
- The repo currently has no top-level workspace tooling; backend and frontend are developed independently.

### Backend structure
- Entry point is `backend/src/main/java/fun/turou/icvanalysis/ICVAnalysisApplication.java`.
- The backend uses MyBatis-Flex for persistence. `@MapperScan` picks up mapper interfaces, and entities extend `Model<T>`, so the project mixes mapper-based access with MyBatis-Flex active-record style models.
- Primary keys are UUIDs. `ICVAnalysisApplication` registers a custom MyBatis-Flex key generator (`pkUuid`), and `UuidTypeHandler` handles UUID persistence.
- The main implemented domain is user auth/profile management:
  - `controller/UserController.java` exposes `/auth/register`, `/auth/token`, `/users/me`, and `/users/me` PATCH.
  - `service/impl/UserService.java` contains authentication, registration, profile updates, password hashing, and JWT generation/verification.
  - `mapper/UserMapper.java` and `entity/User.java` back the `tbl_user` table.
  - `payload/` contains request/response DTOs; `payload/common/CommonResponse` is the standard wrapped API response for most endpoints.
- Passwords are hashed with Argon2.
- JWTs are created and validated with Hutool JWT. Access and refresh tokens are distinguished by the `aud` payload (`accessor` vs `refresher`).
- Global exception handling is centralized in `internal/exception/ICVAnalysisExceptionHandler`.
- `ICVAnalysisCodeGenerator.java` exists for MyBatis-Flex code generation; treat generated model/mapper patterns as intentional when extending the data layer.

### Frontend structure
- The frontend is still at scaffold stage: the only app-level UI is `frontend/app/app.vue`.
- Nuxt SSR is disabled per the project README intent, but verify the current Nuxt config before making SSR-sensitive assumptions.
- Styling is initialized through `frontend/app/assets/css/main.css` with Tailwind CSS and DaisyUI, while `frontend/nuxt.config.ts` enables the Element Plus Nuxt module.
- There is not yet an established frontend feature/module structure beyond the base Nuxt app shell.

## Project-specific notes
- README identifies the intended stack as Spring Boot + MyBatis-Flex + MySQL + Redis + JWT + Hutool on the backend, and Vue 3 + Nuxt 3/4 + Pinia + Element Plus on the frontend. Verify Redis/Pinia integration in code before assuming they are already wired up.
- There is currently no backend test directory and no frontend test or lint script defined in `frontend/package.json`. If you add tests or linting, also update the commands section here.
