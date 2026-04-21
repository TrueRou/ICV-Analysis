import uuid
from datetime import date
from pathlib import Path

from loguru import logger

from icvanalysis.infra import settings


class ImageStorageService:
    def __init__(self, base_path: str | None = None):
        self.base_path = Path(base_path or settings.image_storage_path)

    def store_image(
        self,
        camera_id: str,
        image_bytes: bytes,
        fmt: str = "jpg",
        variant: str = "main",
        file_uuid: str | None = None,
    ) -> str:
        date_path = date.today().strftime("%Y/%m/%d")
        filename = f"{file_uuid or uuid.uuid4()}.{fmt.lower()}"
        directory = self.base_path / camera_id / variant / date_path
        directory.mkdir(parents=True, exist_ok=True)

        file_path = directory / filename
        file_path.write_bytes(image_bytes)

        relative = f"{camera_id}/{variant}/{date_path}/{filename}"
        logger.debug("图片已保存: {}", relative)
        return relative

    def get_image_path(self, relative_path: str) -> Path:
        return self.base_path / relative_path

    def delete_image(self, relative_path: str) -> bool:
        try:
            path = self.get_image_path(relative_path)
            if path.exists():
                path.unlink()
                return True
            return False
        except OSError as e:
            logger.error("删除图片失败: {}", e)
            return False


image_storage_service = ImageStorageService()
