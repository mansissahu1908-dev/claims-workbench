package com.protectyou.claims.adjuster.controller;

import com.protectyou.claims.adjuster.dto.AdjusterView;
import com.protectyou.claims.adjuster.service.AdjusterService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/adjusters")
public class AdjusterController {

    private final AdjusterService service;

    AdjusterController(AdjusterService service) {
        this.service = service;
    }

    @GetMapping
    List<AdjusterView> list() {
        return service.list();
    }
}
