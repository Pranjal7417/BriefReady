package com.briefready.api.brief;

import com.briefready.analysis.QuestionnaireAnswerValidator;
import com.briefready.analysis.QuestionnaireGenerationService;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.QuestionnaireValidationResponse;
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
 * Stateless REST endpoints for generating project-specific interactive clarification questionnaires
 * and validating submitted answers against questionnaire constraints and decision provenance rules.
 */
@RestController
@RequestMapping("/api/v1/briefs")
@Tag(name = "Briefs", description = "Evidence-grounded project brief analysis endpoints")
public class QuestionnaireController {

    private final QuestionnaireGenerationService questionnaireGenerationService;
    private final QuestionnaireAnswerValidator questionnaireAnswerValidator;

    public QuestionnaireController(
            QuestionnaireGenerationService questionnaireGenerationService,
            QuestionnaireAnswerValidator questionnaireAnswerValidator
    ) {
        this.questionnaireGenerationService = questionnaireGenerationService;
        this.questionnaireAnswerValidator = questionnaireAnswerValidator;
    }

    @PostMapping("/questionnaire")
    @Operation(
            summary = "Generate an interactive clarification questionnaire",
            description = "Builds project-specific interactive questions targeting unclear and missing requirements while preserving verified source evidence and skipping already confirmed facts."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Questionnaire generated"),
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
    public ResponseEntity<QuestionnaireGenerationResponse> generateQuestionnaire(
            @Valid @RequestBody QuestionnaireGenerationRequest request
    ) {
        return ResponseEntity.ok(questionnaireGenerationService.generate(request));
    }

    @PostMapping("/questionnaire/validate")
    @Operation(
            summary = "Validate questionnaire answers and classify decision provenance",
            description = "Validates submitted answers against questionnaire options and capabilities while strictly separating original client-confirmed facts, user-provided decisions, client-approved decisions, AI recommendations, and unresolved decisions."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Validation and provenance classification completed"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request structure or disallowed developer/AI client-approval flag",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<QuestionnaireValidationResponse> validateQuestionnaireAnswers(
            @Valid @RequestBody QuestionnaireValidationRequest request
    ) {
        return ResponseEntity.ok(questionnaireAnswerValidator.validate(request));
    }
}
