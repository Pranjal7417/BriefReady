import { useEffect, useId, useState } from 'react';
import type {
  CategoryRecommendation,
  IntegrationComplexity,
  PaymentGatewayOption,
  SelectedCategoryTech,
  TechGuidanceCategory,
  TechGuidanceResponse,
  TechSelectionSource,
  TechStackValidationResponse,
  TechnologyExplanation,
} from '../../api/types';
import { Badge, Button, Card } from '../ui';

export type TechGuidanceSectionMode = 'full' | 'selection' | 'explanations';

export interface TechGuidancePanelProps {
  guidance: TechGuidanceResponse;
  sectionMode?: TechGuidanceSectionMode;
  onOpenExplanationsStep?: () => void;
  onOpenSelectionStep?: () => void;
  selections?: SelectedCategoryTech[];
  onSelectionChange?: (updatedSelections: SelectedCategoryTech[]) => void;
  selectedPaymentGateway?: string | null;
  onSelectPaymentGateway?: (gatewayName: string | null) => void;
  onValidateStack?: (
    selections: SelectedCategoryTech[],
    selectedPaymentGateway?: string | null,
  ) =>
    | Promise<TechStackValidationResponse | null | void>
    | TechStackValidationResponse
    | null
    | void;
  validationResult?: TechStackValidationResponse | null;
  isValidating?: boolean;
  validationError?: string | null;
}

const CATEGORY_LABELS: Record<TechGuidanceCategory, string> = {
  FRONTEND: 'Frontend',
  BACKEND: 'Backend',
  DATABASE: 'Database',
  SECURITY: 'Security',
  TESTING: 'Testing',
  DEPLOYMENT: 'Deployment',
};

function findExplanationsForRecommendation(
  rec: CategoryRecommendation,
  explanations: TechnologyExplanation[],
): TechnologyExplanation[] {
  const categoryMatches = explanations.filter(
    (exp) => exp.category === rec.category,
  );
  if (categoryMatches.length > 0) {
    return categoryMatches;
  }
  const byExactName = explanations.filter(
    (exp) =>
      exp.name.trim().toLowerCase() === rec.recommendedChoice.trim().toLowerCase(),
  );
  return byExactName;
}

function buildInitialSelections(
  guidance: TechGuidanceResponse,
): SelectedCategoryTech[] {
  return guidance.recommendations.map((rec) => ({
    category: rec.category,
    selectionSource: 'RECOMMENDED',
    technologyName: rec.recommendedChoice,
    userApproved: false,
    rationaleNote: null,
  }));
}

function renderComplexityBadge(complexity: IntegrationComplexity) {
  switch (complexity) {
    case 'LOW':
      return <Badge variant="confirmed" label="Low Integration Effort" />;
    case 'MEDIUM':
      return <Badge variant="unclear" label="Medium Integration Effort" />;
    case 'HIGH':
      return <Badge variant="missing" label="High Integration Effort" />;
  }
}

function getSafeHttpsUrl(rawUrl: string | null | undefined): string | null {
  if (!rawUrl) {
    return null;
  }
  try {
    const parsed = new URL(rawUrl.trim());
    return parsed.protocol === 'https:' ? parsed.toString() : null;
  } catch {
    return null;
  }
}

interface TechnologyGuidanceCardProps {
  recommendation: CategoryRecommendation;
  explanations: TechnologyExplanation[];
  selection: SelectedCategoryTech;
  sectionMode: TechGuidanceSectionMode;
  onSelect: (nextSelection: SelectedCategoryTech) => void;
}

