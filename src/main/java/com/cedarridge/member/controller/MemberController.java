package com.cedarridge.member.controller;

import com.cedarridge.member.dto.MemberDtos.*;
import com.cedarridge.member.service.MemberQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;
import java.util.ArrayList;
import java.util.List;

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
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        HttpServletRequest request) {
        if (page < 0) throw new IllegalArgumentException("Page must be zero or greater");
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }
        return service.search(mbrId, firstName, lastName, riskLevel, enrollmentStatus, careManager,
            measureCode, PageRequest.of(page, size, parseSort(request.getParameterValues("sort"))));
    }

    private Sort parseSort(String[] sortParameters) {
        if (sortParameters == null || sortParameters.length == 0) return Sort.unsorted();
        List<Sort.Order> orders = new ArrayList<>();
        for (String parameter : sortParameters) {
            String[] parts = parameter.split(",", -1);
            if (parts.length > 2 || parts[0].isBlank()) {
                throw new IllegalArgumentException("Invalid sort parameter");
            }
            Sort.Direction direction = parts.length == 1
                ? Sort.Direction.ASC
                : Sort.Direction.fromString(parts[1]);
            orders.add(new Sort.Order(direction, parts[0].trim()));
        }
        return Sort.by(orders);
    }
}
