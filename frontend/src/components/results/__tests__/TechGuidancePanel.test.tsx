import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { TechGuidanceResponse } from '../../../api/types';
import { TechGuidancePanel } from '../TechGuidancePanel';

const BASE_GUIDANCE: TechGuidanceResponse = {
  advisoryDisclaimer:
    'Advisory only: client requirements and scope remain separate.',
  architectureOverview:
    'Modular React frontend backed by a stateless Spring Boot REST API and Postgres.',
  recommendations: [
    {
      category: 'FRONTEND',
      recommendedChoice: 'React + TypeScript + Tailwind',
      rationale: 'Clean component reuse and fast UI iteration.',
      alternatives: [
        {
          name: 'Vue 3 + TypeScript',
          whenToChoose: 'Choose if the developer prefers Vue templates.',
        },
      ],
      avoidedTechnologies: ['Micro-frontends'],
      groundedBriefReferences: ['REQ-1'],
    },
    {
      category: 'BACKEND',
      recommendedChoice: 'Spring Boot (Java 21)',
      rationale: 'Type-safe REST APIs with built-in input validation.',
      alternatives: [
        {
          name: 'Express (Node.js)',
          whenToChoose: 'Choose if sharing TypeScript across frontend and backend.',
        },
      ],
      avoidedTechnologies: ['Kubernetes microservices'],
      groundedBriefReferences: ['REQ-1'],
    },
    {
      category: 'DATABASE',
      recommendedChoice: 'PostgreSQL',
      rationale: 'Reliable relational storage for structured records.',
      alternatives: [
        {
          name: 'SQLite',
          whenToChoose: 'Choose for ultra-light single-node prototypes.',
        },
      ],
      avoidedTechnologies: ['Distributed NoSQL'],
      groundedBriefReferences: ['REQ-1'],
    },
    {
      category: 'SECURITY',
      recommendedChoice: 'Spring Security + Session Cookies',
      rationale: 'Built-in CSRF protection and role checks.',
      alternatives: [
        {
          name: 'Auth0 Managed Auth',
          whenToChoose: 'Choose to outsource user directory management.',
        },
      ],
      avoidedTechnologies: ['Custom password cryptography'],
      groundedBriefReferences: ['REQ-1'],
    },
    {
      category: 'TESTING',
      recommendedChoice: 'JUnit 5 + Vitest',
      rationale: 'Fast automated checks across backend and UI.',
      alternatives: [
        {
          name: 'Playwright E2E',
          whenToChoose: 'Add later for full browser regression flows.',
        },
      ],
      avoidedTechnologies: ['Heavy custom test grids'],
      groundedBriefReferences: ['REQ-1'],
    },
    {
      category: 'DEPLOYMENT',
      recommendedChoice: 'Docker + Render',
      rationale: 'Single-command HTTPS deployment inside free/low tiers.',
      alternatives: [
        {
          name: 'Railway',
          whenToChoose: 'Choose for one-click Postgres + web hosting.',
        },
      ],
      avoidedTechnologies: ['Multi-region EKS clusters'],
      groundedBriefReferences: ['REQ-1'],
    },
  ],
  unnecessaryTechnologiesAvoided: ['Micro-frontends', 'Kafka'],
  unresolvedBriefBlockers: [],
  technologyExplanations: [
    {
      id: 'EXP-FE',
      name: 'React',
      category: 'FRONTEND',
      whatItIs:
        'A UI library paired with typed JavaScript and utility CSS classes.',
      whyRecommended:
        'Helps beginners build reusable screens with catch-early type safety.',
      projectSpecificUse:
        'Renders the customer storefront catalog and checkout views.',
      advantages: [
        'Large ecosystem of beginner guides and UI components',
        'Catches form and API mismatches before deployment',
      ],
      limitations: ['Requires a build step such as Vite'],
      beginnerExplanation:
        'React lets you split each page into small reusable Lego blocks called components.',
    },
    {
      id: 'EXP-TS',
      name: 'TypeScript',
      category: 'FRONTEND',
      whatItIs: 'JavaScript with type labels that catch mismatched data early.',
      whyRecommended: 'Prevents typo and shape mismatches before launch.',
      projectSpecificUse: 'Validates cart and order payloads in browser components.',
      advantages: ['Editor autocomplete and early bug catching'],
      limitations: ['Adds explicit type annotations compared to plain JS'],
      beginnerExplanation:
        'TypeScript acts like a spellchecker for data moving between screens and APIs.',
    },
    {
      id: 'EXP-BE',
      name: 'Spring Boot (Java 21)',
      category: 'BACKEND',
      whatItIs: 'A structured Java web framework for building REST APIs.',
      whyRecommended: 'Includes strong validation and security defaults.',
      projectSpecificUse: 'Handles checkout requests and order validation.',
      advantages: ['Clear controller/service separation'],
      limitations: ['Slightly heavier startup memory than small scripts'],
      beginnerExplanation:
        'Spring Boot listens for browser requests and safely checks data before saving it.',
    },
  ],
  paymentGuidance: {
    applicable: false,
    applicabilityReason: 'No payment flows detected in the client request.',
    advisoryNote: 'Payment gateways omitted for non-payment projects.',
    options: [],
    comparisonSummary: [],
  },
};

