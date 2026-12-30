export type AiProviderMode = 'DEMO' | 'LIVE' | 'LIVE_UNCONFIGURED' | 'UNKNOWN';

export interface HealthResponse {
  status: string;
  service: string;
  version: string;
  environment: string;
  timestamp: string;
  aiMode?: AiProviderMode;
}

export interface ApiErrorResponse {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  path?: string;
  validationErrors?: Record<string, string>;
}

export type RequirementClassification = 'CONFIRMED' | 'UNCLEAR' | 'MISSING';

export type QuestionPriority = 'HIGH' | 'MEDIUM' | 'LOW';

export type ReadinessStatus = 'READY' | 'NEEDS_CLARIFICATION' | 'MISSING';

export type QuestionInputType =
  | 'SINGLE_CHOICE'
  | 'MULTIPLE_CHOICE'
  | 'TEXT'
  | 'NUMBER'
  | 'DATE';

export type AnswerStatus = 'ANSWERED' | 'NOT_SURE' | 'SKIPPED';

export type DecisionProvenance =
  | 'CLIENT_CONFIRMED_ORIGINAL'
  | 'USER_PROVIDED'
  | 'CLIENT_APPROVED'
  | 'AI_RECOMMENDED'
  | 'UNRESOLVED';

export type DecisionRespondentRole = 'DEVELOPER' | 'USER' | 'CLIENT' | 'AI';

export type ExperienceLevel = 'BEGINNER' | 'INTERMEDIATE' | 'EXPERIENCED';

export type BudgetTier = 'LOW' | 'MODERATE' | 'HIGH' | 'FLEXIBLE';

export type ProjectComplexity = 'SIMPLE' | 'MODERATE' | 'COMPLEX';

export type AiCodingTool =
  | 'ANTIGRAVITY'
  | 'CURSOR'
  | 'CLAUDE_CODE'
  | 'GITHUB_COPILOT'
  | 'WINDSURF'
  | 'CODEX'
  | 'CHATGPT'
  | 'GENERIC'
  | 'OTHER';

export interface DevelopmentTimeline {
  durationDays: number;
  summary: string;
  fixedDeadline: boolean;
}

export interface DeveloperPreferences {
  experienceLevel: ExperienceLevel;
  preferredLanguages: string[];
  budgetTier: BudgetTier;
  maxBudgetUsd?: number | null;
  projectComplexity: ProjectComplexity;
  developmentTimeline: DevelopmentTimeline;
  preferredAiTool: AiCodingTool;
  customAiToolName?: string | null;
  additionalNotes?: string | null;
}

export interface QuestionOption {
  id: string;
  label: string;
  description?: string | null;
}

export interface QuestionnaireQuestion {
  id: string;
  question: string;
  reason: string;
  priority: QuestionPriority;
  dimension: string;
  inputType: QuestionInputType;
  options: QuestionOption[];
  relatedRequirementIds: string[];
  allowCustomAnswer: boolean;
  allowNotSure: boolean;
  allowSkip: boolean;
  placeholder?: string | null;
  unit?: string | null;
  paymentGuidance?: PaymentGuidance | null;
}

export interface Questionnaire {
  id: string;
  title: string;
  questions: QuestionnaireQuestion[];
}

export interface QuestionnaireAnswer {
  questionId: string;
  inputType: QuestionInputType;
  status: AnswerStatus;
  selectedOptionIds: string[];
  textValue?: string | null;
  numberValue?: number | null;
  dateValue?: string | null;
  customAnswer?: string | null;
  note?: string | null;
  respondentRole?: DecisionRespondentRole | null;
  clientApproved?: boolean;
}

export interface AnswerValidationError {
  questionId: string;
  code: string;
  message: string;
}

export interface ValidatedAnswerDecision {
  questionId: string;
  inputType: QuestionInputType;
  status: AnswerStatus;
  provenance: DecisionProvenance;
  resolvedSummary: string;
  relatedRequirementIds: string[];
  requiresClientSignOff: boolean;
}

export interface QuestionnaireValidationRequest {
  questionnaire: Questionnaire;
  submission: QuestionnaireSubmission;
  originalConfirmedRequirements: Requirement[];
}

