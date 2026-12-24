package com.protectyou.claims.adjuster.service;

import com.protectyou.claims.adjuster.domain.Adjuster;
import com.protectyou.claims.adjuster.dto.AdjusterView;
import com.protectyou.claims.adjuster.repository.AdjusterRepository;
import com.protectyou.claims.common.exception.ApiException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdjusterService {

    private final AdjusterRepository adjusters;

    AdjusterService(AdjusterRepository adjusters) {
        this.adjusters = adjusters;
    }

    public List<AdjusterView> list() {
        return adjusters.findAll().stream().map(a -> new AdjusterView(a.getId(), a.getName())).toList();
    }

    /** The acting adjuster, or a 400 if the id is unknown. */
    public Adjuster require(Long id) {
        return adjusters.findById(id).orElseThrow(ApiException::unknownAdjuster);
    }
}
