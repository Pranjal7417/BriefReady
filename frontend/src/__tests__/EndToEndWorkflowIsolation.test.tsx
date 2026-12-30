import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '../App';
import * as briefsApi from '../api/briefs';
import * as healthApi from '../api/health';
import type {
  BriefAnalysisResponse,
  CustomizedPromptResponse,
  DevelopmentBlueprintResponse,
  QuestionnaireGenerationResponse,
  QuestionnaireValidationResponse,
  RefineBriefResponse,
  TechGuidanceResponse,
  TechStackValidationResponse,
} from '../api/types';

vi.mock('../api/health', () => ({
  fetchBackendHealth: vi.fn(),
}));

vi.mock('../api/briefs', () => ({
  analyzeBrief: vi.fn(),
  generateQuestionnaire: vi.fn(),
  validateQuestionnaireAnswers: vi.fn(),
  refineBrief: vi.fn(),
  generateTechGuidance: vi.fn(),
  validateTechStack: vi.fn(),
  generateBlueprint: vi.fn(),
  generateCustomizedPrompts: vi.fn(),
}));

const PROJECT_A_ANALYSIS: BriefAnalysisResponse = {
  originalRequest:
    'Build Alpha Store e-commerce website with online checkout and payment integration.',
  confirmedRequirements: [
    {
      id: 'REQ-A1',
      category: 'Features',
      description: 'Alpha Store online checkout',
      classification: 'CONFIRMED',
      evidence: 'online checkout',
      explanation: 'Explicitly requested.',
    },
  ],
  unclearRequirements: [
    {
      id: 'REQ-A2',
      category: 'Design Details',
      description: 'Visual theme direction',
      classification: 'UNCLEAR',
      evidence: 'e-commerce website',
      explanation: 'Needs design direction.',
    },
  ],
  missingDecisions: [],
  evidence: [
    {
      id: 'EV-A1',
      quote: 'online checkout',
      verified: true,
      startOffset: 42,
      endOffset: 57,
      relatedRequirementIds: ['REQ-A1'],
    },
  ],
  deliverables: [
    {
      id: 'DEL-A1',
      description: 'Alpha Store storefront & checkout',
      source: 'online checkout',
      confirmed: true,
      userAdded: false,
    },
  ],
  clarificationQuestions: [
    {
      id: 'Q-A1',
      question: 'Which visual layout style should Alpha Store use?',
      priority: 'MEDIUM',
      reason: 'Design styling was unspecified.',
    },
  ],
  draftBrief: {
    title: 'Alpha Store E-Commerce MVP',
    overview: 'Alpha Store storefront and online checkout.',
    inScope: ['Alpha Store online checkout'],
    outOfScope: ['Alpha Native Mobile App'],
    timeline: '15 days',
    constraints: ['Keep responsive'],
    acceptanceCriteria: ['Checkout passes end-to-end tests'],
  },
  contradictions: [],
  readinessAssessment: {
    scope: 'NEEDS_CLARIFICATION',
    deliverables: 'READY',
    timeline: 'NEEDS_CLARIFICATION',
    responsibilities: 'MISSING',
    constraints: 'READY',
    acceptanceCriteria: 'READY',
  },
};

const PROJECT_B_ANALYSIS: BriefAnalysisResponse = {
  originalRequest:
    'Build Beta Clinic internal patient check-in board without payment processing.',
  confirmedRequirements: [
    {
      id: 'REQ-B1',
      category: 'Features',
      description: 'Beta Clinic patient check-in queue',
      classification: 'CONFIRMED',
      evidence: 'patient check-in board',
      explanation: 'Confirmed scope.',
    },
  ],
  unclearRequirements: [],
  missingDecisions: [],
  evidence: [],
  deliverables: [
    {
      id: 'DEL-B1',
      description: 'Beta Clinic reception queue board',
      source: 'patient check-in board',
      confirmed: true,
      userAdded: false,
    },
  ],
  clarificationQuestions: [],
  draftBrief: {
    title: 'Beta Clinic Reception Portal',
    overview: 'Internal clinic check-in board.',
    inScope: ['Beta Clinic patient check-in queue'],
    outOfScope: ['Public billing portal'],
    timeline: '10 days',
    constraints: ['Internal staff use only'],
    acceptanceCriteria: ['Queue updates in real time'],
  },
  contradictions: [],
  readinessAssessment: {
    scope: 'READY',
    deliverables: 'READY',
    timeline: 'READY',
    responsibilities: 'READY',
    constraints: 'READY',
    acceptanceCriteria: 'READY',
  },
};

