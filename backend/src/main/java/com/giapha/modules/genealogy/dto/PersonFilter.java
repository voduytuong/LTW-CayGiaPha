package com.giapha.modules.genealogy.dto;

import java.util.UUID;

public record PersonFilter(String q, UUID branchId, Integer generation, String gender, Boolean isDeceased,
                           int page, int size, String sort) {}
