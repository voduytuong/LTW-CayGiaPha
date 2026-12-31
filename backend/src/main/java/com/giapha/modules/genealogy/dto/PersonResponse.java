package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.giapha.modules.directory.api.ProfileQuery.Profile;
import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tách kiểu phản hồi để không thể vô tình tuần tự hóa các cột riêng tư từ entity. */
public sealed interface PersonResponse {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Related(UUID personId, String fullName, String relationship, UUID marriageId, String marriageStatus) {}

    record Child(String fullName, Integer birthYear, List<Related> relationships) implements PersonResponse {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Deceased(UUID id, String fullName, Integer birthYear, String gender, UUID avatarMediaId,
                    LocalDate deathDate, String burialPlace) implements PersonResponse {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Member(UUID id, String fullName, Integer birthYear, UUID branchId, int generation,
                  String currentProvince, List<Related> relationships,
                  @JsonUnwrapped Profile profile) implements PersonResponse {}

    record Anniversary(byte deathLunarDay, byte deathLunarMonth, boolean deathLunarLeap) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Managed(UUID id, String fullName, String gender, UUID branchId, int generation,
                   Integer birthYear, LocalDate birthDate, Lunar birthLunarDate, String birthplace,
                   String currentProvince, String currentAddress, String note, UUID avatarMediaId,
                   boolean isDeceased, LocalDate deathDate, Lunar deathLunarDate, String deathTime,
                   String burialPlace, Anniversary anniversary, Boolean holdAnniversary,
                   List<Related> relationships, @JsonUnwrapped Profile profile, String phone,
                   String email) implements PersonResponse {}
}
