package fun.turou.icvanalysis.payload.radar;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataSessionResponse {
    private String id;
    private String name;
    private String sensorType;
    private Integer sensorId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String description;
    private String sourceType;
    private Long objectCount;
    private Long clusterCount;
    private LocalDateTime createdAt;
}
