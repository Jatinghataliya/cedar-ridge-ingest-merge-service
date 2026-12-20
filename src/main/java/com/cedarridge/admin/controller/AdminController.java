package com.cedarridge.admin.controller;

import com.cedarridge.admin.service.AdminSummaryService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final AdminSummaryService service;
    public AdminController(AdminSummaryService service) { this.service = service; }

    @GetMapping("/ingestion-summary")
    public Map<String, Object> summary() { return service.summary(); }
}
