package com.protectyou.claims.adjuster.repository;

import com.protectyou.claims.adjuster.domain.Adjuster;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdjusterRepository extends JpaRepository<Adjuster, Long> {
}
