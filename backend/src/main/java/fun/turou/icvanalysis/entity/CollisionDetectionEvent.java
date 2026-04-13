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
@Table("collision_detection_event")
public class CollisionDetectionEvent extends Model<CollisionDetectionEvent> {

    @Id(keyType = KeyType.Generator, value = "pkUuid")
    private String id;

    private String sessionId;

    private LocalDateTime timestamp;

    private Integer regionId;

    private Integer warningLevel;

    private Integer nofObjects;

    private Double point1X;

    private Double point1Y;

    private Double point2X;

    private Double point2Y;

    private LocalDateTime createdAt;
}
