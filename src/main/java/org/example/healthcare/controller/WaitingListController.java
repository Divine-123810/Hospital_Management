package org.example.healthcare.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.response.ApiError;
import org.example.healthcare.security.AuthenticatedUser;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.WaitingListRequest;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.WaitingListResponse;
import org.example.healthcare.entity.WaitingListEntry.WaitingListStatus;
import org.example.healthcare.service.WaitingListService;

@RestController
@RequestMapping("/api/waiting-list")
@RequiredArgsConstructor
@Tag(name = "11. Waiting list", description = "Freed slots are offered automatically to waiting patients, first come first served")
public class WaitingListController {

    private final WaitingListService waitingListService;

    @Operation(summary = "Join a doctor's waiting list (PATIENT for himself/herself, or ADMIN / RECEPTIONIST)",
            description = "When an appointment of this doctor is cancelled, rejected or moved, the slot is offered to "
                    + "the first patient in line who wants that day and is free then.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created - WAITING"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient or doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - the patient is already on this doctor's list", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the doctor is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','PATIENT')")
    @PostMapping
    public ResponseEntity<WaitingListResponse> join(@Valid @RequestBody WaitingListRequest request,
                                                    @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        WaitingListResponse created = waitingListService.join(request, user);
        return ResponseEntity.created(URI.create("/api/waiting-list/" + created.entryId())).body(created);
    }

    @Operation(summary = "List waiting-list entries",
            description = "ADMIN/RECEPTIONIST: any doctor; DOCTOR: own list; PATIENT: own entries (see offers here).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of waiting-list entries")
    })
    @PreAuthorize("isAuthenticated() and !hasRole('NURSE')")
    @GetMapping
    public PageResponse<WaitingListResponse> list(
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long patientId,
            @Parameter(description = "WAITING, OFFERED, BOOKED or CANCELLED") @RequestParam(required = false) WaitingListStatus status,
            @Valid @ParameterObject PageParams paging,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return waitingListService.list(doctorId, patientId, status, paging, viewer);
    }

    @Operation(summary = "Accept the offered slot (the patient, or ADMIN / RECEPTIONIST)",
            description = "Books the appointment (APPROVED). If the offer expired or the slot was taken meanwhile, the "
                    + "entry goes back to WAITING and 'message' explains why.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - BOOKED, or back to WAITING with a message explaining why"),
            @ApiResponse(responseCode = "404", description = "Not Found - no waiting-list entry has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - there is no open offer on this entry", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isWaitingListOwner(#id)")
    @PostMapping("/{id}/accept")
    public WaitingListResponse accept(@PathVariable Long id,
                                      @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return waitingListService.accept(id, user);
    }

    @Operation(summary = "Decline the offered slot (the patient, or ADMIN / RECEPTIONIST)",
            description = "The slot goes to the next patient; this patient stays on the list.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - back to WAITING; the slot goes to the next patient"),
            @ApiResponse(responseCode = "404", description = "Not Found - no waiting-list entry has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - there is no open offer on this entry", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isWaitingListOwner(#id)")
    @PostMapping("/{id}/decline")
    public WaitingListResponse decline(@PathVariable Long id) {
        return waitingListService.decline(id);
    }

    @Operation(summary = "Leave the waiting list (the patient, or ADMIN / RECEPTIONIST)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the entry is CANCELLED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no waiting-list entry has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the entry is already BOOKED or CANCELLED", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isWaitingListOwner(#id)")
    @DeleteMapping("/{id}")
    public WaitingListResponse leave(@PathVariable Long id) {
        return waitingListService.leave(id);
    }
}
