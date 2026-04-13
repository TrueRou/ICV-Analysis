package fun.turou.icvanalysis.payload.radar;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DataSessionCreateRequest {
    @NotBlank
    private String name;

    @NotBlank
    private String sensorType;

    private Integer sensorId = 0;

    @NotNull
    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String description;

    private String sourceType = "MANUAL";
}