const PROJECT_A_QUESTIONNAIRE: QuestionnaireGenerationResponse = {
  originalRequest: PROJECT_A_ANALYSIS.originalRequest,
  preservedEvidence: PROJECT_A_ANALYSIS.evidence,
  questionnaire: {
    id: 'QNR-1',
    title: 'Alpha Store Questionnaire',
    questions: [
      {
        id: 'Q-A1',
        question: 'Which visual style fits Alpha Store?',
        reason: 'Guides storefront theme tokens.',
        priority: 'MEDIUM',
        dimension: 'scope',
        inputType: 'SINGLE_CHOICE',
        options: [
          {
            id: 'OPT-CLEAN',
            label: 'Minimalist Catalog Grid',
            description: 'High-contrast cards and clear buy buttons.',
          },
        ],
        relatedRequirementIds: ['REQ-A2'],
        allowCustomAnswer: false,
        allowNotSure: false,
        allowSkip: false,
        placeholder: null,
        unit: null,
      },
    ],
  },
};

const PROJECT_A_VALIDATION: QuestionnaireValidationResponse = {
  valid: true,
  errors: [],
  originalClientConfirmed: PROJECT_A_ANALYSIS.confirmedRequirements,
  userProvidedDecisions: [],
  clientApprovedDecisions: [
    {
      questionId: 'Q-A1',
      inputType: 'SINGLE_CHOICE',
      status: 'ANSWERED',
      provenance: 'CLIENT_APPROVED',
      resolvedSummary: 'Minimalist Catalog Grid',
      relatedRequirementIds: ['REQ-A2'],
      requiresClientSignOff: false,
    },
  ],
  aiRecommendations: [],
  unresolvedDecisions: [],
};

const PROJECT_A_REFINED: RefineBriefResponse = {
  refinedBriefAnalysis: {
    ...PROJECT_A_ANALYSIS,
    confirmedRequirements: [
      ...PROJECT_A_ANALYSIS.confirmedRequirements,
      {
        id: 'REQ-A2',
        category: 'Design Details',
        description: 'Minimalist Catalog Grid storefront theme',
        classification: 'CONFIRMED',
        evidence: 'Minimalist Catalog Grid',
        explanation: 'Confirmed directly by client.',
      },
    ],
    unclearRequirements: [],
    clarificationQuestions: [],
    draftBrief: {
      ...PROJECT_A_ANALYSIS.draftBrief,
      title: 'Alpha Store E-Commerce MVP (Refined)',
      inScope: [
        'Alpha Store online checkout',
        'Minimalist Catalog Grid storefront theme',
      ],
    },
    readinessAssessment: {
      ...PROJECT_A_ANALYSIS.readinessAssessment,
      scope: 'READY',
    },
  },
  validationSummary: PROJECT_A_VALIDATION,
  resolvedQuestionIds: ['Q-A1'],
  keptUnresolvedQuestionIds: [],
  readinessBefore: PROJECT_A_ANALYSIS.readinessAssessment,
  readinessAfter: {
    ...PROJECT_A_ANALYSIS.readinessAssessment,
    scope: 'READY',
  },
  readinessScoreBefore: {
    readyCount: 3,
    needsClarificationCount: 2,
    missingCount: 1,
    totalDimensions: 6,
    scorePercent: 67,
    scoringFormula: '((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100',
    dimensionStatuses: {},
  },
  readinessScoreAfter: {
    readyCount: 4,
    needsClarificationCount: 1,
    missingCount: 1,
    totalDimensions: 6,
    scorePercent: 75,
    scoringFormula: '((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100',
    dimensionStatuses: {},
  },
};

