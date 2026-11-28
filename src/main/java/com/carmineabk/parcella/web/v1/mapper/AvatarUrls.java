package com.carmineabk.parcella.web.v1.mapper;

import java.util.UUID;

public final class AvatarUrls {

    private AvatarUrls() {
    }

    /** Public avatar URL, or null if the user has no avatar. The stored path gets a new file name on every upload, so the ?v= value changes when the picture does. */
    public static String of(UUID userId, String avatarImage) {
        if (avatarImage == null || avatarImage.isBlank()) {
            return null;
        }
        return "/users/" + userId + "/avatar?v=" + Integer.toHexString(avatarImage.hashCode());
    }
}