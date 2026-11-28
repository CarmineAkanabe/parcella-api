package com.carmineabk.parcella.web.v1.dto.response;

import java.util.UUID;

public record UserLookupResponse(UUID id, String fullName) {
}