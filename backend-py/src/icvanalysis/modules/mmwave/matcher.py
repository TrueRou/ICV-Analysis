from __future__ import annotations

import bisect
from collections import defaultdict

from icvanalysis.infra.models import MmWaveObject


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

    @property
    def empty(self) -> bool:
        return len(self._sorted_ts) == 0

    def match(self, frame_ts_ms: int, tolerance_ms: int = 50) -> list[MmWaveObject] | None:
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
            return self._by_ts[best_ts]
        return None
