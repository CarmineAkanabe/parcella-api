package com.carmineabk.parcella.web.v1.dto.request;

import com.carmineabk.parcella.domain.enums.PackageSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record QuoteRequest(
        @NotNull @Valid LocationRequest pickup,
        @NotNull @Valid LocationRequest destination,
        @NotNull PackageSize packageSize) {
}