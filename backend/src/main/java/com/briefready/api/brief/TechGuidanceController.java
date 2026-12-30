package com.briefready.api.brief;

import com.briefready.analysis.PaymentGuidanceService;
import com.briefready.analysis.TechGuidanceService;
import com.briefready.analysis.TechStackCompatibilityService;
import com.briefready.analysis.TechnologyExplanationService;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.TechExplanationRequest;
import com.briefready.api.brief.dto.TechExplanationResponse;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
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
 * Stateless REST endpoints generating advisory technology recommendations and independent
 * beginner-friendly explanations across frontend, backend, database, security, testing,
 * and deployment, kept separate from client requirements.
 */
@RestController
@RequestMapping("/api/v1/briefs")
@Tag(name = "Briefs", description = "Evidence-grounded project brief analysis endpoints")
public class TechGuidanceController {

    private final TechGuidanceService techGuidanceService;
    private final TechnologyExplanationService technologyExplanationService;
    private final PaymentGuidanceService paymentGuidanceService;
    private final TechStackCompatibilityService techStackCompatibilityService;

    public TechGuidanceController(
            TechGuidanceService techGuidanceService,
            TechnologyExplanationService technologyExplanationService,
            PaymentGuidanceService paymentGuidanceService,
            TechStackCompatibilityService techStackCompatibilityService
    ) {
        this.techGuidanceService = techGuidanceService;
        this.technologyExplanationService = technologyExplanationService;
        this.paymentGuidanceService = paymentGuidanceService;
        this.techStackCompatibilityService = techStackCompatibilityService;
    }

    @PostMapping("/guidance")
    @Operation(
            summary = "Generate advisory technology recommendations",
            description = "Produces tailored frontend, backend, database, security, testing, and deployment recommendations plus independent explanations based on brief scope and developer preferences while keeping advisory choices strictly separate from client requirements."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Technology guidance generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid brief or developer preferences payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "502",
                    description = "Upstream AI provider returned invalid output",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Upstream AI provider temporarily unavailable or timed out",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<TechGuidanceResponse> generateGuidance(@Valid @RequestBody TechGuidanceRequest request) {
        return ResponseEntity.ok(techGuidanceService.recommend(request));
    }

    @PostMapping("/guidance/explain")
    @Operation(
            summary = "Explain recommended technologies independently",
            description = "Generates plain-language, beginner-friendly independent explanations covering what each technology is, category, recommendation rationale, project-specific role, advantages, and limitations without unnecessary technical jargon."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Technology explanations generated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid explanation request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<TechExplanationResponse> explainTechnologies(
            @Valid @RequestBody TechExplanationRequest request
    ) {
        return ResponseEntity.ok(technologyExplanationService.explain(request));
    }

    @PostMapping("/guidance/payments")
    @Operation(
            summary = "Generate context-aware payment gateway guidance",
            description = "Compares Razorpay, Cashfree, Stripe, PayPal, and other relevant payment options strictly when the brief is payment-related, omitting payment options for non-payment projects and avoiding invented pricing or regional guarantees."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment guidance evaluated"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payment guidance request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<PaymentGuidance> advisePayments(@Valid @RequestBody TechGuidanceRequest request) {
        return ResponseEntity.ok(paymentGuidanceService.advise(request));
    }

    @PostMapping("/guidance/validate-stack")
    @Operation(
            summary = "Validate selected technology stack and separate user decisions from AI guidance",
            description = "Accepts recommended, alternative, or custom category selections, validates cross-layer compatibility, explains incompatibilities, and returns user-approved technical decisions strictly separated from AI recommendations."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stack compatibility check completed"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid stack selection request payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    public ResponseEntity<TechStackValidationResponse> validateStackSelection(
            @Valid @RequestBody TechStackSelectionRequest request
    ) {
        return ResponseEntity.ok(techStackCompatibilityService.validate(request));
    }
}
