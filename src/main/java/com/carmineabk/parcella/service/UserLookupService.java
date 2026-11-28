package com.carmineabk.parcella.service;

import com.carmineabk.parcella.domain.entity.Customer;
import com.carmineabk.parcella.exception.ConflictException;
import com.carmineabk.parcella.exception.RequestValidationException;
import com.carmineabk.parcella.repository.CustomerRepository;
import com.carmineabk.parcella.web.v1.dto.response.UserLookupResponse;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserLookupService {

    private final CustomerRepository customers;

    @Transactional(readOnly = true)
    public UserLookupResponse find(String email, String phone) {
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasPhone = phone != null && !phone.isBlank();
        if (hasEmail == hasPhone) {
            throw new RequestValidationException("email", "Provide either email or phone, not both");
        }

        Customer customer = hasEmail ? byEmail(email.trim()) : byPhone(phone.trim());
        return new UserLookupResponse(customer.getId(), customer.getFullName());
    }

    private Customer byEmail(String email) {
        return customers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new EntityNotFoundException("No customer found"));
    }

    private Customer byPhone(String phone) {
        List<Customer> matches = customers.findTop2ByPreferredContactNumber(phone);
        if (matches.isEmpty()) {
            throw new EntityNotFoundException("No customer found");
        }
        if (matches.size() > 1) {
            throw new ConflictException("Several accounts use this number; look up by email instead");
        }
        return matches.get(0);
    }
}