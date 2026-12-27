package com.protectyou.claims.adjuster.controller;

import com.protectyou.claims.adjuster.dto.AdjusterResponse;
import com.protectyou.claims.common.security.AdjusterPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Login and logout are handled by Spring Security; this tells the UI who is signed in. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/me")
    AdjusterResponse me(@AuthenticationPrincipal AdjusterPrincipal user) {
        return new AdjusterResponse(user.adjusterId(), user.displayName());
    }
}
