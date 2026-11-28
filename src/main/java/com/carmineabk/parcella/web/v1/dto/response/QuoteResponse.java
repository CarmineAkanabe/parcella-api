package com.carmineabk.parcella.web.v1.dto.response;

import com.carmineabk.parcella.service.PricingService;

public record QuoteResponse(long distanceMeters, long baseFee, long distanceFee, long sizeModifier, long total) {

    public static QuoteResponse from(PricingService.Quote q) {
        return new QuoteResponse(q.distanceMeters(), q.baseFee(), q.distanceFee(), q.sizeModifier(), q.total());
    }
}