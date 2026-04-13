package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ObjectStatusData;

/**
 * Parser for Object_0_Status message (0x60A).
 * <p>
 * Contains object list header: number of objects, measurement counter.
 */
public class ObjectStatusParser {

    public ObjectStatusData parse(byte[] data) {
        return ObjectStatusData.builder()
                .nofObjects(CanBitUtil.extractUnsigned(data, 0, 8))
                .measCounter(CanBitUtil.extractUnsigned(data, 24, 16))
                .interfaceVersion(CanBitUtil.extractUnsigned(data, 36, 4))
                .build();
    }
}
