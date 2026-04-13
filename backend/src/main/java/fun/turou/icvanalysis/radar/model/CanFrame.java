package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CanFrame {
    private int canId;
    private byte[] data;
    private long timestampMs;

    public int getBaseMessageId(int sensorId) {
        return canId - sensorId * 0x10;
    }

    public int length() {
        return data != null ? data.length : 0;
    }
}