function TechnologyGuidanceCard({
  recommendation,
  explanations,
  selection,
  sectionMode,
  onSelect,
}: TechnologyGuidanceCardProps) {
  const showExplanations =
    sectionMode === 'full' || sectionMode === 'explanations';
  const showSelectionControls =
    sectionMode === 'full' || sectionMode === 'selection';
  const [learnMoreOpen, setLearnMoreOpen] = useState(false);
  const [customDraft, setCustomDraft] = useState(
    selection.selectionSource === 'CUSTOM' ? selection.technologyName : '',
  );
  const learnMoreId = useId();

  useEffect(() => {
    if (selection.selectionSource === 'CUSTOM') {
      setCustomDraft(selection.technologyName);
    }
  }, [selection.selectionSource, selection.technologyName]);

  const primaryExplanation = explanations[0];
  const categoryLabel =
    CATEGORY_LABELS[recommendation.category] ?? recommendation.category;
  const purposeText =
    primaryExplanation?.whatItIs ??
    `Core ${categoryLabel.toLowerCase()} layer supporting the confirmed project scope.`;
  const projectUseText =
    primaryExplanation?.projectSpecificUse ?? recommendation.rationale;
  const advantages = primaryExplanation?.advantages ?? [recommendation.rationale];
  const tradeOffs = primaryExplanation?.limitations ?? [];
  const radioGroupName = `tech-choice-${recommendation.category}`;

  const handleSourceChoice = (
    source: TechSelectionSource,
    technologyName: string,
    preserveApproval = false,
  ) => {
    onSelect({
      ...selection,
      category: recommendation.category,
      selectionSource: source,
      technologyName,
      userApproved: preserveApproval ? selection.userApproved : false,
    });
  };

  return (
    <article
      aria-label={`${categoryLabel} technology guidance card`}
      className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-4 sm:p-5"
    >
      <div className="space-y-3">
        <div className="flex flex-wrap items-start justify-between gap-2 border-b border-slate-200 pb-3">
          <div>
            <span className="text-[11px] font-semibold uppercase tracking-wider text-blue-700">
              {categoryLabel}
            </span>
            <h3 className="mt-0.5 text-base font-semibold text-slate-900">
              {recommendation.recommendedChoice}
            </h3>
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            {selection.selectionSource === 'NOT_REQUIRED' ? (
              <Badge variant="neutral" label="Not Required" />
            ) : (
              <Badge variant="info" label="Recommended" />
            )}
            {selection.userApproved ? (
              <Badge variant="confirmed" label="Approved" />
            ) : (
              <Badge variant="unclear" label="Pending Approval" />
            )}
          </div>
        </div>

        {!showExplanations ? (
          <p className="text-xs leading-relaxed text-slate-600">
            {recommendation.rationale}
          </p>
        ) : (
          <div className="space-y-2.5 text-xs leading-relaxed text-slate-700">
            <div>
              <p className="font-semibold text-slate-900">Purpose</p>
              <p className="mt-0.5">{purposeText}</p>
            </div>

            <div>
              <p className="font-semibold text-slate-900">Project-Specific Use</p>
              <p className="mt-0.5">{projectUseText}</p>
            </div>

            <div>
              <p className="font-semibold text-slate-900">Key Advantages</p>
              <ul className="mt-1 list-disc space-y-1 pl-4 text-slate-700">
                {advantages.map((advantage, idx) => (
                  <li key={`${recommendation.category}-adv-${idx}`}>{advantage}</li>
                ))}
              </ul>
            </div>

            {tradeOffs.length > 0 && (
              <div>
                <p className="font-semibold text-slate-900">
                  Trade-offs & Limitations
                </p>
                <ul className="mt-1 list-disc space-y-1 pl-4 text-slate-700">
                  {tradeOffs.map((limit, idx) => (
                    <li key={`${recommendation.category}-lim-${idx}`}>{limit}</li>
                  ))}
                </ul>
              </div>
            )}

            {explanations.length > 0 && (
              <div className="space-y-2">
                <p className="font-semibold text-slate-900">
                  Languages, Frameworks & Tools Explained Independently
                </p>
                <ul className="space-y-2">
                  {explanations.map((exp) => (
                    <li
                      key={exp.id}
                      className="rounded-lg border border-slate-200 bg-slate-50 p-2.5"
                    >
                      <p className="font-semibold text-slate-900">{exp.name}</p>
                      <p className="mt-0.5 text-slate-700">
                        <span className="font-medium text-slate-900">
                          In plain words:{' '}
                        </span>
                        {exp.beginnerExplanation}
                      </p>
                      <p className="mt-0.5 text-slate-700">
                        <span className="font-medium text-slate-900">
                          Use in this project:{' '}
                        </span>
                        {exp.projectSpecificUse}
                      </p>
                      {exp.limitations.length > 0 && (
                        <p className="mt-0.5 text-slate-600">
                          <span className="font-medium text-slate-900">
                            Trade-off:{' '}
                          </span>
                          {exp.limitations[0]}
                        </p>
                      )}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            <div>
              <p className="font-semibold text-slate-900">Alternatives</p>
              {recommendation.alternatives.length === 0 ? (
                <p className="mt-0.5 text-slate-500">
                  No alternatives suggested for this layer.
                </p>
              ) : (
                <ul className="mt-1 space-y-1.5">
                  {recommendation.alternatives.map((alt) => (
                    <li
                      key={alt.name}
                      className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5"
                    >
                      <span className="font-semibold text-slate-900">
                        {alt.name}:{' '}
                      </span>
                      <span className="text-slate-600">{alt.whenToChoose}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        )}

        {showExplanations && (
          <div>
            <button
              type="button"
              aria-expanded={learnMoreOpen}
              aria-controls={learnMoreId}
              aria-label={`Learn More about ${recommendation.recommendedChoice} (${categoryLabel})`}
              onClick={() => setLearnMoreOpen((prev) => !prev)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-blue-200 bg-blue-50 px-3 py-1.5 text-xs font-medium text-blue-700 transition-colors hover:bg-blue-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
            >
              <span aria-hidden="true">{learnMoreOpen ? '▾' : '▸'}</span>
              <span>{learnMoreOpen ? 'Hide Learn More' : 'Learn More'}</span>
            </button>

            {learnMoreOpen && (
              <div
                id={learnMoreId}
                className="mt-2.5 space-y-2 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700"
              >
                <div>
                  <p className="font-semibold text-slate-900">
                    Beginner-Friendly Summary
                  </p>
                  <p className="mt-0.5 leading-relaxed">
                    {primaryExplanation?.beginnerExplanation ?? recommendation.rationale}
                  </p>
                </div>

                <div>
                  <p className="font-semibold text-slate-900">
                    Why Recommended Here
                  </p>
                  <p className="mt-0.5 leading-relaxed">
                    {primaryExplanation?.whyRecommended ?? recommendation.rationale}
                  </p>
                </div>

                {tradeOffs.length > 0 && (
                  <div>
                    <p className="font-semibold text-slate-900">
                      Limitations to Keep in Mind
                    </p>
                    <ul className="mt-1 list-disc space-y-0.5 pl-4">
                      {tradeOffs.map((limit, idx) => (
                        <li key={`${recommendation.category}-more-lim-${idx}`}>
                          {limit}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}

                {recommendation.avoidedTechnologies.length > 0 && (
                  <div>
                    <p className="font-semibold text-slate-900">
                      Avoided for Simplicity
                    </p>
                    <p className="mt-0.5 text-slate-600">
                      {recommendation.avoidedTechnologies.join(', ')}
                    </p>
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </div>

      {showSelectionControls ? (
        <fieldset className="mt-4 space-y-2 border-t border-slate-200 pt-3.5">
        <legend className="text-[11px] font-semibold uppercase tracking-wider text-slate-600">
          Your {categoryLabel} Choice
        </legend>

        <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 text-xs text-slate-900 hover:border-blue-300">
          <input
            type="radio"
            name={radioGroupName}
            checked={selection.selectionSource === 'RECOMMENDED'}
            onChange={() =>
              handleSourceChoice('RECOMMENDED', recommendation.recommendedChoice)
            }
            className="h-3.5 w-3.5 text-blue-600 focus:ring-blue-600"
          />
          <span className="font-medium">
            Use Recommended: {recommendation.recommendedChoice}
          </span>
        </label>

        {recommendation.alternatives.map((alt) => (
          <label
            key={`${recommendation.category}-choice-${alt.name}`}
            className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 text-xs text-slate-900 hover:border-blue-300"
          >
            <input
              type="radio"
              name={radioGroupName}
              checked={
                selection.selectionSource === 'ALTERNATIVE' &&
                selection.technologyName === alt.name
              }
              onChange={() => handleSourceChoice('ALTERNATIVE', alt.name)}
              className="h-3.5 w-3.5 text-blue-600 focus:ring-blue-600"
            />
            <span className="font-medium">Use Alternative: {alt.name}</span>
          </label>
        ))}

        <div className="rounded-lg border border-slate-200 bg-slate-50 p-2">
          <label className="flex cursor-pointer items-center gap-2 text-xs text-slate-900">
            <input
              type="radio"
              name={radioGroupName}
              checked={selection.selectionSource === 'CUSTOM'}
              onChange={() =>
                handleSourceChoice(
                  'CUSTOM',
                  customDraft.trim() || recommendation.recommendedChoice,
                )
              }
              className="h-3.5 w-3.5 text-blue-600 focus:ring-blue-600"
            />
            <span className="font-medium">Use Custom Technology</span>
          </label>

          {selection.selectionSource === 'CUSTOM' && (
            <input
              type="text"
              aria-label={`Custom technology for ${categoryLabel}`}
              placeholder={`Enter ${categoryLabel.toLowerCase()} choice...`}
              value={customDraft}
              onChange={(e) => {
                const nextValue = e.target.value;
                setCustomDraft(nextValue);
                handleSourceChoice('CUSTOM', nextValue, true);
              }}
              className="mt-2 w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          )}
        </div>

        <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 text-xs text-slate-900 hover:border-blue-300">
          <input
            type="radio"
            name={radioGroupName}
            checked={selection.selectionSource === 'NOT_REQUIRED'}
            onChange={() =>
              handleSourceChoice(
                'NOT_REQUIRED',
                'Not required for this project',
              )
            }
            className="h-3.5 w-3.5 text-blue-600 focus:ring-blue-600"
          />
          <span className="font-medium">
            Not Required (omit {categoryLabel.toLowerCase()} layer)
          </span>
        </label>

        <label className="inline-flex cursor-pointer items-center gap-2 pt-1 text-xs font-semibold text-slate-900">
          <input
            type="checkbox"
            checked={selection.userApproved}
            aria-label={`Approve ${categoryLabel} selection`}
            onChange={(e) =>
              onSelect({
                ...selection,
                userApproved: e.target.checked,
              })
            }
            className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
          />
          <span>
            Approve for my build (stays unapproved until you confirm)
          </span>
        </label>
      </fieldset>
      ) : (
        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-2.5 text-xs text-slate-600">
          <span>
            Selected:{' '}
            <strong className="text-slate-900">
              {selection.technologyName}
            </strong>
          </span>
          <Badge variant="neutral" label={selection.selectionSource} />
        </div>
      )}
    </article>
  );
}

interface PaymentComparisonSectionProps {
  options: PaymentGatewayOption[];
  applicabilityReason: string;
  advisoryNote: string;
  comparisonSummary: string[];
  selectedGateway: string | null;
  onSelectGateway?: (gatewayName: string | null) => void;
}

function PaymentComparisonSection({
  options,
  applicabilityReason,
  advisoryNote,
  comparisonSummary,
  selectedGateway,
  onSelectGateway,
}: PaymentComparisonSectionProps) {
  return (
    <Card
      title="Payment Gateway Comparisons"
      subtitle={applicabilityReason}
      headerAction={<Badge variant="info" label="Payment-Relevant Project" />}
    >
      <div className="space-y-4">
        <div className="rounded-xl border border-amber-200 bg-amber-50/70 px-3.5 py-2.5 text-xs text-amber-950">
          <span className="font-semibold">Advisory note: </span>
          {advisoryNote}
        </div>

        {comparisonSummary.length > 0 && (
          <ul className="list-disc space-y-1 pl-5 text-xs text-slate-700">
            {comparisonSummary.map((bullet, idx) => (
              <li key={`pay-sum-${idx}`}>{bullet}</li>
            ))}
          </ul>
        )}

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {options.map((option) => {
            const isSelected = selectedGateway === option.name;
            return (
              <div
                key={option.id}
                className={[
                  'flex flex-col justify-between rounded-lg border p-3.5',
                  isSelected
                    ? 'border-blue-600 bg-blue-50/40'
                    : 'border-slate-200 bg-slate-50',
                ].join(' ')}
              >
                <div className="space-y-2 text-xs text-slate-700">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h4 className="text-sm font-semibold text-slate-900">
                      {option.name}
                    </h4>
                    {renderComplexityBadge(option.integrationComplexity)}
                  </div>

                  <p>{option.overview}</p>

                  <div>
                    <p className="font-semibold text-slate-900">
                      Ideal Use Cases
                    </p>
                    <ul className="mt-1 list-disc space-y-0.5 pl-4">
                      {option.idealUseCases.map((useCase, idx) => (
                        <li key={`${option.id}-uc-${idx}`}>{useCase}</li>
                      ))}
                    </ul>
                  </div>

                  <p>
                    <span className="font-semibold text-slate-900">
                      Integration:{' '}
                    </span>
                    {option.integrationSummary}
                  </p>

                  <p>
                    <span className="font-semibold text-slate-900">
                      Geography & Fit:{' '}
                    </span>
                    {option.geographicConsiderations}
                  </p>

                  <p className="text-[11px] text-slate-600">
                    {option.pricingAndAvailabilityNote}
                  </p>
                </div>

                <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-2.5">
                  {(() => {
                    const safeDocsUrl = getSafeHttpsUrl(option.officialDocsUrl);
                    return safeDocsUrl ? (
                      <a
                        href={safeDocsUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="rounded text-xs font-medium text-blue-700 underline hover:text-blue-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                      >
                        Official Docs
                      </a>
                    ) : (
                      <span className="text-[11px] text-slate-500">
                        Docs URL unavailable
                      </span>
                    );
                  })()}

                  {onSelectGateway && (
                    <Button
                      type="button"
                      variant={isSelected ? 'primary' : 'outline'}
                      size="sm"
                      onClick={() =>
                        onSelectGateway(isSelected ? null : option.name)
                      }
                    >
                      {isSelected ? 'Selected Gateway' : `Select ${option.name}`}
                    </Button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </Card>
  );
}

export function TechGuidancePanel({
  guidance,
  sectionMode = 'full',
  onOpenExplanationsStep,
  onOpenSelectionStep,
  selections: controlledSelections,
  onSelectionChange,
  selectedPaymentGateway: controlledGateway,
  onSelectPaymentGateway,
  onValidateStack,
  validationResult = null,
  isValidating = false,
  validationError = null,
}: TechGuidancePanelProps) {
  const [internalSelections, setInternalSelections] = useState<
    SelectedCategoryTech[]
  >(() => buildInitialSelections(guidance));
  const [internalGateway, setInternalGateway] = useState<string | null>(null);

  useEffect(() => {
    setInternalSelections(buildInitialSelections(guidance));
    setInternalGateway(null);
  }, [guidance]);

  const activeSelections = controlledSelections ?? internalSelections;
  const activeGateway =
    controlledGateway !== undefined ? controlledGateway : internalGateway;

  const getSelectionForCategory = (
    rec: CategoryRecommendation,
  ): SelectedCategoryTech =>
    activeSelections.find((item) => item.category === rec.category) ?? {
      category: rec.category,
      selectionSource: 'RECOMMENDED',
      technologyName: rec.recommendedChoice,
      userApproved: false,
      rationaleNote: null,
    };

  const handleCategorySelectionChange = (updated: SelectedCategoryTech) => {
    const exists = activeSelections.some(
      (item) => item.category === updated.category,
    );
    const nextSelections = exists
      ? activeSelections.map((item) =>
          item.category === updated.category ? updated : item,
        )
      : [...activeSelections, updated];

    if (controlledSelections === undefined) {
      setInternalSelections(nextSelections);
    }
    onSelectionChange?.(nextSelections);
  };

  const handleGatewaySelection = (gatewayName: string | null) => {
    if (controlledGateway === undefined) {
      setInternalGateway(gatewayName);
    }
    onSelectPaymentGateway?.(gatewayName);
  };

  const approvedCount = activeSelections.filter(
    (item) => item.userApproved,
  ).length;
  const showPaymentComparison =
    guidance.paymentGuidance?.applicable === true &&
    guidance.paymentGuidance.options.length > 0;
  const showSelectionHeader =
    sectionMode === 'full' || sectionMode === 'selection';
  const showExplanationsOverview =
    sectionMode === 'full' || sectionMode === 'explanations';

  return (
    <div className="space-y-5">
      <Card
        title={
          sectionMode === 'explanations'
            ? 'Technology Explanations & Trade-offs'
            : 'Technology Guidance & Stack Selection'
        }
        subtitle={
          sectionMode === 'explanations'
            ? 'Plain-language guides covering what each recommended layer does, project-specific uses, trade-offs, alternatives, and payment gateways.'
            : 'Select your preferred technologies, mark unnecessary layers Not Required, and explicitly approve your stack before generating prompts.'
        }
        headerAction={
          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={approvedCount > 0 ? 'confirmed' : 'neutral'}
              label={`${approvedCount} / ${guidance.recommendations.length} Approved`}
            />
            {sectionMode === 'selection' && onOpenExplanationsStep && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={onOpenExplanationsStep}
              >
                Read Plain-Language Explanations
              </Button>
            )}
            {sectionMode === 'explanations' && onOpenSelectionStep && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={onOpenSelectionStep}
              >
                Back to Stack Selection
              </Button>
            )}
          </div>
        }
      >
        <div className="space-y-3 text-xs leading-relaxed">
          <div className="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-2.5 text-slate-800">
            <span className="font-semibold text-slate-900">Advisory Boundary: </span>
            {guidance.advisoryDisclaimer}
          </div>

          {showExplanationsOverview && (
            <div className="rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-3 text-slate-700">
              <p className="font-semibold text-slate-900">Architecture Overview</p>
              <p className="mt-1">{guidance.architectureOverview}</p>
            </div>
          )}

          {showSelectionHeader && guidance.unresolvedBriefBlockers.length > 0 && (
            <div className="rounded-xl border border-amber-200 bg-amber-50/70 px-3.5 py-2.5 text-amber-950">
              <p className="font-semibold">Unresolved Brief Blockers</p>
              <ul className="mt-1 list-disc space-y-0.5 pl-4">
                {guidance.unresolvedBriefBlockers.map((blocker, idx) => (
                  <li key={`blocker-${idx}`}>{blocker}</li>
                ))}
              </ul>
            </div>
          )}

          {showExplanationsOverview && guidance.unnecessaryTechnologiesAvoided.length > 0 && (
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="font-semibold text-slate-600">
                Kept simple (skipped):
              </span>
              {guidance.unnecessaryTechnologiesAvoided.map((tech) => (
                <Badge key={tech} variant="neutral" label={tech} />
              ))}
            </div>
          )}
        </div>
      </Card>

      {guidance.recommendations.length === 0 ? (
        <Card
          title="No Technology Recommendations Yet"
          subtitle="Generate recommendations after reviewing your project scope."
        >
          <p className="text-xs text-slate-600">
            No stack layers were returned for this request. Adjust preferences above and try again.
          </p>
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
          {guidance.recommendations.map((rec) => (
            <TechnologyGuidanceCard
              key={rec.category}
              recommendation={rec}
              explanations={findExplanationsForRecommendation(
                rec,
                guidance.technologyExplanations,
              )}
              selection={getSelectionForCategory(rec)}
              sectionMode={sectionMode}
              onSelect={handleCategorySelectionChange}
            />
          ))}
        </div>
      )}

      {showPaymentComparison &&
        guidance.paymentGuidance &&
        sectionMode === 'selection' && (
          <Card
            title="Payment Gateway Selection"
            subtitle={guidance.paymentGuidance.applicabilityReason}
            headerAction={
              onOpenExplanationsStep ? (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={onOpenExplanationsStep}
                >
                  Compare Gateway Details
                </Button>
              ) : undefined
            }
          >
            <div className="flex flex-wrap gap-2">
              {guidance.paymentGuidance.options.map((option) => {
                const isSelected = activeGateway === option.name;
                return (
                  <Button
                    key={option.id}
                    type="button"
                    variant={isSelected ? 'primary' : 'outline'}
                    size="sm"
                    onClick={() =>
                      handleGatewaySelection(isSelected ? null : option.name)
                    }
                  >
                    {isSelected ? `Selected: ${option.name}` : `Select ${option.name}`}
                  </Button>
                );
              })}
            </div>
          </Card>
        )}

      {showPaymentComparison &&
        guidance.paymentGuidance &&
        (sectionMode === 'full' || sectionMode === 'explanations') && (
          <PaymentComparisonSection
            options={guidance.paymentGuidance.options}
            applicabilityReason={guidance.paymentGuidance.applicabilityReason}
            advisoryNote={guidance.paymentGuidance.advisoryNote}
            comparisonSummary={guidance.paymentGuidance.comparisonSummary}
            selectedGateway={activeGateway}
            onSelectGateway={handleGatewaySelection}
          />
        )}

      {onValidateStack && showSelectionHeader && (
        <div className="rounded-xl border border-slate-200 bg-white p-4 text-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="text-sm font-semibold text-slate-900">
                Check Stack Compatibility
              </h3>
              <p className="text-xs text-slate-600">
                Verify your chosen technologies work well together and separate AI advice from approved decisions.
              </p>
            </div>

            <Button
              type="button"
              variant="primary"
              size="sm"
              isLoading={isValidating}
              loadingText="Checking Compatibility..."
              onClick={() =>
                void onValidateStack(activeSelections, activeGateway)
              }
            >
              Validate Selected Stack
            </Button>
          </div>

          {validationError && (
            <p
              role="alert"
              className="mt-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
            >
              {validationError}
            </p>
          )}

          {validationResult && (
            <div className="mt-3.5 space-y-2.5 rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-semibold text-slate-900">
                  Stack Compatibility Summary
                </span>
                {validationResult.compatible ? (
                  <Badge variant="confirmed" label="Stack Compatible" />
                ) : (
                  <Badge variant="missing" label="Compatibility Issues" />
                )}
              </div>

              <p className="text-slate-700">{validationResult.boundaryNotice}</p>

              <p className="text-slate-600">
                Approved by user:{' '}
                <strong className="text-slate-900">
                  {validationResult.userApprovedTechnicalDecisions.length}
                </strong>{' '}
                • Proposals pending approval:{' '}
                <strong className="text-slate-900">
                  {validationResult.unapprovedTechProposals.length}
                </strong>
              </p>

              {validationResult.compatibilityIssues.length > 0 && (
                <ul className="space-y-2 pt-1">
                  {validationResult.compatibilityIssues.map((issue, idx) => (
                    <li
                      key={`${issue.code}-${idx}`}
                      className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-amber-900"
                    >
                      <span className="font-semibold">
                        [{issue.severity}] {issue.explanation}
                      </span>
                      <span className="mt-0.5 block text-amber-800">
                        Suggested fix: {issue.suggestedResolution}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
