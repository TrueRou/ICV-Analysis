package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.DataSession;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.DataSessionMapper;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.DataSessionCreateRequest;
import fun.turou.icvanalysis.payload.radar.DataSessionResponse;
import fun.turou.icvanalysis.service.DataSessionService;
import fun.turou.icvanalysis.service.RadarClusterService;
import fun.turou.icvanalysis.service.RadarObjectService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import static fun.turou.icvanalysis.entity.table.DataSessionTableDef.DATA_SESSION;

@Service
@RequiredArgsConstructor
public class DataSessionServiceImpl implements DataSessionService {

    private final DataSessionMapper dataSessionMapper;
    private final RadarObjectService radarObjectService;
    private final RadarClusterService radarClusterService;

    @Override
    public DataSession create(DataSessionCreateRequest request) {
        DataSession session = DataSession.builder()
                .name(request.getName())
                .sensorType(request.getSensorType())
                .sensorId(request.getSensorId())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .description(request.getDescription())
                .sourceType(request.getSourceType())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        dataSessionMapper.insert(session);
        return session;
    }

    @Override
    public DataSessionResponse getById(String id) {
        DataSession session = dataSessionMapper.selectOneById(id);
        if (session == null) {
            throw new ICVAnalysisException(HttpStatus.NOT_FOUND, "Session not found: " + id);
        }
        return toResponse(session);
    }

    @Override
    public PageResponse<DataSessionResponse> list(int page, int size, String sensorType) {
        QueryWrapper query = QueryWrapper.create()
                .orderBy(DATA_SESSION.CREATED_AT.desc());
        if (sensorType != null && !sensorType.isBlank()) {
            query.where(DATA_SESSION.SENSOR_TYPE.eq(sensorType));
        }

        Page<DataSession> result = dataSessionMapper.paginate(new Page<>(page, size), query);
        List<DataSessionResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.of(records, result.getTotalRow(), page, size);
    }

    @Override
    public void delete(String id) {
        DataSession session = dataSessionMapper.selectOneById(id);
        if (session == null) {
            throw new ICVAnalysisException(HttpStatus.NOT_FOUND, "Session not found: " + id);
        }
        dataSessionMapper.deleteById(id);
    }

    @Override
    public List<DataSessionResponse> listAll() {
        QueryWrapper query = QueryWrapper.create()
                .orderBy(DATA_SESSION.CREATED_AT.desc());
        return dataSessionMapper.selectListByQuery(query).stream()
                .map(this::toResponse)
                .toList();
    }

    private DataSessionResponse toResponse(DataSession session) {
        return DataSessionResponse.builder()
                .id(session.getId())
                .name(session.getName())
                .sensorType(session.getSensorType())
                .sensorId(session.getSensorId())
                .startTime(session.getStartTime())
                .endTime(session.getEndTime())
                .description(session.getDescription())
                .sourceType(session.getSourceType())
                .objectCount(radarObjectService.countBySessionId(session.getId()))
                .clusterCount(radarClusterService.countBySessionId(session.getId()))
                .createdAt(session.getCreatedAt())
                .build();
    }
}
