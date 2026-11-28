package com.carmineabk.parcella.web.v1.controller;

import com.carmineabk.parcella.service.UserLookupService;
import com.carmineabk.parcella.web.v1.dto.response.UserLookupResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserLookupController {

    private final UserLookupService service;

    @GetMapping("/lookup")
    @PreAuthorize("hasRole('CUSTOMER')")
    public UserLookupResponse lookup(@RequestParam(required = false) String email,
                                     @RequestParam(required = false) String phone) {
        return service.find(email, phone);
    }
}