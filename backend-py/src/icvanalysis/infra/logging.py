import logging
import sys
from pathlib import Path
from typing import TYPE_CHECKING, Callable

from loguru import logger

from icvanalysis.infra import settings

if TYPE_CHECKING:
    from loguru import Record


def source(name: str = "", function: str = "") -> Callable[["Record"], None]:
    def _source(record: "Record") -> None:
        record["name"] = name
        record["function"] = function
        record["line"] = ""  # type: ignore

    return _source


class InterceptHandler(logging.Handler):
    def emit(self, record: logging.LogRecord):
        try:
            level = logger.level(record.levelname).name
        except ValueError:
            level = record.levelno

        frame, depth = logging.currentframe(), 2
        while frame and frame.f_code.co_filename == logging.__file__:
            frame = frame.f_back
            depth += 1

        logger.patch(source()).opt(depth=depth, exception=record.exc_info).log(level, record.getMessage())


def get_logger_path() -> str:
    logger_folder = Path(settings.storage_path)
    logger_folder.mkdir(parents=True, exist_ok=True)
    return str(logger_folder / "icvanalysis.log")


def init_logger():
    logger.remove()

    log_level = settings.log_level.upper()

    logger.add(sys.stdout, backtrace=False, diagnose=False, colorize=True, enqueue=True, level=log_level)
    logger.add(get_logger_path(), backtrace=True, colorize=False, enqueue=True, level=log_level)

    loggers = (logging.getLogger(name) for name in logging.root.manager.loggerDict if name.startswith("uvicorn."))
    for uvicorn_logger in loggers:
        uvicorn_logger.handlers = []

    intercept_handler = InterceptHandler()
    logging.getLogger("uvicorn").handlers = [intercept_handler]
