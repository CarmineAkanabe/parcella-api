package com.carmineabk.parcella.web.v1.dto.request;

import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record DeliveryListRequest(
        @Pattern(regexp = "(?i)sender|receiver|driver", message = "must be sender, receiver or driver") String as,
        DeliveryStatus status,
        @Min(0) Integer page,
        Integer size) {

    public DeliveryListRequest {
        page = page == null ? 0 : page;
        size = size == null ? 20 : Math.max(1, Math.min(size, 100)); // clamped, not rejected
    }
}