export interface QuestionnaireValidationResponse {
  valid: boolean;
  errors: AnswerValidationError[];
  originalClientConfirmed: Requirement[];
  userProvidedDecisions: ValidatedAnswerDecision[];
  clientApprovedDecisions: ValidatedAnswerDecision[];
  aiRecommendations: ValidatedAnswerDecision[];
  unresolvedDecisions: ValidatedAnswerDecision[];
}

export interface RefineBriefRequest {
  currentBriefAnalysis: BriefAnalysisResponse;
  questionnaire: Questionnaire;
  submission: QuestionnaireSubmission;
}

export interface ReadinessScoreSummary {
  readyCount: number;
  needsClarificationCount: number;
  missingCount: number;
  totalDimensions: number;
  scorePercent: number;
  scoringFormula: string;
  dimensionStatuses: Record<string, ReadinessStatus>;
}

export interface RefineBriefResponse {
  refinedBriefAnalysis: BriefAnalysisResponse;
  validationSummary: QuestionnaireValidationResponse;
  resolvedQuestionIds: string[];
  keptUnresolvedQuestionIds: string[];
  readinessBefore: ReadinessAssessment;
  readinessAfter: ReadinessAssessment;
  readinessScoreBefore: ReadinessScoreSummary;
  readinessScoreAfter: ReadinessScoreSummary;
}

export type TechGuidanceCategory =
  | 'FRONTEND'
  | 'BACKEND'
  | 'DATABASE'
  | 'SECURITY'
  | 'TESTING'
  | 'DEPLOYMENT';

export interface TechnologyAlternative {
  name: string;
  whenToChoose: string;
}

export interface CategoryRecommendation {
  category: TechGuidanceCategory;
  recommendedChoice: string;
  rationale: string;
  alternatives: TechnologyAlternative[];
  avoidedTechnologies: string[];
  groundedBriefReferences: string[];
}

export interface TechGuidanceRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
}

export interface TechnologyExplanation {
  id: string;
  name: string;
  category: TechGuidanceCategory;
  whatItIs: string;
  whyRecommended: string;
  projectSpecificUse: string;
  advantages: string[];
  limitations: string[];
  beginnerExplanation: string;
}

export type IntegrationComplexity = 'LOW' | 'MEDIUM' | 'HIGH';

export interface PaymentGatewayOption {
  id: string;
  name: string;
  overview: string;
  idealUseCases: string[];
  integrationComplexity: IntegrationComplexity;
  integrationSummary: string;
  geographicConsiderations: string;
  pricingAndAvailabilityNote: string;
  officialDocsUrl: string;
}

export interface PaymentGuidance {
  applicable: boolean;
  applicabilityReason: string;
  advisoryNote: string;
  options: PaymentGatewayOption[];
  comparisonSummary: string[];
}

export interface TechGuidanceResponse {
  advisoryDisclaimer: string;
  architectureOverview: string;
  recommendations: CategoryRecommendation[];
  unnecessaryTechnologiesAvoided: string[];
  unresolvedBriefBlockers: string[];
  technologyExplanations: TechnologyExplanation[];
  paymentGuidance?: PaymentGuidance | null;
}

export type TechSelectionSource =
  | 'RECOMMENDED'
  | 'ALTERNATIVE'
  | 'CUSTOM'
  | 'NOT_REQUIRED';

export type CompatibilitySeverity = 'ERROR' | 'WARNING';

export interface SelectedCategoryTech {
  category: TechGuidanceCategory;
  selectionSource: TechSelectionSource;
  technologyName: string;
  userApproved: boolean;
  rationaleNote?: string | null;
}

export interface TechStackSelectionRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  aiGuidance: TechGuidanceResponse;
  selections: SelectedCategoryTech[];
  selectedPaymentGateway?: string | null;
}

export interface TechCompatibilityIssue {
  severity: CompatibilitySeverity;
  code: string;
  affectedCategories: TechGuidanceCategory[];
  explanation: string;
  suggestedResolution: string;
}

export interface UserApprovedTechDecision {
  category: TechGuidanceCategory;
  selectionSource: TechSelectionSource;
  selectedTechnology: string;
  decisionStatusLabel: string;
  userApproved: boolean;
}

