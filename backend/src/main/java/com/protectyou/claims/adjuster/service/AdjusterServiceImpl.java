package com.protectyou.claims.adjuster.service;

import com.protectyou.claims.adjuster.entity.Adjuster;
import com.protectyou.claims.adjuster.repository.AdjusterRepository;
import com.protectyou.claims.common.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdjusterServiceImpl implements AdjusterService {

    private final AdjusterRepository adjusters;

    AdjusterServiceImpl(AdjusterRepository adjusters) {
        this.adjusters = adjusters;
    }

    /** The acting adjuster, or a 400 if the id is unknown. */
    @Override
    public Adjuster require(Long id) {
        return adjusters.findById(id).orElseThrow(ApiException::unknownAdjuster);
    }
}
