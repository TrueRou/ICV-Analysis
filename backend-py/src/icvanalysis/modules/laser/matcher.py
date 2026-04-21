from __future__ import annotations

from dataclasses import dataclass

import numpy as np


@dataclass
class FrameData:
    frame_index: int
    timestamp_start: float
    timestamp_end: float
    xyz: np.ndarray
    intensities: np.ndarray


class LaserFrameMatcher:
    def __init__(self, frames: list[FrameData]):
        self._frames = sorted(frames, key=lambda f: f.timestamp_start)
        self._idx = 0

    @property
    def empty(self) -> bool:
        return len(self._frames) == 0

    def match(self, target_ts: float) -> FrameData | None:
        if not self._frames:
            return None
        while self._idx < len(self._frames):
            frame = self._frames[self._idx]
            if frame.timestamp_end >= target_ts:
                return frame
            self._idx += 1
        return None

    def reset(self) -> None:
        self._idx = 0
