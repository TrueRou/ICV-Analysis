from contextlib import asynccontextmanager
from typing import AsyncGenerator

from fastapi import FastAPI
from loguru import logger

from icvanalysis.api.middleware import cors, error
from icvanalysis.api.router import router as api_router
from icvanalysis.infra import engine, logging, settings

logging.init_logger()


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncGenerator:
    logger.patch(logging.source("", "")).info(f"Listening at http://{settings.app_host}:{settings.app_port}")
    await engine.init_db()
    yield
    await engine.db_engine.dispose()


def create_app() -> FastAPI:
    openapi_url = "/openapi.json" if settings.app_debug else None
    app = FastAPI(title="ICV Analysis", version="0.1.0", lifespan=lifespan, openapi_url=openapi_url)

    @app.get("/")
    async def root():
        return {"message": "ICV Analysis Video Processing API"}

    cors.add_middleware(app)
    error.add_middleware(app)
    error.add_exception_handler(app)
    app.include_router(api_router)

    return app


asgi_app = create_app()
