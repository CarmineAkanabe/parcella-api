package com.carmineabk.parcella.repository;

import com.carmineabk.parcella.domain.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByEmailIgnoreCase(String email);

    List<Customer> findTop2ByPreferredContactNumber(String preferredContactNumber);
}