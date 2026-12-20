package com.cedarridge.member.controller;

import com.cedarridge.member.dto.MemberDtos.*;
import com.cedarridge.member.service.MemberQueryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {
    private final MemberQueryService service;
    public MemberController(MemberQueryService service) { this.service = service; }

    @GetMapping("/{mbrId}")
    public MemberResponse get(@PathVariable String mbrId) { return service.get(mbrId); }

    @GetMapping
    public Page<MemberListItem> search(
        @RequestParam(required=false) String mbrId,
        @RequestParam(required=false) String firstName,
        @RequestParam(required=false) String lastName,
        @RequestParam(required=false) String riskLevel,
        @RequestParam(required=false) String enrollmentStatus,
        @RequestParam(required=false) String careManager,
        @RequestParam(required=false) String measureCode,
        Pageable pageable) {
        return service.search(mbrId, firstName, lastName, riskLevel, enrollmentStatus, careManager, measureCode, pageable);
    }
}
