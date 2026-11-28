package com.carmineabk.parcella.repository;

import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    @EntityGraph(attributePaths = {"sender", "receiver", "driver", "pickupLocation", "destinationLocation"})
    Optional<Delivery> findWithPartiesById(UUID id);

    @EntityGraph(attributePaths = {"sender", "receiver", "driver", "pickupLocation", "destinationLocation"})
    Page<Delivery> findBySenderIdAndStatusIn(UUID senderId, Collection<DeliveryStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"sender", "receiver", "driver", "pickupLocation", "destinationLocation"})
    Page<Delivery> findByReceiverIdAndStatusIn(UUID receiverId, Collection<DeliveryStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"sender", "receiver", "driver", "pickupLocation", "destinationLocation"})
    Page<Delivery> findByDriverIdAndStatusIn(UUID driverId, Collection<DeliveryStatus> statuses, Pageable pageable);

        @EntityGraph(attributePaths = {"sender", "receiver", "driver", "pickupLocation", "destinationLocation"})
        Page<Delivery> findByStatusIn(Collection<DeliveryStatus> statuses, Pageable pageable);
}