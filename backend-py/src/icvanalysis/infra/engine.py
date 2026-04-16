import json

from alembic import command
from alembic.config import Config as AlembicConfig
from loguru import logger
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.ext.asyncio import AsyncEngine, async_sessionmaker, create_async_engine
from sqlmodel.ext.asyncio.session import AsyncSession

from icvanalysis.infra import logging, settings

db_engine: AsyncEngine = create_async_engine(
    settings.database_url,
    future=True,
    pool_size=10,
    pool_pre_ping=True,
    pool_recycle=3600,
    max_overflow=20,
    json_serializer=lambda val: json.dumps(val, ensure_ascii=False, default=str),
)

db_session = async_sessionmaker(bind=db_engine, class_=AsyncSession, expire_on_commit=False)


async def get_db():
    async with db_session() as session:
        try:
            yield session
            await session.commit()
        except Exception as e:
            await session.rollback()
            raise e
        finally:
            await session.close()


async def init_db() -> None:
    def _execute_upgrade(connection):
        cfg = AlembicConfig(config_args={"script_location": "alembic"})
        cfg.attributes["connection"] = connection
        command.upgrade(cfg, "head")

    db_str = "{}://{}:{}/{}".format(
        db_engine.url.get_backend_name(),
        db_engine.url.host,
        db_engine.url.port,
        db_engine.url.database,
    )

    try:
        async with db_engine.begin() as conn:
            await conn.run_sync(_execute_upgrade)
        logger.patch(logging.source()).info("Database prepared at {}", db_str)
    except (SQLAlchemyError, OSError):
        logger.patch(logging.source()).error("Failed to connect to the database at {}", db_str)
