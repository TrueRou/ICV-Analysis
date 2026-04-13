package fun.turou.icvanalysis.internal.strategy;

import com.mybatisflex.core.keygen.IKeyGenerator;

import java.util.UUID;

/**
 * UUID primary key generator for MyBatis-Flex.
 */
public class UuidKeyGenerator implements IKeyGenerator {

    @Override
    public Object generate(Object entity, String keyColumn) {
        return UUID.randomUUID().toString();
    }
}
