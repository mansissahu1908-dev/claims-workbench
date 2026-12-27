package com.protectyou.claims.claim.repository;

import com.protectyou.claims.claim.entity.Payment;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRequestId(String requestId);
}
