package com.briefready.api.brief;

import com.briefready.analysis.CodingPromptService;
import com.briefready.analysis.CustomizedPromptService;
import com.briefready.analysis.DevelopmentBlueprintService;
import com.briefready.analysis.PhasedPromptService;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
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
 * Stateless REST endpoints generating structured development blueprints, copyable master prompts,
 * sequential phased prompts, and tool-customized prompts for Google Antigravity, Cursor,
 * Claude Code, Codex, GitHub Copilot, and generic AI coding tools.
 */
@RestController
@RequestMapping("/api/v1/briefs")
@Tag(name = "Briefs", description = "Evidence-grounded project brief analysis endpoints")
public class DevelopmentBlueprintController {

    private final DevelopmentBlueprintService developmentBlueprintService;
    private final CodingPromptService codingPromptService;
    private final PhasedPromptService phasedPromptService;
    private final CustomizedPromptService customizedPromptService;

    public DevelopmentBlueprintController(
            DevelopmentBlueprintService developmentBlueprintService,
            CodingPromptService codingPromptService,
            PhasedPromptService phasedPromptService,
            CustomizedPromptService customizedPromptService
    ) {
        this.developmentBlueprintService = developmentBlueprintService;
        this.codingPromptService = codingPromptService;
        this.phasedPromptService = phasedPromptService;
        this.customizedPromptService = customizedPromptService;
    }

    @PostMapping("/blueprint")
    @Operation(
            summary = "Generate a structured development blueprint",
            description = "Builds architecture, modules, workflows, data requirements, security, and testing specifications strictly from refined/confirmed requirements and selected technologies while explicitly preserving every unresolved decision."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Development blueprint generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid blueprint generation payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<DevelopmentBlueprintResponse> generateBlueprint(
            @Valid @RequestBody DevelopmentBlueprintRequest request
    ) {
        return ResponseEntity.ok(developmentBlueprintService.generate(request));
    }

    @PostMapping("/prompt")
    @Operation(
            summary = "Generate a copyable development prompt",
            description = "Synthesizes a complete Markdown implementation prompt customized for the selected AI tool without assuming unavailable capabilities, excluding unapproved features and clearly labeling unresolved decisions."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Copyable development prompt generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid prompt generation payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<CodingPromptResponse> generatePrompt(
            @Valid @RequestBody CodingPromptRequest request
    ) {
        return ResponseEntity.ok(codingPromptService.generate(request));
    }

    @PostMapping("/prompts/phased")
    @Operation(
            summary = "Generate small sequential phased development prompts",
            description = "Splits a verified blueprint into small, dependency-ordered execution prompts (each with objective, limited scope, phase technologies, verification steps, and explicit stop rule) tailored for the target AI tool without repeating context or exceeding size bounds."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sequential phased prompts generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid phased prompt request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<PhasedPromptResponse> generatePhasedPrompts(
            @Valid @RequestBody PhasedPromptRequest request
    ) {
        return ResponseEntity.ok(phasedPromptService.generate(request));
    }

    @PostMapping("/prompts/customized")
    @Operation(
            summary = "Generate tool-customized prompts in master or phase-wise mode",
            description = "Tailors development prompts for Google Antigravity, Cursor, Claude Code, Codex, GitHub Copilot, or Generic tools across MASTER or PHASE_WISE modes without assuming unavailable tool capabilities."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tool-customized prompt output generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid customized prompt request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<CustomizedPromptResponse> generateCustomizedPrompts(
            @Valid @RequestBody CustomizedPromptRequest request
    ) {
        return ResponseEntity.ok(customizedPromptService.generate(request));
    }
}
