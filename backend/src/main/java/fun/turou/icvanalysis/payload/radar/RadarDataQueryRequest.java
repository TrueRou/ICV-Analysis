package fun.turou.icvanalysis.payload.radar;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RadarDataQueryRequest {
    private String sessionId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer sensorId;

    @Min(1)
    private Integer page = 1;

    @Min(1)
    private Integer size = 50;
}