const PROJECT_A_GUIDANCE: TechGuidanceResponse = {
  advisoryDisclaimer: 'Advisory tech choices only.',
  architectureOverview: 'Alpha Store React + Spring Boot + Razorpay.',
  recommendations: [
    {
      category: 'FRONTEND',
      recommendedChoice: 'React + TypeScript',
      rationale: 'Reusable storefront UI components.',
      alternatives: [
        { name: 'Vue 3', whenToChoose: 'If Vue templates are preferred.' },
      ],
      avoidedTechnologies: ['Micro-frontends'],
      groundedBriefReferences: ['REQ-A1'],
    },
    {
      category: 'BACKEND',
      recommendedChoice: 'Spring Boot (Java 21)',
      rationale: 'Validated checkout REST endpoints.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-A1'],
    },
    {
      category: 'DATABASE',
      recommendedChoice: 'PostgreSQL',
      rationale: 'Order and catalog integrity.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-A1'],
    },
    {
      category: 'SECURITY',
      recommendedChoice: 'Spring Security + HTTPS',
      rationale: 'Protects checkout flows.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-A1'],
    },
    {
      category: 'TESTING',
      recommendedChoice: 'Vitest + JUnit 5',
      rationale: 'Fast unit and API checks.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-A1'],
    },
    {
      category: 'DEPLOYMENT',
      recommendedChoice: 'Docker + Render',
      rationale: 'Simple containerized deployment.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-A1'],
    },
  ],
  unnecessaryTechnologiesAvoided: ['Micro-frontends'],
  unresolvedBriefBlockers: [],
  technologyExplanations: [],
  paymentGuidance: {
    applicable: true,
    applicabilityReason: 'Alpha Store includes online checkout.',
    advisoryNote: 'Check official gateway docs.',
    comparisonSummary: ['Razorpay fits INR checkouts well.'],
    options: [
      {
        id: 'PAY-RAZORPAY',
        name: 'Razorpay',
        overview: 'Indian payment gateway with UPI and cards.',
        idealUseCases: ['Alpha Store INR checkout'],
        integrationComplexity: 'LOW',
        integrationSummary: 'Hosted checkout + signed webhook.',
        geographicConsiderations: 'India-registered merchants.',
        pricingAndAvailabilityNote: 'Verify pricing on Razorpay docs.',
        officialDocsUrl: 'https://razorpay.com/docs/',
      },
    ],
  },
};

const PROJECT_A_STACK_VALIDATION: TechStackValidationResponse = {
  compatible: true,
  allRequiredCategoriesSelected: true,
  compatibilityIssues: [],
  aiRecommendations: PROJECT_A_GUIDANCE.recommendations,
  userApprovedTechnicalDecisions: [
    {
      category: 'FRONTEND',
      selectionSource: 'RECOMMENDED',
      selectedTechnology: 'React + TypeScript',
      decisionStatusLabel: 'User Approved',
      userApproved: true,
    },
  ],
  unapprovedTechProposals: [],
  missingCategories: [],
  boundaryNotice: 'Approved tech remains separate from client scope.',
};

const PROJECT_A_BLUEPRINT: DevelopmentBlueprintResponse = {
  projectTitle: 'Alpha Store E-Commerce MVP (Refined)',
  blueprintSummary: 'Alpha Store modular blueprint with Razorpay.',
  architecture: {
    style: 'Modular Monolith',
    rationale: 'Simple deployment.',
    layerTechnologies: { FRONTEND: 'React + TypeScript' },
    approvedTechnicalDecisions: [],
    unapprovedTechnicalSelections: [],
    outOfScopeGuardrails: ['Alpha Native Mobile App'],
  },
  modules: [],
  workflows: [],
  dataRequirements: {
    storageMode: 'PostgreSQL',
    confirmedDataEntities: ['Order'],
    stateAndRetentionNotes: [],
    unresolvedDataDecisions: [],
  },
  security: {
    selectedSecurityApproach: 'Spring Security + HTTPS',
    baselineControls: ['Input validation'],
    unresolvedSecurityDecisions: [],
  },
  testing: {
    selectedTestingApproach: 'Vitest + JUnit 5',
    testPlans: [],
    acceptanceChecks: [],
  },
  unresolvedDecisions: [
    {
      id: 'UNRES-A1',
      sourceId: 'REQ-RESP',
      category: 'Responsibilities',
      description: 'Alpha Store hosting owner pending confirmation.',
      priority: 'MEDIUM',
      handlingInstruction: 'Ask client before production cutover.',
    },
  ],
  provenanceBoundaryNote: 'Unresolved decisions remain explicitly marked.',
};

const PROJECT_A_MASTER_PROMPT: CustomizedPromptResponse = {
  deliveryMode: 'MASTER',
  toolProfile: {
    tool: 'CURSOR',
    displayName: 'Cursor',
    deliveryMode: 'MASTER',
    executionGuidance: ['Inspect open files before edits.'],
    doNotAssumeCapabilities: ['Do not assume external credentials.'],
  },
  masterPrompt: {
    title: 'Alpha Store Master Prompt',
    targetAiTool: 'CURSOR',
    targetMode: 'MASTER',
    promptMarkdown: '# Build Alpha Store with Razorpay checkout',
    includedConfirmedFeatures: ['Alpha Store online checkout'],
    excludedUnapprovedItems: ['Alpha Native Mobile App'],
    labeledUnresolvedDecisions: ['Alpha Store hosting owner'],
    activeGuardrails: ['Do not build mobile app'],
    readinessWarning: null,
  },
  phaseWisePrompts: null,
};

