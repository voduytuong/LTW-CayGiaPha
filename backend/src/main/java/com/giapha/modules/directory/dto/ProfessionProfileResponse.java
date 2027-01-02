package com.giapha.modules.directory.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProfessionProfileResponse(String profession, String jobTitle, String workplace,
                                        String field, UUID personId) {}