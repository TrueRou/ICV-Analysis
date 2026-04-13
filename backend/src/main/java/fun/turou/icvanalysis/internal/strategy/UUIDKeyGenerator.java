package fun.turou.icvanalysis.internal.strategy;

import com.mybatisflex.core.keygen.IKeyGenerator;

import java.util.UUID;

public class UUIDKeyGenerator implements IKeyGenerator {
    @Override
    public Object generate(Object entity, String keyColumn) {
        return UUID.randomUUID();
    }
}
