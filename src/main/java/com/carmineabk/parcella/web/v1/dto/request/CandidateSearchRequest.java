package com.carmineabk.parcella.web.v1.dto.request;

import com.carmineabk.parcella.domain.enums.CandidateSort;
import com.carmineabk.parcella.domain.enums.PackageSize;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CandidateSearchRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double pickupLat,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double pickupLng,
        @NotNull PackageSize packageSize,
        CandidateSort sort,
        @DecimalMin("1.0") @DecimalMax("50000.0") Double radiusMeters,
        @Min(0) Integer page,
        Integer size) {

    public CandidateSearchRequest {
        sort = sort == null ? CandidateSort.DISTANCE : sort;
        radiusMeters = radiusMeters == null ? 10_000.0 : radiusMeters;
        page = page == null ? 0 : page;
        size = size == null ? 20 : Math.max(1, Math.min(size, 100)); // clamped, not rejected
    }
}