package com.carmineabk.parcella.web.v1.controller;

import com.carmineabk.parcella.domain.enums.Role;
import com.carmineabk.parcella.service.DeliveryQuoteService;
import com.carmineabk.parcella.service.DeliveryService;
import com.carmineabk.parcella.service.DriverCandidateService;
import com.carmineabk.parcella.service.GeoPoint;
import com.carmineabk.parcella.service.Viewer;
import com.carmineabk.parcella.web.v1.dto.request.CandidateSearchRequest;
import com.carmineabk.parcella.web.v1.dto.request.DeliveryCreateRequest;
import com.carmineabk.parcella.web.v1.dto.request.DeliveryListRequest;
import com.carmineabk.parcella.web.v1.dto.request.QuoteRequest;
import com.carmineabk.parcella.web.v1.dto.response.DeliveryResponse;
import com.carmineabk.parcella.web.v1.dto.response.DriverCandidateResponse;
import com.carmineabk.parcella.web.v1.dto.response.PageResponse;
import com.carmineabk.parcella.web.v1.dto.response.QuoteResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.UUID;


import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/deliveries")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryQuoteService quotes;

    @PostMapping("/quote")
    @PreAuthorize("hasRole('CUSTOMER')")
    public QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        var pickup = new GeoPoint(request.pickup().lat(), request.pickup().lng());
        var destination = new GeoPoint(request.destination().lat(), request.destination().lng());
        return QuoteResponse.from(quotes.quote(pickup, destination, request.packageSize()));
    }

    private final DriverCandidateService candidateService;

    @GetMapping("/driver-candidates")
    @PreAuthorize("hasRole('CUSTOMER')")
    public PageResponse<DriverCandidateResponse> driverCandidates(@Valid CandidateSearchRequest query) {
        return candidateService.search(query);
    }

    private final DeliveryService deliveries;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public DeliveryResponse create(@AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody DeliveryCreateRequest request) {
        return deliveries.create(UUID.fromString(jwt.getSubject()), request);
    }

    @GetMapping
    public PageResponse<DeliveryResponse> list(@AuthenticationPrincipal Jwt jwt,
                                            @Valid DeliveryListRequest query) {
        return deliveries.list(viewer(jwt), query);
    }

    @GetMapping("/{id}")
    public DeliveryResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return deliveries.get(id, viewer(jwt));
    }

    private static Viewer viewer(Jwt jwt) {
        return new Viewer(UUID.fromString(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }
}