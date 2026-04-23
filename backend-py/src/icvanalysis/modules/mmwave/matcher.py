from __future__ import annotations

import bisect
import json
import re
from collections import defaultdict
from datetime import datetime
from pathlib import Path

from loguru import logger

from icvanalysis.infra.models import MmWaveObject

_DYN_PROP_REVERSE: dict[str, int] = {
    "移动": 0, "静止": 1, "来向": 2, "可能静止": 3,
    "未知": 4, "横穿静止": 5, "横穿移动": 6, "停止": 7,
}

_FLOAT_RE = re.compile(r"^([+-]?\d+(?:\.\d+)?)")


def _parse_float_with_unit(s: str) -> float:
    m = _FLOAT_RE.match(s)
    return float(m.group(1)) if m else 0.0


class TimeMatcher:
    __slots__ = ("_sorted_ts", "_by_ts")

    def __init__(self, sorted_ts: list[int], by_ts: dict[int, list[MmWaveObject]]):
        self._sorted_ts = sorted_ts
        self._by_ts = by_ts

    @classmethod
    def build(cls, objects: list[MmWaveObject]) -> TimeMatcher:
        by_ts: dict[int, list[MmWaveObject]] = defaultdict(list)
        for obj in objects:
            if obj.timestamp is None:
                continue
            ts_ms = int(obj.timestamp.timestamp() * 1000)
            by_ts[ts_ms].append(obj)
        sorted_ts = sorted(by_ts)
        return cls(sorted_ts, dict(by_ts))

    @classmethod
    def from_json(cls, json_path: str | Path) -> TimeMatcher | None:
        path = Path(json_path)
        if not path.is_file():
            logger.warning("毫米波 JSON 文件不存在: {}", path)
            return None

        raw = json.loads(path.read_text(encoding="utf-8"))
        data_list = raw if isinstance(raw, list) else raw.get("data", [])

        objects: list[MmWaveObject] = []
        for frame in data_list:
            time_str = frame.get("time", "")
            if not time_str:
                continue
            try:
                ts_dt = datetime.strptime(time_str, "%Y-%m-%d %H:%M:%S.%f")
            except ValueError:
                try:
                    ts_dt = datetime.strptime(time_str, "%Y-%m-%d %H:%M:%S")
                except ValueError:
                    continue

            for obj_data in frame.get("objects", []):
                objects.append(MmWaveObject(
                    scan_id=0,
                    timestamp=ts_dt,
                    object_id=int(obj_data.get("id", 0)),
                    dist_long=_parse_float_with_unit(str(obj_data.get("xDistance", "0"))),
                    dist_lat=_parse_float_with_unit(str(obj_data.get("yDistance", "0"))),
                    vrel_long=_parse_float_with_unit(str(obj_data.get("xSpeed", "0"))),
                    vrel_lat=_parse_float_with_unit(str(obj_data.get("ySpeed", "0"))),
                    rcs=_parse_float_with_unit(str(obj_data.get("rcs", "0"))),
                    dyn_prop=_DYN_PROP_REVERSE.get(str(obj_data.get("dyn_prop", "未知")), 4),
                    created_at=datetime.now(),
                ))

        if not objects:
            logger.warning("JSON 文件中未解析到任何毫米波对象: {}", path)
            return None

        logger.info("从 JSON 加载 {} 条毫米波对象", len(objects))
        return cls.build(objects)

    @property
    def empty(self) -> bool:
        return len(self._sorted_ts) == 0

    def match(self, frame_ts_ms: int, tolerance_ms: int = 120) -> tuple[list[MmWaveObject], int] | None:
        """Return (objects, matched_ts_ms) or None."""
        if not self._sorted_ts:
            return None
        idx = bisect.bisect_left(self._sorted_ts, frame_ts_ms)
        best_ts: int | None = None
        best_diff = tolerance_ms + 1

        for candidate_idx in (idx - 1, idx):
            if 0 <= candidate_idx < len(self._sorted_ts):
                diff = abs(self._sorted_ts[candidate_idx] - frame_ts_ms)
                if diff < best_diff:
                    best_diff = diff
                    best_ts = self._sorted_ts[candidate_idx]

        if best_ts is not None and best_diff <= tolerance_ms:
            return self._by_ts[best_ts], best_ts
        return None
