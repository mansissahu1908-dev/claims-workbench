package com.protectyou.claims.adjuster.service;

import com.protectyou.claims.adjuster.repository.AdjusterRepository;
import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AdjusterUserDetailsService implements UserDetailsService {

    private final AdjusterRepository adjusters;

    AdjusterUserDetailsService(AdjusterRepository adjusters) {
        this.adjusters = adjusters;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return adjusters.findByUsername(username)
                .filter(a -> a.getPasswordHash() != null)
                .map(a -> new AdjusterPrincipal(a.getId(), a.getName(), a.getUsername(), a.getPasswordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }
}