const PAYMENT_RELEVANT_GUIDANCE: TechGuidanceResponse = {
  ...BASE_GUIDANCE,
  paymentGuidance: {
    applicable: true,
    applicabilityReason:
      'Client request includes online checkout and subscription billing.',
    advisoryNote:
      'Verify official gateway pricing and regional availability before launch.',
    comparisonSummary: [
      'Compare India UPI support against global card coverage.',
    ],
    options: [
      {
        id: 'PAY-RAZORPAY',
        name: 'Razorpay',
        overview: 'Payment gateway tailored for UPI, cards, and Indian merchants.',
        idealUseCases: ['Domestic INR stores', 'UPI & netbanking checkouts'],
        integrationComplexity: 'LOW',
        integrationSummary: 'Hosted checkout modal with signed webhook verification.',
        geographicConsiderations: 'Strong fit for India-registered businesses.',
        pricingAndAvailabilityNote:
          'Check official Razorpay pricing pages for current transaction fees.',
        officialDocsUrl: 'https://razorpay.com/docs/',
      },
      {
        id: 'PAY-STRIPE',
        name: 'Stripe',
        overview: 'Developer-focused global payments and subscription API.',
        idealUseCases: ['International card billing', 'SaaS subscriptions'],
        integrationComplexity: 'MEDIUM',
        integrationSummary: 'Stripe Checkout plus webhook event verification.',
        geographicConsiderations:
          'Broad international coverage; verify country onboarding rules.',
        pricingAndAvailabilityNote:
          'Check official Stripe pricing pages for regional fee tiers.',
        officialDocsUrl: 'https://docs.stripe.com/',
      },
    ],
  },
};

