package fun.turou.icvanalysis.radar;

/**
 * CAN frame bit-level extraction utility.
 * <p>
 * ARS408 CAN data uses big-endian (Motorola) byte order.
 * Bit numbering: byte0[7..0], byte1[15..8], byte2[23..16], ...
 * i.e., bit N is in byte (N / 8) at bit position (N % 8) where bit 7 is MSB.
 */
public final class CanBitUtil {

    private CanBitUtil() {
    }

    /**
     * Extract an unsigned integer value from CAN data bytes.
     * Uses Motorola (big-endian) bit numbering as specified in the ARS408 protocol.
     *
     * @param data     CAN data bytes (up to 8 bytes)
     * @param startBit start bit in Motorola bit numbering
     * @param length   number of bits to extract
     * @return unsigned integer value
     */
    public static int extractUnsigned(byte[] data, int startBit, int length) {
        if (length <= 0 || length > 32) {
            throw new IllegalArgumentException("Bit length must be 1-32, got: " + length);
        }

        int result = 0;
        int bitsRead = 0;

        // Convert Motorola start bit to byte/bit position
        int currentBit = startBit;

        while (bitsRead < length) {
            int bytePos = currentBit / 8;
            int bitPos = currentBit % 8;

            if (bytePos >= data.length) {
                break;
            }

            int bitValue = (data[bytePos] >> bitPos) & 0x01;
            result |= (bitValue << (length - 1 - bitsRead));

            bitsRead++;
            currentBit = nextMotorolaBit(currentBit);
        }

        return result;
    }

    /**
     * Extract a signed integer value from CAN data bytes using two's complement.
     */
    public static int extractSigned(byte[] data, int startBit, int length) {
        int raw = extractUnsigned(data, startBit, length);
        int signBit = 1 << (length - 1);
        if ((raw & signBit) != 0) {
            raw -= (1 << length);
        }
        return raw;
    }

    /**
     * Extract a physical value with offset and resolution.
     * physical = raw * resolution + offset
     */
    public static double extractPhysical(byte[] data, int startBit, int length,
                                         double resolution, double offset) {
        int raw = extractUnsigned(data, startBit, length);
        return raw * resolution + offset;
    }

    /**
     * Extract a signed physical value.
     */
    public static double extractSignedPhysical(byte[] data, int startBit, int length,
                                               double resolution, double offset) {
        int raw = extractSigned(data, startBit, length);
        return raw * resolution + offset;
    }

    /**
     * Calculate the next bit position in Motorola (big-endian) bit numbering.
     * In Motorola format, bits count down within a byte, then jump to the next byte.
     */
    private static int nextMotorolaBit(int currentBit) {
        int bytePos = currentBit / 8;
        int bitPos = currentBit % 8;

        if (bitPos == 0) {
            // Move to next byte, start at bit 7
            return (bytePos + 1) * 8 + 7;
        } else {
            return currentBit - 1;
        }
    }

    /**
     * Convert a hex string to byte array.
     * e.g., "0102030405060708" -> byte[]{0x01, 0x02, ...}
     */
    public static byte[] hexToBytes(String hex) {
        hex = hex.replaceAll("\\s+", "");
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    /**
     * Convert byte array to hex string.
     */
    public static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }
}
