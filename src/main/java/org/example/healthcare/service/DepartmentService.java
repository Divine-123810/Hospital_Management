package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.DepartmentRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.DepartmentResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.Department;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.DepartmentMapper;
import org.example.healthcare.repository.DepartmentRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {

    static final Map<String, String> SORTABLE = Map.of("name", "name", "createdAt", "createdAt");

    private final DepartmentRepository departmentRepository;
    private final DepartmentMapper departmentMapper;

    @Transactional(rollbackFor = Exception.class)
    public DepartmentResponse create(DepartmentRequest request) {
        String name = request.getName().trim();
        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A department named '" + name + "' already exists");
        }
        Department department = departmentMapper.toEntity(request);
        department.setName(name);
        department.setActive(true);
        return departmentMapper.toResponse(departmentRepository.save(department));
    }

    public DepartmentResponse get(Long id) {
        return departmentMapper.toResponse(findOrThrow(id));
    }

    public PageResponse<DepartmentResponse> list(Boolean active, PageParams params) {
        Pageable pageable = params.toPageable(SORTABLE, "name", "departmentId");
        var page = active == null ? departmentRepository.findAll(pageable) : departmentRepository.findByActive(active, pageable);
        return PageResponse.from(page.map(departmentMapper::toResponse));
    }

    @Transactional(rollbackFor = Exception.class)
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department department = findOrThrow(id);
        String name = request.getName().trim();
        if (departmentRepository.existsByNameIgnoreCaseAndDepartmentIdNot(name, id)) {
            throw new DuplicateResourceException("A department named '" + name + "' already exists");
        }
        departmentMapper.updateEntity(request, department);
        department.setName(name);
        return departmentMapper.toResponse(department);
    }

    @Transactional(rollbackFor = Exception.class)
    public DepartmentResponse setActive(Long id, boolean active) {
        Department department = findOrThrow(id);
        department.setActive(active);
        return departmentMapper.toResponse(department);
    }

    Department findOrThrow(Long id) {
        return departmentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }
}
