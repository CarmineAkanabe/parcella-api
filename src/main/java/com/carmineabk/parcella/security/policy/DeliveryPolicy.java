package com.carmineabk.parcella.security.policy;

import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.Role;
import com.carmineabk.parcella.service.Viewer;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("deliveryPolicy")
public class DeliveryPolicy {

    /** Who may see a delivery at all. An unpaid delivery (REQUESTED) is private to its sender. */
    public boolean canView(Delivery delivery, Viewer viewer) {
        if (viewer.role() == Role.ADMIN) {
            return true;
        }
        UUID me = viewer.id();
        if (delivery.getSender().getId().equals(me)) {
            return true;
        }
        if (delivery.getStatus() == DeliveryStatus.REQUESTED) {
            return false;
        }
        return delivery.getReceiver().getId().equals(me) || delivery.getDriver().getId().equals(me);
    }
}