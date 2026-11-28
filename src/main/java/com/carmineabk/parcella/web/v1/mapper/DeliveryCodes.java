package com.carmineabk.parcella.web.v1.mapper;

import com.carmineabk.parcella.domain.entity.Delivery;

import java.util.UUID;

public final class DeliveryCodes {

    private DeliveryCodes() {
    }

    public static String pickupCodeFor(Delivery delivery, UUID viewerId) {
        return delivery.getSender().getId().equals(viewerId) ? delivery.getPickupCode() : null;
    }

    public static String deliveryCodeFor(Delivery delivery, UUID viewerId) {
        return delivery.getReceiver().getId().equals(viewerId) ? delivery.getDeliveryCode() : null;
    }
}