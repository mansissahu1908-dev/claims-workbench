package com.protectyou.claims.adjuster.repository;

import com.protectyou.claims.adjuster.entity.Adjuster;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdjusterRepository extends JpaRepository<Adjuster, Long> {

    Optional<Adjuster> findByUsername(String username);

    List<Adjuster> findByPasswordHashIsNull();
}
