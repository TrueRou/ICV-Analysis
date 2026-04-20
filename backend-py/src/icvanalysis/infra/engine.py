import json

from sqlalchemy.ext.asyncio import AsyncEngine, async_sessionmaker, create_async_engine
from sqlmodel.ext.asyncio.session import AsyncSession

from icvanalysis.infra import settings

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
