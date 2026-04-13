package fun.turou.icvanalysis.internal.util;

import fun.turou.icvanalysis.payload.common.UserResponse;
import fun.turou.icvanalysis.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MapStructUtils {
    MapStructUtils INSTANCE = Mappers.getMapper(MapStructUtils.class);

    UserResponse toUserResponse(User user);
}
