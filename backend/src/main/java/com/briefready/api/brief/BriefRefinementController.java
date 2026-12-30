package com.briefready.api.brief;

import com.briefready.analysis.BriefRefinementService;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.error.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stateless REST endpoint for refining an analyzed project brief using validated questionnaire answers.
 */
@RestController
@RequestMapping("/api/v1/briefs")
@Tag(name = "Briefs", description = "Evidence-grounded project brief analysis endpoints")
public class BriefRefinementController {

    private final BriefRefinementService briefRefinementService;

    public BriefRefinementController(BriefRefinementService briefRefinementService) {
        this.briefRefinementService = briefRefinementService;
    }

    @PostMapping("/refine")
    @Operation(
            summary = "Refine a project brief from validated questionnaire answers",
            description = "Updates requirements, scope, deliverables, timeline, and responsibilities from client-approved answers while preserving original facts and evidence, keeping skipped decisions unresolved, keeping developer/AI selections distinct from client approval, and detecting newly introduced conflicts."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Brief refinement completed"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request or disallowed developer/AI approval attempt",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<RefineBriefResponse> refineBrief(@Valid @RequestBody RefineBriefRequest request) {
        return ResponseEntity.ok(briefRefinementService.refine(request));
    }
}
