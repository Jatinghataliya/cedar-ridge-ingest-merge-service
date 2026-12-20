package com.cedarridge.worklist.controller;

import com.cedarridge.worklist.dto.WorklistDtos.WorklistItem;
import com.cedarridge.worklist.service.WorklistService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/worklist")
public class WorklistController {
    private final WorklistService service;
    public WorklistController(WorklistService service) { this.service = service; }

    @GetMapping
    public Page<WorklistItem> get(
        @RequestParam(required=false) String careManager,
        @RequestParam(required=false) String riskLevel,
        @RequestParam(required=false) String measureCode,
        @RequestParam(required=false) String enrollmentStatus,
        Pageable pageable) {
        return service.get(careManager, riskLevel, measureCode, enrollmentStatus, pageable);
    }
}
