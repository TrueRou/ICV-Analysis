package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.RadarObject;
import fun.turou.icvanalysis.internal.util.RadarEnumUtil;
import fun.turou.icvanalysis.mapper.RadarObjectMapper;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;
import fun.turou.icvanalysis.payload.radar.RadarObjectResponse;
import fun.turou.icvanalysis.service.RadarObjectService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static fun.turou.icvanalysis.entity.table.RadarObjectTableDef.RADAR_OBJECT;

@Service
@RequiredArgsConstructor
public class RadarObjectServiceImpl implements RadarObjectService {

    private final RadarObjectMapper radarObjectMapper;

    @Override
    public PageResponse<RadarObjectResponse> query(RadarDataQueryRequest request) {
        QueryWrapper query = buildQuery(request);
        Page<RadarObject> result = radarObjectMapper.paginate(
                new Page<>(request.getPage(), request.getSize()), query);

        List<RadarObjectResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.of(records, result.getTotalRow(), request.getPage(), request.getSize());
    }

    @Override
    public long countBySessionId(String sessionId) {
        QueryWrapper query = QueryWrapper.create()
                .where(RADAR_OBJECT.SESSION_ID.eq(sessionId));
        return radarObjectMapper.selectCountByQuery(query);
    }

    private QueryWrapper buildQuery(RadarDataQueryRequest request) {
        QueryWrapper query = QueryWrapper.create()
                .orderBy(RADAR_OBJECT.TIMESTAMP.asc());

        if (request.getSessionId() != null && !request.getSessionId().isBlank()) {
            query.where(RADAR_OBJECT.SESSION_ID.eq(request.getSessionId()));
        }
        if (request.getStartTime() != null) {
            query.where(RADAR_OBJECT.TIMESTAMP.ge(request.getStartTime()));
        }
        if (request.getEndTime() != null) {
            query.where(RADAR_OBJECT.TIMESTAMP.le(request.getEndTime()));
        }
        return query;
    }

    private RadarObjectResponse toResponse(RadarObject obj) {
        return RadarObjectResponse.builder()
                .id(obj.getId())
                .sessionId(obj.getSessionId())
                .timestamp(obj.getTimestamp())
                .measCounter(obj.getMeasCounter())
                .objectId(obj.getObjectId())
                .nofObjects(obj.getNofObjects())
                .distLong(obj.getDistLong())
                .distLat(obj.getDistLat())
                .vrelLong(obj.getVrelLong())
                .vrelLat(obj.getVrelLat())
                .rcs(obj.getRcs())
                .dynProp(obj.getDynProp())
                .dynPropDesc(RadarEnumUtil.dynPropDesc(obj.getDynProp()))
                .probOfExist(obj.getProbOfExist())
                .probOfExistDesc(RadarEnumUtil.probOfExistDesc(obj.getProbOfExist()))
                .measState(obj.getMeasState())
                .arelLong(obj.getArelLong())
                .arelLat(obj.getArelLat())
                .orientationAngle(obj.getOrientationAngle())
                .objectLength(obj.getObjectLength())
                .objectWidth(obj.getObjectWidth())
                .objectClass(obj.getObjectClass())
                .objectClassDesc(RadarEnumUtil.objectClassDesc(obj.getObjectClass()))
                .collisionWarning(obj.getCollisionWarning())
                .build();
    }
}
