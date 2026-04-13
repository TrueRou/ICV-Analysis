package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;
import fun.turou.icvanalysis.payload.radar.RadarObjectResponse;

public interface RadarObjectService {

    PageResponse<RadarObjectResponse> query(RadarDataQueryRequest request);

    long countBySessionId(String sessionId);
}
