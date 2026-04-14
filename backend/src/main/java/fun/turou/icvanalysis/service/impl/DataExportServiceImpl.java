package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.RadarObject;
import fun.turou.icvanalysis.mapper.RadarObjectMapper;
import fun.turou.icvanalysis.service.DataExportService;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

import static fun.turou.icvanalysis.entity.table.RadarObjectTableDef.RADAR_OBJECT;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataExportServiceImpl implements DataExportService {

    private final RadarObjectMapper radarObjectMapper;

    @Override
    public List<RadarObject> exportObjectsToJson(String sessionId) {
        return queryObjects(sessionId);
    }

    private List<RadarObject> queryObjects(String sessionId) {
        return radarObjectMapper.selectListByQuery(QueryWrapper.create()
                .where(RADAR_OBJECT.SESSION_ID.eq(sessionId))
                .orderBy(RADAR_OBJECT.TIMESTAMP.asc()));
    }
}