describe('TechGuidancePanel', () => {
  it('renders purpose, project-specific use, advantages, alternatives, Learn More sections, and selection controls without payment comparisons for non-payment projects', async () => {
    const user = userEvent.setup();
    const onSelectionChange = vi.fn();
    const onValidateStack = vi.fn();

    render(
      <TechGuidancePanel
        guidance={BASE_GUIDANCE}
        onSelectionChange={onSelectionChange}
        onValidateStack={onValidateStack}
      />,
    );

    expect(
      screen.getByText('Technology Guidance & Stack Selection'),
    ).toBeInTheDocument();
    expect(screen.getByText('0 / 6 Approved')).toBeInTheDocument();

    // Frontend card content: Purpose, Project-Specific Use, Advantages, Alternatives
    expect(
      screen.getByText(
        'A UI library paired with typed JavaScript and utility CSS classes.',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getAllByText(
        'Renders the customer storefront catalog and checkout views.',
      ).length,
    ).toBeGreaterThanOrEqual(2);
    expect(
      screen.getByText(
        'Large ecosystem of beginner guides and UI components',
      ),
    ).toBeInTheDocument();
    expect(screen.getByText('Vue 3 + TypeScript:')).toBeInTheDocument();
    expect(
      screen.getByText('Choose if the developer prefers Vue templates.'),
    ).toBeInTheDocument();

    // Payment gateway comparisons are NOT shown when applicable is false
    expect(
      screen.queryByText('Payment Gateway Comparisons'),
    ).not.toBeInTheDocument();
    expect(screen.queryByText('Razorpay')).not.toBeInTheDocument();

    // Both independent discrete tool explanations + trade-offs + alternatives render directly
    expect(screen.getByText('React')).toBeInTheDocument();
    expect(screen.getByText('TypeScript')).toBeInTheDocument();
    expect(
      screen.getByText(
        'React lets you split each page into small reusable Lego blocks called components.',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'TypeScript acts like a spellchecker for data moving between screens and APIs.',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getAllByText('Requires a build step such as Vite').length,
    ).toBeGreaterThanOrEqual(1);
    expect(
      screen.getByText('Validates cart and order payloads in browser components.'),
    ).toBeInTheDocument();

    // Recommended choices start explicitly unapproved (Pending Approval)
    expect(screen.getAllByText('Pending Approval')).toHaveLength(6);

    // Learn More toggles deeper why-recommended & avoided-bloat details
    const learnMoreBtn = screen.getByRole('button', {
      name: /Learn More about React \+ TypeScript \+ Tailwind \(Frontend\)/i,
    });
    expect(learnMoreBtn).toHaveAttribute('aria-expanded', 'false');
    expect(
      screen.queryByText(
        'Helps beginners build reusable screens with catch-early type safety.',
      ),
    ).not.toBeInTheDocument();

    await user.click(learnMoreBtn);
    expect(learnMoreBtn).toHaveAttribute('aria-expanded', 'true');
    expect(
      screen.getByText(
        'Helps beginners build reusable screens with catch-early type safety.',
      ),
    ).toBeInTheDocument();

    // Select an alternative, switch to custom, and approve choice
    await user.click(
      screen.getByRole('radio', { name: 'Use Alternative: Vue 3 + TypeScript' }),
    );
    expect(onSelectionChange).toHaveBeenLastCalledWith(
      expect.arrayContaining([
        expect.objectContaining({
          category: 'FRONTEND',
          selectionSource: 'ALTERNATIVE',
          technologyName: 'Vue 3 + TypeScript',
        }),
      ]),
    );

    const customRadios = screen.getAllByRole('radio', {
      name: 'Use Custom Technology',
    });
    await user.click(customRadios[0]);
    const customInput = screen.getByLabelText('Custom technology for Frontend');
    await user.clear(customInput);
    await user.type(customInput, 'SvelteKit');

    await user.click(
      screen.getByLabelText('Approve Frontend selection'),
    );
    expect(screen.getByText('1 / 6 Approved')).toBeInTheDocument();

    // Select Not Required for Database layer and verify explicit NOT_REQUIRED handling without silent approval
    await user.click(
      screen.getByRole('radio', { name: /Not Required \(omit database layer\)/i }),
    );
    expect(onSelectionChange).toHaveBeenLastCalledWith(
      expect.arrayContaining([
        expect.objectContaining({
          category: 'DATABASE',
          selectionSource: 'NOT_REQUIRED',
          technologyName: 'Not required for this project',
          userApproved: false,
        }),
      ]),
    );

    await user.click(
      screen.getByRole('button', { name: 'Validate Selected Stack' }),
    );
    expect(onValidateStack).toHaveBeenCalledWith(
      expect.arrayContaining([
        expect.objectContaining({
          category: 'FRONTEND',
          selectionSource: 'CUSTOM',
          technologyName: 'SvelteKit',
          userApproved: true,
        }),
        expect.objectContaining({
          category: 'DATABASE',
          selectionSource: 'NOT_REQUIRED',
          technologyName: 'Not required for this project',
          userApproved: false,
        }),
      ]),
      null,
    );
  });

  it('shows payment gateway comparisons and allows selecting a gateway when relevant to the project', async () => {
    const user = userEvent.setup();
    const onSelectPaymentGateway = vi.fn();

    render(
      <TechGuidancePanel
        guidance={PAYMENT_RELEVANT_GUIDANCE}
        onSelectPaymentGateway={onSelectPaymentGateway}
      />,
    );

    expect(
      screen.getByText('Payment Gateway Comparisons'),
    ).toBeInTheDocument();
    expect(screen.getByText('Payment-Relevant Project')).toBeInTheDocument();
    expect(screen.getByText('Razorpay')).toBeInTheDocument();
    expect(screen.getByText('Stripe')).toBeInTheDocument();
    expect(screen.getByText('Low Integration Effort')).toBeInTheDocument();
    expect(screen.getByText('Medium Integration Effort')).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: 'Official Docs' })).toHaveLength(
      2,
    );

    await user.click(screen.getByRole('button', { name: 'Select Razorpay' }));
    expect(onSelectPaymentGateway).toHaveBeenCalledWith('Razorpay');
    expect(
      screen.getByRole('button', { name: 'Selected Gateway' }),
    ).toBeInTheDocument();
  });

  it('blocks unsafe javascript: URLs in payment gateway officialDocsUrl links', () => {
    const unsafeGatewayGuidance: TechGuidanceResponse = {
      ...PAYMENT_RELEVANT_GUIDANCE,
      paymentGuidance: {
        ...PAYMENT_RELEVANT_GUIDANCE.paymentGuidance!,
        options: [
          {
            ...PAYMENT_RELEVANT_GUIDANCE.paymentGuidance!.options[0],
            officialDocsUrl: 'javascript:alert(1)',
          },
        ],
      },
    };

    render(<TechGuidancePanel guidance={unsafeGatewayGuidance} />);

    expect(
      screen.queryByRole('link', { name: 'Official Docs' }),
    ).not.toBeInTheDocument();
    expect(screen.getByText('Docs URL unavailable')).toBeInTheDocument();
  });
});
