package com.carmineabk.parcella.service;

import com.carmineabk.parcella.domain.enums.PackageSize;
import org.springframework.stereotype.Service;

@Service
public class DeliveryQuoteService {

    private final GeoService geo;
    private final PricingService pricing;

    public DeliveryQuoteService(GeoService geo, PricingService pricing) {
        this.geo = geo;
        this.pricing = pricing;
    }

    public PricingService.Quote quote(GeoPoint pickup, GeoPoint destination, PackageSize size) {
        long meters = geo.distanceMeters(pickup, destination);
        return pricing.quote(meters, size);
    }
}