const PROJECT_A_PHASED_PROMPT: CustomizedPromptResponse = {
  deliveryMode: 'PHASE_WISE',
  toolProfile: {
    tool: 'CURSOR',
    displayName: 'Cursor',
    deliveryMode: 'PHASE_WISE',
    executionGuidance: ['Stop after each phase.'],
    doNotAssumeCapabilities: ['Do not assume external credentials.'],
  },
  masterPrompt: null,
  phaseWisePrompts: {
    title: 'Alpha Store Phased Prompts',
    targetAiTool: 'CURSOR',
    sharedContextDigest: 'Alpha Store modular stack.',
    excludedUnapprovedItems: ['Alpha Native Mobile App'],
    unresolvedDecisionsToConfirmBeforeBuild: ['Alpha Store hosting owner'],
    prompts: [
      {
        sequenceNumber: 1,
        phaseId: 'PHASE-A1',
        phaseTitle: 'Alpha Store Checkout API',
        dependsOnPhaseIds: [],
        phaseObjective: 'Implement Alpha Store checkout.',
        implementationScope: ['Checkout endpoint'],
        requiredTechnologies: ['Spring Boot (Java 21)'],
        verificationSteps: ['Run JUnit tests'],
        stopInstruction: 'STOP after Phase 1.',
        promptText: 'Build Alpha Store checkout API and stop.',
      },
    ],
  },
};

