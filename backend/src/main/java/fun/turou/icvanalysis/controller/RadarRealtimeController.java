package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Real-time radar data monitoring endpoint.
 * Reads latest cached radar data from Redis.
 */
@RestController
@RequestMapping("/api/radar/realtime")
@RequiredArgsConstructor
public class RadarRealtimeController {

    private final RedisTemplate<String, Object> redisTemplate;

    @GetMapping("/state/{sessionId}")
    public CommonResponse<Object> getLatestState(@PathVariable String sessionId) {
        Object state = redisTemplate.opsForValue().get("radar:latest:state:" + sessionId);
        return CommonResponse.success(state);
    }

    @GetMapping("/objects/{sessionId}")
    public CommonResponse<List<Object>> getLatestObjects(@PathVariable String sessionId) {
        Set<String> keys = redisTemplate.keys("radar:latest:objects:" + sessionId + ":*");
        if (keys == null || keys.isEmpty()) {
            return CommonResponse.success(Collections.emptyList());
        }
        List<Object> objects = new ArrayList<>();
        for (String key : keys) {
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj != null) {
                objects.add(obj);
            }
        }
        return CommonResponse.success(objects);
    }

    @GetMapping("/clusters/{sessionId}")
    public CommonResponse<List<Object>> getLatestClusters(@PathVariable String sessionId) {
        Set<String> keys = redisTemplate.keys("radar:latest:clusters:" + sessionId + ":*");
        if (keys == null || keys.isEmpty()) {
            return CommonResponse.success(Collections.emptyList());
        }
        List<Object> clusters = new ArrayList<>();
        for (String key : keys) {
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj != null) {
                clusters.add(obj);
            }
        }
        return CommonResponse.success(clusters);
    }
}
