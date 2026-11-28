package org.example.healthcare.mapper;

import org.example.healthcare.dto.response.UserResponse;
import org.example.healthcare.entity.AppUser;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    @Mapping(source = "department.departmentId", target = "departmentId")
    @Mapping(source = "department.name", target = "departmentName")
    UserResponse toResponse(AppUser user);
}
