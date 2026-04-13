package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.RadarCluster;
import fun.turou.icvanalysis.internal.util.RadarEnumUtil;
import fun.turou.icvanalysis.mapper.RadarClusterMapper;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarClusterResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;
import fun.turou.icvanalysis.service.RadarClusterService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static fun.turou.icvanalysis.entity.table.RadarClusterTableDef.RADAR_CLUSTER;

@Service
@RequiredArgsConstructor
public class RadarClusterServiceImpl implements RadarClusterService {

    private final RadarClusterMapper radarClusterMapper;

    @Override
    public PageResponse<RadarClusterResponse> query(RadarDataQueryRequest request) {
        QueryWrapper query = buildQuery(request);
        Page<RadarCluster> result = radarClusterMapper.paginate(
                new Page<>(request.getPage(), request.getSize()), query);

        List<RadarClusterResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.of(records, result.getTotalRow(), request.getPage(), request.getSize());
    }

    @Override
    public long countBySessionId(String sessionId) {
        QueryWrapper query = QueryWrapper.create()
                .where(RADAR_CLUSTER.SESSION_ID.eq(sessionId));
        return radarClusterMapper.selectCountByQuery(query);
    }

    private QueryWrapper buildQuery(RadarDataQueryRequest request) {
        QueryWrapper query = QueryWrapper.create()
                .orderBy(RADAR_CLUSTER.TIMESTAMP.asc());

        if (request.getSessionId() != null && !request.getSessionId().isBlank()) {
            query.where(RADAR_CLUSTER.SESSION_ID.eq(request.getSessionId()));
        }
        if (request.getStartTime() != null) {
            query.where(RADAR_CLUSTER.TIMESTAMP.ge(request.getStartTime()));
        }
        if (request.getEndTime() != null) {
            query.where(RADAR_CLUSTER.TIMESTAMP.le(request.getEndTime()));
        }
        return query;
    }

    private RadarClusterResponse toResponse(RadarCluster cluster) {
        return RadarClusterResponse.builder()
                .id(cluster.getId())
                .sessionId(cluster.getSessionId())
                .timestamp(cluster.getTimestamp())
                .measCounter(cluster.getMeasCounter())
                .clusterId(cluster.getClusterId())
                .nofClustersNear(cluster.getNofClustersNear())
                .nofClustersFar(cluster.getNofClustersFar())
                .distLong(cluster.getDistLong())
                .distLat(cluster.getDistLat())
                .vrelLong(cluster.getVrelLong())
                .vrelLat(cluster.getVrelLat())
                .rcs(cluster.getRcs())
                .dynProp(cluster.getDynProp())
                .dynPropDesc(RadarEnumUtil.dynPropDesc(cluster.getDynProp()))
                .pdh0(cluster.getPdh0())
                .ambigState(cluster.getAmbigState())
                .ambigStateDesc(RadarEnumUtil.ambigStateDesc(cluster.getAmbigState()))
                .invalidState(cluster.getInvalidState())
                .build();
    }
}
