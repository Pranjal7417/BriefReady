package com.briefready.analysis;

import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.IntegrationComplexity;
import com.briefready.api.brief.dto.PaymentGatewayOption;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentGuidanceServiceTest {

    private static final Pattern INVENTED_FEE_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?\\s*%");

    private final PaymentGuidanceService paymentGuidanceService = new PaymentGuidanceService();
    private final TechGuidanceService techGuidanceService = new TechGuidanceService(new MockTechGuidanceAiProvider());

    @Test
    void comparesRazorpayCashfreeStripePaypalAndOtherOptionsWithOfficialDocsForPaymentProjects() {
        BriefAnalysisResponse indiaEcommerceBrief = buildBrief(
                "Build a modern e-commerce website in 15 days for customers in India supporting UPI and cards.",
                "E-commerce Website",
                List.of("E-commerce storefront", "Online checkout"),
                List.of("Native mobile apps")
        );
        DeveloperPreferences prefs = buildPrefs(ExperienceLevel.BEGINNER, 15, BudgetTier.LOW);

        PaymentGuidance guidance = paymentGuidanceService.advise(new TechGuidanceRequest(indiaEcommerceBrief, prefs));

        assertThat(guidance.applicable()).isTrue();
        assertThat(guidance.advisoryNote()).containsIgnoringCase("official");
        assertThat(guidance.comparisonSummary()).hasSizeGreaterThanOrEqualTo(3);

        // Covers Razorpay, Cashfree, Stripe, PayPal + relevant extra option (e.g. Square / Paddle)
        assertThat(guidance.options())
                .extracting(PaymentGatewayOption::name)
                .contains("Razorpay", "Cashfree Payments", "Stripe", "PayPal")
                .hasSizeGreaterThanOrEqualTo(5);

        // India/UPI context prioritizes Razorpay & Cashfree first
        assertThat(guidance.options().get(0).name()).isEqualTo("Razorpay");
        assertThat(guidance.options().get(1).name()).isEqualTo("Cashfree Payments");

        // Every gateway option includes use cases, integration complexity, geography, pricing disclaimer, official URL, and zero fabricated percentages
        assertThat(guidance.options())
                .allSatisfy(opt -> {
                    assertThat(opt.idealUseCases()).isNotEmpty();
                    assertThat(opt.integrationComplexity()).isNotNull();
                    assertThat(opt.integrationSummary()).isNotBlank();
                    assertThat(opt.geographicConsiderations()).isNotBlank();
                    assertThat(opt.pricingAndAvailabilityNote()).containsIgnoringCase("official");
                    assertThat(opt.officialDocsUrl()).startsWith("https://");

                    String combined = opt.overview() + " " + opt.integrationSummary() + " "
                            + opt.geographicConsiderations() + " " + opt.pricingAndAvailabilityNote();
                    assertThat(INVENTED_FEE_PATTERN.matcher(combined).find()).isFalse();
                });

        // Also integrated inside TechGuidanceResponse ONLY when payment-related
        TechGuidanceResponse fullGuidance = techGuidanceService.recommend(new TechGuidanceRequest(indiaEcommerceBrief, prefs));
        assertThat(fullGuidance.paymentGuidance()).isNotNull();
        assertThat(fullGuidance.paymentGuidance().applicable()).isTrue();
    }

    @Test
    void highlightsSaasOptionsIncludingPaddleAndStripeForGlobalSubscriptionApps() {
        BriefAnalysisResponse saasBrief = buildBrief(
                "Build a global B2B SaaS portal with recurring monthly subscriptions and team seats.",
                "B2B SaaS Subscription Portal",
                List.of("Recurring subscriptions", "Team portal"),
                List.of()
        );
        DeveloperPreferences prefs = buildPrefs(ExperienceLevel.EXPERIENCED, 45, BudgetTier.MODERATE);

        PaymentGuidance guidance = paymentGuidanceService.advise(new TechGuidanceRequest(saasBrief, prefs));

        assertThat(guidance.applicable()).isTrue();
        assertThat(guidance.options())
                .extracting(PaymentGatewayOption::name)
                .startsWith("Stripe", "Paddle (Merchant of Record Alternative)", "PayPal", "Razorpay", "Cashfree Payments");
        assertThat(guidance.options().get(0).integrationComplexity()).isEqualTo(IntegrationComplexity.MEDIUM);
        assertThat(guidance.options().get(1).officialDocsUrl()).isEqualTo("https://developer.paddle.com/");
    }

    @Test
    void omitsPaymentGuidanceCompletelyForNonPaymentAndPaymentExcludedProjects() {
        BriefAnalysisResponse internalDashboard = buildBrief(
                "Build an internal analytics dashboard showing employee attendance and sales KPIs.",
                "Internal Analytics Dashboard",
                List.of("Attendance reports", "KPI dashboard"),
                List.of()
        );
        DeveloperPreferences prefs = buildPrefs(ExperienceLevel.INTERMEDIATE, 20, BudgetTier.LOW);

        PaymentGuidance dashboardPayment = paymentGuidanceService.advise(new TechGuidanceRequest(internalDashboard, prefs));
        assertThat(dashboardPayment.applicable()).isFalse();
        assertThat(dashboardPayment.options()).isEmpty();
        assertThat(dashboardPayment.comparisonSummary()).isEmpty();

        TechGuidanceResponse fullDashboardGuidance = techGuidanceService.recommend(new TechGuidanceRequest(internalDashboard, prefs));
        assertThat(fullDashboardGuidance.paymentGuidance()).isNull();

        // Explicit exclusion must suppress payment guidance even if project mentions store catalog
        BriefAnalysisResponse catalogNoPayments = buildBrief(
                "Build a product showcase catalog website, informational only, no payments or online checkout.",
                "Product Catalog Brochure",
                List.of("Product gallery"),
                List.of("No payments or online checkout")
        );

        PaymentGuidance excludedPayment = paymentGuidanceService.advise(new TechGuidanceRequest(catalogNoPayments, prefs));
        assertThat(excludedPayment.applicable()).isFalse();
        assertThat(excludedPayment.options()).isEmpty();

        TechGuidanceResponse fullExcludedGuidance = techGuidanceService.recommend(new TechGuidanceRequest(catalogNoPayments, prefs));
        assertThat(fullExcludedGuidance.paymentGuidance()).isNull();
    }

    private BriefAnalysisResponse buildBrief(
            String originalRequest,
            String title,
            List<String> inScope,
            List<String> outOfScope
    ) {
        return new BriefAnalysisResponse(
                originalRequest,
                List.of(new Requirement("REQ-1", "Project Type", title, RequirementClassification.CONFIRMED, null, "Requested.")),
                List.of(),
                List.of(),
                List.of(),
                inScope.stream().map(s -> new Deliverable("DEL-" + Math.abs(s.hashCode() % 100), s, null, true, false)).toList(),
                List.of(),
                new DraftBrief(title, originalRequest, inScope, outOfScope, "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );
    }

    private DeveloperPreferences buildPrefs(ExperienceLevel experienceLevel, int days, BudgetTier budgetTier) {
        return new DeveloperPreferences(
                experienceLevel,
                List.of("TypeScript", "Java"),
                budgetTier,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(days, days + "-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
    }
}
