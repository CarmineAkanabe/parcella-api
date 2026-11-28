package com.carmineabk.parcella.service;

import com.carmineabk.parcella.domain.entity.Customer;
import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.entity.Vehicle;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.Role;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.exception.ConflictException;
import com.carmineabk.parcella.exception.RequestValidationException;
import com.carmineabk.parcella.repository.CustomerRepository;
import com.carmineabk.parcella.repository.DeliveryRepository;
import com.carmineabk.parcella.repository.DriverRepository;
import com.carmineabk.parcella.repository.VehicleRepository;
import com.carmineabk.parcella.util.Geo;
import com.carmineabk.parcella.web.v1.dto.request.DeliveryCreateRequest;
import com.carmineabk.parcella.web.v1.dto.request.DeliveryListRequest;
import com.carmineabk.parcella.web.v1.dto.request.LocationRequest;
import com.carmineabk.parcella.web.v1.dto.response.DeliveryResponse;
import com.carmineabk.parcella.web.v1.dto.response.PageResponse;
import com.carmineabk.parcella.web.v1.mapper.DeliveryMapper;
import com.carmineabk.parcella.security.policy.DeliveryPolicy;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeliveryService {

    private final CustomerRepository customers;
    private final DriverRepository drivers;
    private final VehicleRepository vehicles;
    private final DeliveryRepository deliveries;
    private final DeliveryQuoteService quotes;
    private final DeliveryCodeGenerator codeGenerator;
    private final DeliveryMapper mapper;
    private final DeliveryPolicy policy;

    @Transactional
    public DeliveryResponse create(UUID senderId, DeliveryCreateRequest req) {
        Customer sender = customers.findById(senderId)
                .orElseThrow(() -> new EntityNotFoundException("Sender not found"));
        Customer receiver = customers.findById(req.receiverId())
                .orElseThrow(() -> new RequestValidationException("receiverId", "Receiver not found"));
        if (receiver.getId().equals(sender.getId())) {
            throw new RequestValidationException("receiverId", "Receiver must be a different customer");
        }
        Driver driver = drivers.findById(req.driverId())
                .orElseThrow(() -> new RequestValidationException("driverId", "Driver not found"));
        requireEligible(driver, req.packageSize());

        // The fee is always recomputed here; a quote shown earlier is informational only.
        long fee = quotes.quote(point(req.pickup()), point(req.destination()), req.packageSize()).total();
        DeliveryCodeGenerator.Codes codes = codeGenerator.generate();

        Delivery d = new Delivery();
        d.setSender(sender);
        d.setReceiver(receiver);
        d.setDriver(driver);
        d.setPickupLocation(newLocation(req.pickup()));
        d.setDestinationLocation(newLocation(req.destination()));
        d.setPackageDescription(req.packageDescription().trim());
        d.setPackageSize(req.packageSize());
        d.setDeliveryFee(fee);
        d.setStatus(DeliveryStatus.REQUESTED);
        d.setPickupCode(codes.pickup());
        d.setDeliveryCode(codes.delivery());

        return mapper.toResponse(deliveries.save(d), senderId);
    }

    private void requireEligible(Driver driver, PackageSize size) {
        boolean ready = driver.getVerificationStatus() == VerificationStatus.APPROVED
                && driver.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE;
        Vehicle vehicle = vehicles.findByDriverIdAndActiveTrue(driver.getId()).orElse(null);
        if (!ready || vehicle == null || !vehicle.getMaxPackageSize().canCarry(size)) {
            throw new ConflictException("The selected driver is no longer available");
        }
    }

    private static GeoPoint point(LocationRequest r) {
        return new GeoPoint(r.lat(), r.lng());
    }

    private static Location newLocation(LocationRequest r) {
        Location l = new Location();
        l.setAddress(r.address().trim());
        l.setPoint(Geo.point(r.lat(), r.lng()));
        return l;
    }

    @Transactional(readOnly = true)
    public DeliveryResponse get(UUID id, Viewer viewer) {
        Delivery d = deliveries.findWithPartiesById(id)
                .filter(found -> policy.canView(found, viewer))
                .orElseThrow(() -> new EntityNotFoundException("Delivery not found"));
        return mapper.toResponse(d, viewer.id());
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> list(Viewer viewer, DeliveryListRequest q) {
        Scope scope = scopeFor(viewer.role(), q.as());
        Pageable pageable = PageRequest.of(q.page(), q.size(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));

        // Sender and admin may see unpaid deliveries; receiver and driver may not.
        List<DeliveryStatus> statuses = statusesFor(q.status(), scope == Scope.SENDER || scope == Scope.ALL);
        Page<Delivery> result;
        if (statuses.isEmpty()) {
            result = Page.empty(pageable);
        } else {
            result = switch (scope) {
                case ALL -> deliveries.findByStatusIn(statuses, pageable);
                case SENDER -> deliveries.findBySenderIdAndStatusIn(viewer.id(), statuses, pageable);
                case RECEIVER -> deliveries.findByReceiverIdAndStatusIn(viewer.id(), statuses, pageable);
                case DRIVER -> deliveries.findByDriverIdAndStatusIn(viewer.id(), statuses, pageable);
            };
        }
        return PageResponse.from(result, d -> mapper.toResponse(d, viewer.id()));
    }

    private enum Scope { ALL, SENDER, RECEIVER, DRIVER }

    private static Scope scopeFor(Role role, String as) {
        String wanted = as == null ? null : as.toLowerCase();
        if (role == Role.ADMIN) {
            return Scope.ALL; // admins get everything; "as" is ignored
        }
        if (role == Role.CUSTOMER) {
            if (wanted == null || wanted.equals("sender")) return Scope.SENDER;
            if (wanted.equals("receiver")) return Scope.RECEIVER;
        }
        if (role == Role.DRIVER && (wanted == null || wanted.equals("driver"))) {
            return Scope.DRIVER;
        }
        throw new AccessDeniedException("Not allowed to list deliveries as " + wanted);
    }

    private static List<DeliveryStatus> statusesFor(DeliveryStatus filter, boolean includeUnpaid) {
        List<DeliveryStatus> allowed = Arrays.stream(DeliveryStatus.values())
                .filter(s -> includeUnpaid || s != DeliveryStatus.REQUESTED)
                .toList();
        if (filter == null) {
            return allowed;
        }
        return allowed.contains(filter) ? List.of(filter) : List.of();
    }
}