describe('End-to-end guided workflow and project state isolation', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(healthApi.fetchBackendHealth).mockResolvedValue({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'local',
      timestamp: '2026-12-29T08:15:00Z',
      aiMode: 'DEMO',
    });
  });

  it('completes full Project A workflow and guarantees zero state leakage after Reset and into Project B', async () => {
    const user = userEvent.setup();
    vi.mocked(briefsApi.analyzeBrief)
      .mockResolvedValueOnce(PROJECT_A_ANALYSIS)
      .mockResolvedValueOnce(PROJECT_B_ANALYSIS);
    vi.mocked(briefsApi.generateQuestionnaire)
      .mockResolvedValueOnce(PROJECT_A_QUESTIONNAIRE)
      .mockResolvedValueOnce({
        originalRequest: PROJECT_B_ANALYSIS.originalRequest,
        preservedEvidence: PROJECT_B_ANALYSIS.evidence,
        questionnaire: {
          id: 'QNR-B',
          title: 'Beta Clinic Questionnaire',
          questions: [],
        },
      });
    vi.mocked(briefsApi.validateQuestionnaireAnswers).mockResolvedValueOnce(
      PROJECT_A_VALIDATION,
    );
    vi.mocked(briefsApi.refineBrief).mockResolvedValueOnce(PROJECT_A_REFINED);
    vi.mocked(briefsApi.generateTechGuidance).mockResolvedValueOnce(
      PROJECT_A_GUIDANCE,
    );
    vi.mocked(briefsApi.validateTechStack).mockResolvedValueOnce(
      PROJECT_A_STACK_VALIDATION,
    );
    vi.mocked(briefsApi.generateBlueprint).mockResolvedValueOnce(
      PROJECT_A_BLUEPRINT,
    );
    vi.mocked(briefsApi.generateCustomizedPrompts)
      .mockResolvedValueOnce(PROJECT_A_MASTER_PROMPT)
      .mockResolvedValueOnce(PROJECT_A_PHASED_PROMPT);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Service Online')).toBeInTheDocument();
    });

    // Project A: Step 1 -> Analyze
    const input = screen.getByLabelText('Client Request Input');
    await user.type(input, PROJECT_A_ANALYSIS.originalRequest);
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    await waitFor(() => {
      expect(screen.getByText('Alpha Store online checkout')).toBeInTheDocument();
    });

    // Step 3: Interactive Questionnaire auto-loads directly -> Answer -> Client Approved -> Verify -> Refine
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await waitFor(() => {
      expect(screen.getByText('Alpha Store Questionnaire')).toBeInTheDocument();
    });

    await user.click(
      screen.getByRole('radio', { name: /Minimalist Catalog Grid/i }),
    );
    await user.click(screen.getByRole('button', { name: 'Review & Verify' }));
    await user.click(screen.getByLabelText('Confirmed directly by client'));
    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));

    await waitFor(() => {
      expect(screen.getByText('Answers Verified')).toBeInTheDocument();
    });

    await user.click(
      screen.getByRole('button', { name: 'Apply Verified Answers to Brief' }),
    );
    await waitFor(() => {
      expect(screen.getByText(/Brief refined successfully/i)).toBeInTheDocument();
    });

    // Step 4: Technology Selection -> Change Preferences, Tech Guidance, Gateway Selection, Stack Validation
    await user.click(
      screen.getByRole('button', { name: /4\. Technology Selection/i }),
    );

    await user.selectOptions(
      screen.getByLabelText('Experience Level'),
      'EXPERIENCED',
    );
    await user.selectOptions(
      screen.getByLabelText('AI Coding Tool'),
      'CURSOR',
    );

    await user.click(
      screen.getByRole('button', { name: 'Get Tech Guidance' }),
    );
    await waitFor(() => {
      expect(
        screen.getByText('Technology Guidance & Stack Selection'),
      ).toBeInTheDocument();
    });

    await user.click(
      screen.getByLabelText('Approve Frontend selection'),
    );
    await user.click(screen.getByRole('button', { name: 'Select Razorpay' }));
    await user.click(
      screen.getByRole('button', { name: 'Validate Selected Stack' }),
    );
    await waitFor(() => {
      expect(screen.getByText('Stack Compatible')).toBeInTheDocument();
    });

    // Step 5: Technology Explanations shows full explanations cleanly
    await user.click(
      screen.getByRole('button', { name: /5\. Technology Explanations/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Technology Explanations & Trade-offs' }),
    ).toBeInTheDocument();

    // Step 6: Final Brief & Readiness shows refined brief
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(
      screen.getByText('Alpha Store E-Commerce MVP (Refined)'),
    ).toBeInTheDocument();

    // Step 7: Development Prompts
    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    await user.click(
      screen.getByRole('button', { name: 'Generate Blueprint & Prompts' }),
    );
    await waitFor(() => {
      expect(
        screen.getByText('Final Project Blueprint: Alpha Store E-Commerce MVP (Refined)'),
      ).toBeInTheDocument();
    });

    expect(
      screen.getByText('Alpha Store hosting owner pending confirmation.'),
    ).toBeInTheDocument();
    expect(screen.getByLabelText('Master prompt editor')).toHaveValue(
      '# Build Alpha Store with Razorpay checkout',
    );

    await user.click(
      screen.getByRole('button', { name: 'Phase-Wise Prompts' }),
    );
    await waitFor(() => {
      expect(
        screen.getByText('Alpha Store Checkout API'),
      ).toBeInTheDocument();
    });

    // Reset Analysis wipes Project A results/questionnaire/guidance/blueprint while preserving input until cleared
    await user.click(screen.getByRole('button', { name: 'Reset Analysis' }));
    expect(
      screen.queryByRole('heading', { name: 'Brief Analysis Results' }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText('Alpha Store online checkout')).not.toBeInTheDocument();
    expect(screen.queryByText('Alpha Store Questionnaire')).not.toBeInTheDocument();
    expect(screen.queryByText(/Razorpay/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Final Project Blueprint/i)).not.toBeInTheDocument();

    // Start Project B and confirm complete state isolation
    await user.click(screen.getByRole('button', { name: 'Clear Input' }));
    expect(screen.queryByText(/Alpha Store/i)).not.toBeInTheDocument();
    await user.type(input, PROJECT_B_ANALYSIS.originalRequest);
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
      ).toBeInTheDocument();
    });
    expect(
      screen.getByText('Beta Clinic patient check-in queue'),
    ).toBeInTheDocument();
    expect(screen.queryByText(/Alpha Store/i)).not.toBeInTheDocument();

    // Step 3 starts fresh for Project B without Project A's questionnaire
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await waitFor(() => {
      expect(screen.getByText('Beta Clinic Questionnaire')).toBeInTheDocument();
    });
    expect(screen.queryByText('Alpha Store Questionnaire')).not.toBeInTheDocument();

    // Step 4 starts with reset preferences (BEGINNER / ANTIGRAVITY) and zero Project A tech data
    await user.click(
      screen.getByRole('button', { name: /4\. Technology Selection/i }),
    );
    expect(screen.getByLabelText('Experience Level')).toHaveValue('BEGINNER');
    expect(screen.getByLabelText('AI Coding Tool')).toHaveValue('ANTIGRAVITY');
    expect(
      screen.queryByText('Technology Guidance & Stack Selection'),
    ).not.toBeInTheDocument();
    expect(screen.queryByText(/Razorpay/i)).not.toBeInTheDocument();

    // Step 6 & Step 7 start fresh with Beta Clinic brief and no leaked Project A blueprint or prompts
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(screen.getByText('Beta Clinic Reception Portal')).toBeInTheDocument();
    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    expect(
      screen.queryByText(/Final Project Blueprint: Alpha Store/i),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByLabelText('Master prompt editor'),
    ).not.toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Generate Blueprint & Prompts' }),
    ).toBeInTheDocument();
  }, 15000);
});
