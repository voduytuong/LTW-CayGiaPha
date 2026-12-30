package com.giapha.modules.genealogy.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.genealogy.dto.TreeResponse;
import com.giapha.modules.genealogy.service.TreeService;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class TreeController {

    private final TreeService service;

    public TreeController(TreeService service) {
        this.service = service;
    }

    @GetMapping("/families/{id}/tree")
    public ApiResponse<TreeResponse> loadTree(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID rootId,
            @RequestParam(defaultValue = "3") int depth) {

        return ApiResponse.ok(
                service.loadTree(id, rootId, depth)
        );
    }
}