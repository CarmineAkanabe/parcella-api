package com.carmineabk.parcella.web.v1.mapper;

import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.entity.User;
import com.carmineabk.parcella.web.v1.dto.response.DeliveryResponse;
import com.carmineabk.parcella.web.v1.dto.response.DriverSummaryResponse;
import com.carmineabk.parcella.web.v1.dto.response.LocationResponse;
import com.carmineabk.parcella.web.v1.dto.response.PartyResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.UUID;

@Mapper(imports = {AvatarUrls.class, DeliveryCodes.class, List.class})
public interface DeliveryMapper {

    @Mapping(target = "id", source = "delivery.id")
    @Mapping(target = "status", source = "delivery.status")
    @Mapping(target = "paymentStatus", expression = "java(null)")
    @Mapping(target = "packageDescription", source = "delivery.packageDescription")
    @Mapping(target = "packageSize", source = "delivery.packageSize")
    @Mapping(target = "deliveryFee", source = "delivery.deliveryFee")
    @Mapping(target = "sender", source = "delivery.sender")
    @Mapping(target = "receiver", source = "delivery.receiver")
    @Mapping(target = "driver", source = "delivery.driver")
    @Mapping(target = "pickup", source = "delivery.pickupLocation")
    @Mapping(target = "destination", source = "delivery.destinationLocation")
    @Mapping(target = "pickupCode", expression = "java(DeliveryCodes.pickupCodeFor(delivery, viewerId))")
    @Mapping(target = "deliveryCode", expression = "java(DeliveryCodes.deliveryCodeFor(delivery, viewerId))")
    @Mapping(target = "allowedActions", expression = "java(List.of())")
    @Mapping(target = "createdAt", source = "delivery.createdAt")
    @Mapping(target = "completedAt", source = "delivery.completedAt")
    DeliveryResponse toResponse(Delivery delivery, UUID viewerId);

    PartyResponse toParty(User user);

    @Mapping(target = "avatarUrl", expression = "java(AvatarUrls.of(driver.getId(), driver.getAvatarImage()))")
    DriverSummaryResponse toDriverSummary(Driver driver);

    @Mapping(target = "lat", expression = "java(location.getPoint().getY())")
    @Mapping(target = "lng", expression = "java(location.getPoint().getX())")
    LocationResponse toLocation(Location location);
}