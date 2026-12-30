package com.briefready.api.brief;

import com.briefready.analysis.BriefAnalysisService;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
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
 * Stateless REST endpoint for converting pasted client requests into structured project briefs.
 */
@RestController
@RequestMapping("/api/v1/briefs")
@Tag(name = "Briefs", description = "Evidence-grounded project brief analysis endpoints")
public class BriefController {

    private final BriefAnalysisService briefAnalysisService;

    public BriefController(BriefAnalysisService briefAnalysisService) {
        this.briefAnalysisService = briefAnalysisService;
    }

    @PostMapping("/analyze")
    @Operation(
            summary = "Analyze a client request",
            description = "Converts raw pasted client text into an evidence-grounded, editable project brief."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Brief analysis completed"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid or malformed request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "502",
                    description = "Upstream AI provider returned an invalid or rejected response",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Upstream AI provider temporarily unavailable or timed out",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<BriefAnalysisResponse> analyze(@Valid @RequestBody AnalyzeRequest request) {
        return ResponseEntity.ok(briefAnalysisService.analyze(request));
    }
}
