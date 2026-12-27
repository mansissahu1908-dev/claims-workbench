package com.protectyou.claims.adjuster.service;

import com.protectyou.claims.adjuster.entity.Adjuster;

public interface AdjusterService {

    /** The acting adjuster, or a 400 if the id is unknown. */
    Adjuster require(Long id);
}