export interface TechStackValidationResponse {
  compatible: boolean;
  allRequiredCategoriesSelected: boolean;
  compatibilityIssues: TechCompatibilityIssue[];
  aiRecommendations: CategoryRecommendation[];
  userApprovedTechnicalDecisions: UserApprovedTechDecision[];
  unapprovedTechProposals: UserApprovedTechDecision[];
  missingCategories: TechGuidanceCategory[];
  boundaryNotice: string;
}

export interface DevelopmentBlueprintRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  selectedTechnologies: SelectedCategoryTech[];
  selectedPaymentGateway?: string | null;
}

export interface BlueprintArchitecture {
  style: string;
  rationale: string;
  layerTechnologies: Record<string, string>;
  approvedTechnicalDecisions: UserApprovedTechDecision[];
  unapprovedTechnicalSelections: UserApprovedTechDecision[];
  outOfScopeGuardrails: string[];
}

export interface BlueprintModule {
  id: string;
  name: string;
  responsibility: string;
  groundedSourceIds: string[];
  dependentOpenDecisions: string[];
}

export interface BlueprintWorkflow {
  id: string;
  name: string;
  trigger: string;
  steps: string[];
  relatedModuleIds: string[];
  openDecisionGates: string[];
}

export interface BlueprintDataRequirements {
  storageMode: string;
  confirmedDataEntities: string[];
  stateAndRetentionNotes: string[];
  unresolvedDataDecisions: string[];
}

export interface BlueprintSecuritySpec {
  selectedSecurityApproach: string;
  baselineControls: string[];
  unresolvedSecurityDecisions: string[];
}

export interface BlueprintTestPlanItem {
  suiteName: string;
  targetLayer: string;
  focusAreas: string[];
}

export interface BlueprintTestingSpec {
  selectedTestingApproach: string;
  testPlans: BlueprintTestPlanItem[];
  acceptanceChecks: string[];
}

export interface UnresolvedBlueprintDecision {
  id: string;
  sourceId: string;
  category: string;
  description: string;
  priority: QuestionPriority;
  handlingInstruction: string;
}

export interface DevelopmentBlueprintResponse {
  projectTitle: string;
  blueprintSummary: string;
  architecture: BlueprintArchitecture;
  modules: BlueprintModule[];
  workflows: BlueprintWorkflow[];
  dataRequirements: BlueprintDataRequirements;
  security: BlueprintSecuritySpec;
  testing: BlueprintTestingSpec;
  unresolvedDecisions: UnresolvedBlueprintDecision[];
  provenanceBoundaryNote: string;
}

export type PromptDeliveryMode = 'MASTER' | 'PHASE_WISE';

export type PromptTargetMode =
  | 'MASTER'
  | 'PHASE_WISE'
  | 'FULL_MVP'
  | 'PHASED_PLAN'
  | 'BACKEND_API'
  | 'FRONTEND_UI'
  | 'TEST_PLAN';

export interface CodingPromptRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  blueprint: DevelopmentBlueprintResponse;
  targetMode: PromptTargetMode;
  additionalEngineeringNotes?: string | null;
}

export type PromptReadinessStatus = 'DRAFT_PREVIEW' | 'DEVELOPMENT_READY';

export interface CodingPromptResponse {
  title: string;
  targetAiTool: AiCodingTool;
  targetMode: PromptTargetMode;
  promptMarkdown: string;
  includedConfirmedFeatures: string[];
  excludedUnapprovedItems: string[];
  labeledUnresolvedDecisions: string[];
  activeGuardrails: string[];
  readinessWarning?: string | null;
  promptReadinessStatus?: PromptReadinessStatus;
  draftPreview?: boolean;
  criticalBlockers?: string[];
  pendingStackApprovals?: string[];
}

export interface PhasedPromptRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  blueprint: DevelopmentBlueprintResponse;
  maxCharsPerPrompt?: number;
}

export interface SequentialDevelopmentPrompt {
  sequenceNumber: number;
  phaseId: string;
  phaseTitle: string;
  dependsOnPhaseIds: string[];
  phaseObjective: string;
  implementationScope: string[];
  requiredTechnologies: string[];
  verificationSteps: string[];
  stopInstruction: string;
  promptText: string;
  blocked?: boolean;
  blockingReasons?: string[];
}

