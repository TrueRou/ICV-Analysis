package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table("data_session")
public class DataSession extends Model<DataSession> {

    @Id(keyType = KeyType.Generator, value = "pkUuid")
    private String id;

    private String name;

    private String sensorType;

    private Integer sensorId;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String description;

    private String sourceType;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
