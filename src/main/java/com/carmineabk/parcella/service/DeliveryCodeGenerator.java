package com.carmineabk.parcella.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class DeliveryCodeGenerator {

    private final SecureRandom random = new SecureRandom();

    public record Codes(String pickup, String delivery) {
    }

    /** Two different 6-digit codes. Kept as strings so leading zeros survive. */
    public Codes generate() {
        String pickup = newCode();
        String delivery = newCode();
        while (delivery.equals(pickup)) {
            delivery = newCode();
        }
        return new Codes(pickup, delivery);
    }

    private String newCode() {
        return String.format("%06d", random.nextInt(1_000_000));
    }
}