export interface PhasedPromptResponse {
  title: string;
  targetAiTool: AiCodingTool;
  sharedContextDigest: string;
  prompts: SequentialDevelopmentPrompt[];
  excludedUnapprovedItems: string[];
  unresolvedDecisionsToConfirmBeforeBuild: string[];
  promptReadinessStatus?: PromptReadinessStatus;
  draftPreview?: boolean;
  criticalBlockers?: string[];
  pendingStackApprovals?: string[];
  readinessSummary?: string | null;
}

export interface ToolCustomizationProfile {
  tool: AiCodingTool;
  displayName: string;
  deliveryMode: PromptDeliveryMode;
  executionGuidance: string[];
  doNotAssumeCapabilities: string[];
}

export interface CustomizedPromptRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  blueprint: DevelopmentBlueprintResponse;
  deliveryMode: PromptDeliveryMode;
  targetMode?: PromptTargetMode | null;
  maxCharsPerPrompt?: number;
  additionalEngineeringNotes?: string | null;
}

export interface CustomizedPromptResponse {
  deliveryMode: PromptDeliveryMode;
  toolProfile: ToolCustomizationProfile;
  masterPrompt?: CodingPromptResponse | null;
  phaseWisePrompts?: PhasedPromptResponse | null;
}

export interface TechExplanationRequest {
  briefAnalysis: BriefAnalysisResponse;
  developerPreferences: DeveloperPreferences;
  recommendations: CategoryRecommendation[];
}

export interface TechExplanationResponse {
  advisoryDisclaimer: string;
  explanations: TechnologyExplanation[];
}

export interface QuestionnaireSubmission {
  questionnaireId: string;
  answers: QuestionnaireAnswer[];
}

export interface QuestionnaireGenerationRequest {
  originalRequest: string;
  confirmedRequirements: Requirement[];
  unclearRequirements: Requirement[];
  missingDecisions: Requirement[];
  evidence: EvidenceItem[];
  contradictions: Contradiction[];
  projectType?: string | null;
  previousAnswers?: QuestionnaireAnswer[];
}

export interface QuestionnaireGenerationResponse {
  originalRequest: string;
  questionnaire: Questionnaire;
  preservedEvidence: EvidenceItem[];
}

export interface AnalyzeRequest {
  originalRequest: string;
}

export interface Requirement {
  id: string;
  category: string;
  description: string;
  classification: RequirementClassification;
  evidence: string | null;
  explanation: string;
}

export interface EvidenceItem {
  id: string;
  quote: string;
  verified: boolean;
  startOffset: number | null;
  endOffset: number | null;
  relatedRequirementIds: string[];
}

export interface Deliverable {
  id: string;
  description: string;
  source: string | null;
  confirmed: boolean;
  userAdded: boolean;
}

export interface ClarificationQuestion {
  id: string;
  question: string;
  priority: QuestionPriority;
  reason: string;
}

export interface Contradiction {
  id: string;
  description: string;
  conflictingStatements: string[];
  impact: string;
}

export interface OpenBriefDecision {
  id: string;
  description: string;
  category: string;
  classification: RequirementClassification;
  priority: QuestionPriority;
  linkedQuestionId?: string | null;
  linkedQuestionPrompt?: string | null;
  interactiveTopicKey?: string | null;
}

export interface DraftBrief {
  title: string;
  overview: string;
  inScope: string[];
  outOfScope: string[];
  timeline: string | null;
  constraints: string[];
  acceptanceCriteria: string[];
  responsibilities?: string[];
  designAndPerformance?: string[];
  openDecisions?: OpenBriefDecision[];
}

export interface ReadinessAssessment {
  scope: ReadinessStatus;
  deliverables: ReadinessStatus;
  timeline: ReadinessStatus;
  responsibilities: ReadinessStatus;
  constraints: ReadinessStatus;
  acceptanceCriteria: ReadinessStatus;
  reasons?: Record<string, string>;
}

export interface BriefAnalysisResponse {
  originalRequest: string;
  confirmedRequirements: Requirement[];
  unclearRequirements: Requirement[];
  missingDecisions: Requirement[];
  evidence: EvidenceItem[];
  deliverables: Deliverable[];
  clarificationQuestions: ClarificationQuestion[];
  draftBrief: DraftBrief;
  contradictions: Contradiction[];
  readinessAssessment: ReadinessAssessment;
}
