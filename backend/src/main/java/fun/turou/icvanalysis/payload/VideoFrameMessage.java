package fun.turou.icvanalysis.payload;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VideoFrameMessage {

    @JsonProperty("camera_id")
    @JsonAlias("cameraId")
    private String cameraId;

    @JsonProperty("frame_number")
    @JsonAlias("frameNo")
    private Long frameNumber;

    @JsonProperty("timestamp")
    private Double timestamp;

    @JsonProperty("datetime")
    private LocalDateTime datetime;

    @JsonProperty("image_format")
    @JsonAlias("imageFormat")
    private String imageFormat;

    @JsonProperty("width")
    private Integer width;

    @JsonProperty("height")
    private Integer height;

    @JsonProperty("image_data")
    @JsonAlias("imageData")
    private String imageData;

    @JsonProperty("compressed_width")
    @JsonAlias("compressedWidth")
    private Integer compressedWidth;

    @JsonProperty("compressed_height")
    @JsonAlias("compressedHeight")
    private Integer compressedHeight;

    @JsonProperty("original_size")
    @JsonAlias("originalSize")
    private Long originalSize;

    @JsonProperty("compressed_size")
    @JsonAlias("compressedSize")
    private Long compressedSize;

    @JsonProperty("compression_ratio")
    @JsonAlias("compressionRatio")
    private Double compressionRatio;

    @JsonProperty("quality")
    private Integer quality;

    public byte[] getImageBytes() {
        if (imageData == null || imageData.isEmpty()) {
            return null;
        }
        return java.util.Base64.getDecoder().decode(imageData);
    }

    public Instant getTimestampAsInstant() {
        if (timestamp == null) {
            return null;
        }
        long seconds = timestamp.longValue();
        long nanos = (long) ((timestamp - seconds) * 1_000_000_000);
        return Instant.ofEpochSecond(seconds, nanos);
    }
}
