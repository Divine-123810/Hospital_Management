package org.example.healthcare.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.service.AutomationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@RequestMapping("/api/automation")
@RequiredArgsConstructor
@Tag(name = "12. Automation", description = "Housekeeping that otherwise runs every 15 minutes")
public class AutomationController {

    private final AutomationService automationService;

    @Operation(summary = "Run the housekeeping now (ADMIN)",
            description = "Missed APPROVED appointments -> NO_SHOW, unapproved past requests -> CANCELLED, unanswered "
                    + "waiting-list offers -> next patient, expired tokens deleted. Returns what was done.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - what this run changed")
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/run")
    public AutomationService.AutomationResult run() {
        return automationService.runOnce();
    }
}
