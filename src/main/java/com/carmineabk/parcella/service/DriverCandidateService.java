package com.carmineabk.parcella.service;

import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.VehicleType;
import com.carmineabk.parcella.repository.DriverCandidate;
import com.carmineabk.parcella.repository.DriverCandidateRepository;
import com.carmineabk.parcella.web.v1.dto.request.CandidateSearchRequest;
import com.carmineabk.parcella.web.v1.dto.response.DriverCandidateResponse;
import com.carmineabk.parcella.web.v1.dto.response.PageResponse;
import com.carmineabk.parcella.web.v1.mapper.AvatarUrls;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DriverCandidateService {

    private final DriverCandidateRepository candidates;

    @Transactional(readOnly = true)
    public PageResponse<DriverCandidateResponse> search(CandidateSearchRequest q) {
        List<String> sizes = vehicleSizesFor(q.packageSize());
        PageRequest pageable = PageRequest.of(q.page(), q.size());
        double lat = q.pickupLat();
        double lng = q.pickupLng();
        double radius = q.radiusMeters();

        Page<DriverCandidate> result = switch (q.sort()) {
            case DISTANCE -> candidates.findByDistance(lat, lng, sizes, radius, pageable);
            case RATING -> candidates.findByRating(lat, lng, sizes, radius, pageable);
            case TRUST -> candidates.findByTrust(lat, lng, sizes, radius, pageable);
        };
        return PageResponse.from(result, DriverCandidateService::toResponse);
    }

    /** Names of the vehicle sizes that can carry a package of the given size (never empty). */
    public static List<String> vehicleSizesFor(PackageSize required) {
        return Arrays.stream(PackageSize.values())
                .filter(vehicleSize -> vehicleSize.canCarry(required))
                .map(Enum::name)
                .toList();
    }

    private static DriverCandidateResponse toResponse(DriverCandidate c) {
        return new DriverCandidateResponse(
                c.getDriverId(),
                c.getFullName(),
                AvatarUrls.of(c.getDriverId(), c.getAvatarImage()),
                c.getAverageRating(),
                c.getTrustScore(),
                Math.round(c.getDistanceMeters()),
                VehicleType.valueOf(c.getVehicleType()));
    }

    // Same public URL shape as UserResponse. The stored path contains a new random file name on
    // every upload, so hashing it changes the ?v= value exactly when the picture changes.
}