package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ObjectExtendedData;

/**
 * Parser for Object_3_Extended message (0x60D).
 * <p>
 * Contains extended object properties: acceleration, orientation, size, classification.
 * Bit layout per ARS408 technical documentation Table 50/51.
 */
public class ObjectExtendedParser {

    public ObjectExtendedData parse(byte[] data) {
        int objectId = CanBitUtil.extractUnsigned(data, 0, 8);

        // Obj_ArelLong: start bit 10, length 11, resolution 0.01, offset -10.0
        double arelLong = CanBitUtil.extractPhysical(data, 10, 11, 0.01, -10.0);

        // Obj_ArelLat: start bit 22, length 9, resolution 0.01, offset -2.5
        double arelLat = CanBitUtil.extractPhysical(data, 22, 9, 0.01, -2.5);

        // Obj_Class: start bit 24, length 3
        int objectClass = CanBitUtil.extractUnsigned(data, 24, 3);

        // Obj_OrientationAngle: start bit 40, length 10, resolution 0.4, offset -180.0
        double orientationAngle = CanBitUtil.extractPhysical(data, 40, 10, 0.4, -180.0);

        // Obj_Length: start bit 49, length 8, resolution 0.2, offset 0
        double objectLength = CanBitUtil.extractPhysical(data, 49, 8, 0.2, 0.0);

        // Obj_Width: start bit 56, length 8, resolution 0.2, offset 0
        double objectWidth = CanBitUtil.extractPhysical(data, 56, 8, 0.2, 0.0);

        return ObjectExtendedData.builder()
                .objectId(objectId)
                .arelLong(arelLong)
                .arelLat(arelLat)
                .orientationAngle(orientationAngle)
                .objectLength(objectLength)
                .objectWidth(objectWidth)
                .objectClass(objectClass)
                .build();
    }
}
