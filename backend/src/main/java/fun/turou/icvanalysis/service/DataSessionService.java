package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.DataSession;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.DataSessionCreateRequest;
import fun.turou.icvanalysis.payload.radar.DataSessionResponse;

import java.util.List;

public interface DataSessionService {

    DataSession create(DataSessionCreateRequest request);

    DataSessionResponse getById(String id);

    PageResponse<DataSessionResponse> list(int page, int size, String sensorType);

    void delete(String id);

    List<DataSessionResponse> listAll();
}
