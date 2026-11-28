package com.carmineabk.parcella.service;

import com.carmineabk.parcella.domain.enums.Role;

import java.util.UUID;

public record Viewer(UUID id, Role role) {
}