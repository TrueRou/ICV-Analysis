package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarClusterResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;

public interface RadarClusterService {

    PageResponse<RadarClusterResponse> query(RadarDataQueryRequest request);

    long countBySessionId(String sessionId);
}
