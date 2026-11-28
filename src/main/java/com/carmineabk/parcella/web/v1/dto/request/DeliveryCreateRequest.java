package com.carmineabk.parcella.web.v1.dto.request;

import com.carmineabk.parcella.domain.enums.PackageSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record DeliveryCreateRequest(
        @NotNull @Valid LocationRequest pickup,
        @NotNull @Valid LocationRequest destination,
        @NotBlank @Size(max = 500) String packageDescription,
        @NotNull PackageSize packageSize,
        @NotNull UUID receiverId,
        @NotNull UUID driverId) {
}