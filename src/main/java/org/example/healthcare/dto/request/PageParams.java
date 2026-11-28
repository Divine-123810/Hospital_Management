package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageParams {

    @Schema(description = "Page number, starting at 0", example = "0", defaultValue = "0")
    @Min(value = 0, message = "page must be 0 or more")
    private int page = 0;

    @Schema(description = "Rows per page, 1-100", example = "10", defaultValue = "10")
    @Min(value = 1, message = "size must be at least 1")
    @Max(value = 100, message = "size must be at most 100")
    private int size = 10;

    @Schema(description = "Field to sort by. The allowed names are listed in each endpoint's description; " + "when omitted the endpoint's default is used")
    private String sortBy;

    @Schema(description = "asc or desc", example = "asc", defaultValue = "asc")
    @Pattern(regexp = "(?i)asc|desc", message = "direction must be asc or desc")
    private String direction = "asc";

    public Pageable toPageable(Map<String, String> sortable, String defaultKey, String idProperty) {
        String key = (sortBy == null || sortBy.isBlank()) ? defaultKey : sortBy.trim();
        String property = sortable.get(key);
        if (property == null) {
            throw new BadRequestException("Cannot sort by '" + key + "'. Allowed: " + sortable.keySet().stream().sorted().toList());
        }
        Sort.Direction order;
        try {
            order = Sort.Direction.fromString(direction == null ? "asc" : direction.trim());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("direction must be asc or desc");
        }
        Sort sort = Sort.by(order, property).and(Sort.by(Sort.Direction.ASC, idProperty));
        return PageRequest.of(page, size, sort);
    }
}
