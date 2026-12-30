import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { Questionnaire } from '../../../api/types';
import { InteractiveQuestionnairePanel } from '../InteractiveQuestionnairePanel';

const SAMPLE_QUESTIONNAIRE: Questionnaire = {
  id: 'QNR-TEST-1',
  title: 'Project Clarification Questionnaire',
  questions: [
    {
      id: 'Q-1',
      question: 'Which authentication approach should be built for MVP?',
      reason: 'Determines login UI and security implementation scope.',
      priority: 'HIGH',
      dimension: 'scope',
      inputType: 'SINGLE_CHOICE',
      options: [
        {
          id: 'OPT-EMAIL',
          label: 'Email & Password Login',
          description: 'Standard email login with password reset.',
        },
        {
          id: 'OPT-SSO',
          label: 'Corporate SSO (SAML/OAuth)',
          description: 'Enterprise sign-in using existing identity providers.',
        },
      ],
      relatedRequirementIds: ['REQ-1'],
      allowCustomAnswer: true,
      allowNotSure: true,
      allowSkip: false,
      placeholder: 'Or describe custom auth method...',
      unit: null,
    },
    {
      id: 'Q-2',
      question: 'Which export formats are required for reports?',
      reason: 'Clarifies reporting deliverables.',
      priority: 'MEDIUM',
      dimension: 'deliverables',
      inputType: 'MULTIPLE_CHOICE',
      options: [
        {
          id: 'OPT-PDF',
          label: 'PDF Export',
          description: 'Printable formatted summary report.',
        },
        {
          id: 'OPT-CSV',
          label: 'CSV Spreadsheet',
          description: 'Raw tabular export for Excel analysis.',
        },
      ],
      relatedRequirementIds: ['REQ-2'],
      allowCustomAnswer: true,
      allowNotSure: true,
      allowSkip: true,
      placeholder: 'Optional additional format...',
      unit: null,
    },
    {
      id: 'Q-3',
      question: 'Describe any brand styling preferences or accessibility notes.',
      reason: 'Guides UI design tokens without guessing.',
      priority: 'LOW',
      dimension: 'design',
      inputType: 'TEXT',
      options: [],
      relatedRequirementIds: ['REQ-3'],
      allowCustomAnswer: false,
      allowNotSure: true,
      allowSkip: true,
      placeholder: 'Enter design notes...',
      unit: null,
    },
    {
      id: 'Q-4',
      question: 'What is the expected monthly active user volume?',
      reason: 'Establishes non-functional performance targets.',
      priority: 'MEDIUM',
      dimension: 'constraints',
      inputType: 'NUMBER',
      options: [],
      relatedRequirementIds: ['REQ-4'],
      allowCustomAnswer: true,
      allowNotSure: true,
      allowSkip: true,
      placeholder: 'e.g. 500',
      unit: 'users/month',
    },
    {
      id: 'Q-5',
      question: 'What is the target public launch date?',
      reason: 'Resolves project calendar deadline.',
      priority: 'HIGH',
      dimension: 'timeline',
      inputType: 'DATE',
      options: [],
      relatedRequirementIds: ['REQ-5'],
      allowCustomAnswer: true,
      allowNotSure: true,
      allowSkip: true,
      placeholder: null,
      unit: null,
    },
  ],
};

describe('InteractiveQuestionnairePanel', () => {
  it('supports radio buttons, checkboxes, custom text, numbers, dates, option explanations, priority badges, skip/back/next, progress, and answer verification', async () => {
    const user = userEvent.setup();
    const onVerifyAnswers = vi.fn().mockResolvedValue({
      valid: true,
      errors: [],
      originalClientConfirmed: [],
      userProvidedDecisions: [
        {
          questionId: 'Q-2',
          inputType: 'MULTIPLE_CHOICE',
          status: 'ANSWERED',
          provenance: 'USER_PROVIDED',
          resolvedSummary: 'PDF Export, CSV Spreadsheet',
          relatedRequirementIds: ['REQ-2'],
          requiresClientSignOff: true,
        },
        {
          questionId: 'Q-4',
          inputType: 'NUMBER',
          status: 'ANSWERED',
          provenance: 'USER_PROVIDED',
          resolvedSummary: '1200 users/month',
          relatedRequirementIds: ['REQ-4'],
          requiresClientSignOff: true,
        },
        {
          questionId: 'Q-5',
          inputType: 'DATE',
          status: 'ANSWERED',
          provenance: 'USER_PROVIDED',
          resolvedSummary: '2026-07-15',
          relatedRequirementIds: ['REQ-5'],
          requiresClientSignOff: true,
        },
      ],
      clientApprovedDecisions: [
        {
          questionId: 'Q-1',
          inputType: 'SINGLE_CHOICE',
          status: 'ANSWERED',
          provenance: 'CLIENT_APPROVED',
          resolvedSummary: 'Email & Password Login',
          relatedRequirementIds: ['REQ-1'],
          requiresClientSignOff: false,
        },
      ],
      aiRecommendations: [],
      unresolvedDecisions: [
        {
          questionId: 'Q-3',
          inputType: 'TEXT',
          status: 'SKIPPED',
          provenance: 'UNRESOLVED',
          resolvedSummary: 'Skipped — decision kept open for later.',
          relatedRequirementIds: ['REQ-3'],
          requiresClientSignOff: true,
        },
      ],
    });

    render(
      <InteractiveQuestionnairePanel
        questionnaire={SAMPLE_QUESTIONNAIRE}
        onVerifyAnswers={onVerifyAnswers}
      />,
    );

    // Initial progress & Q1 (SINGLE_CHOICE radio + option explanations + High Priority)
    const progressBar = screen.getByRole('progressbar', {
      name: 'Questionnaire progress',
    });
    expect(progressBar).toHaveAttribute('aria-valuenow', '1');
    expect(progressBar).toHaveAttribute('aria-valuemax', '6');
    expect(screen.getByText('Question 1 of 5')).toBeInTheDocument();
    expect(screen.getByText('High Priority')).toBeInTheDocument();
    expect(screen.getByText('0 / 5 Completed')).toBeInTheDocument();
    expect(
      screen.getByText('Standard email login with password reset.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Enterprise sign-in using existing identity providers.'),
    ).toBeInTheDocument();

    // Skip is hidden/not offered when allowSkip is false
    expect(
      screen.queryByRole('button', { name: 'Skip' }),
    ).not.toBeInTheDocument();

    // Next without selecting shows inline validation error
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getByRole('alert')).toHaveTextContent(
      /Select an option, enter an answer/i,
    );

    // Select radio button & advance
    await user.click(
      screen.getByRole('radio', { name: /Email & Password Login/i }),
    );
    expect(screen.getByText('1 / 5 Completed')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Next' }));

    // Q2 (MULTIPLE_CHOICE checkboxes + Medium Priority + option explanations)
    expect(screen.getByText('Question 2 of 5')).toBeInTheDocument();
    expect(screen.getByText('Medium Priority')).toBeInTheDocument();
    expect(
      screen.getByText('Printable formatted summary report.'),
    ).toBeInTheDocument();
    await user.click(screen.getByRole('checkbox', { name: /PDF Export/i }));
    await user.click(screen.getByRole('checkbox', { name: /CSV Spreadsheet/i }));
    await user.click(screen.getByRole('button', { name: 'Next' }));

    // Q3 (TEXT + Low Priority), test Previous then Skip
    expect(screen.getByText('Question 3 of 5')).toBeInTheDocument();
    expect(screen.getByText('Low Priority')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Previous' }));
    expect(screen.getByText('Question 2 of 5')).toBeInTheDocument();
    expect(
      screen.getByRole('checkbox', { name: /PDF Export/i }),
    ).toBeChecked();
    await user.click(screen.getByRole('button', { name: 'Next' }));

    await user.click(screen.getByRole('button', { name: 'Skip' }));

    // Q4 (NUMBER + unit label)
    expect(screen.getByText('Question 4 of 5')).toBeInTheDocument();
    expect(screen.getByText('users/month')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Numeric value'), '1200');
    await user.click(screen.getByRole('button', { name: 'Next' }));

    // Q5 (DATE input)
    expect(screen.getByText('Question 5 of 5')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Target date'), '2026-07-15');
    await user.click(screen.getByRole('button', { name: 'Review & Verify' }));

    // Verification Review screen
    expect(
      screen.getByRole('heading', { name: 'Review & Verify Answers' }),
    ).toBeInTheDocument();
    expect(screen.getByText('5 / 5 Completed')).toBeInTheDocument();
    expect(screen.getByText('4 Answered • 1 Skipped / Open')).toBeInTheDocument();

    // Mark Q1 explicitly client-approved
    const clientApprovedCheckboxes = screen.getAllByLabelText(
      'Confirmed directly by client',
    );
    await user.click(clientApprovedCheckboxes[0]);

    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));

    await waitFor(() => {
      expect(onVerifyAnswers).toHaveBeenCalledTimes(1);
    });

    const submitted = onVerifyAnswers.mock.calls[0][0];
    expect(submitted.questionnaireId).toBe('QNR-TEST-1');
    expect(submitted.answers).toEqual([
      expect.objectContaining({
        questionId: 'Q-1',
        inputType: 'SINGLE_CHOICE',
        status: 'ANSWERED',
        selectedOptionIds: ['OPT-EMAIL'],
        respondentRole: 'CLIENT',
        clientApproved: true,
      }),
      expect.objectContaining({
        questionId: 'Q-2',
        inputType: 'MULTIPLE_CHOICE',
        status: 'ANSWERED',
        selectedOptionIds: ['OPT-PDF', 'OPT-CSV'],
        respondentRole: 'DEVELOPER',
        clientApproved: false,
      }),
      expect.objectContaining({
        questionId: 'Q-3',
        inputType: 'TEXT',
        status: 'SKIPPED',
        selectedOptionIds: [],
        textValue: null,
        clientApproved: false,
      }),
      expect.objectContaining({
        questionId: 'Q-4',
        inputType: 'NUMBER',
        status: 'ANSWERED',
        numberValue: 1200,
      }),
      expect.objectContaining({
        questionId: 'Q-5',
        inputType: 'DATE',
        status: 'ANSWERED',
        dateValue: '2026-07-15',
      }),
    ]);

    expect(screen.getByText('Answers Verified')).toBeInTheDocument();
    expect(screen.getByText('Client Approved: 1')).toBeInTheDocument();
    expect(screen.getByText('User Provided: 3')).toBeInTheDocument();
    expect(screen.getByText('Open / Skipped: 1')).toBeInTheDocument();
  });

  it('supports custom text answers, Edit Answer from verification review, and reports missing answers locally', async () => {
    const user = userEvent.setup();
    render(<InteractiveQuestionnairePanel questionnaire={SAMPLE_QUESTIONNAIRE} />);

    // Jump straight to Q3 (TEXT), type custom text, then click Verify Answers early
    await user.click(
      screen.getByRole('button', {
        name: /Jump to question 3: Describe any brand styling/i,
      }),
    );
    await user.type(
      screen.getByLabelText('Your text answer'),
      'Keep navy and white contrast',
    );
    await user.click(screen.getByRole('button', { name: 'Review' }));
    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));

    expect(screen.getByText('Needs Attention')).toBeInTheDocument();
    expect(screen.getAllByText(/has not been answered/i).length).toBeGreaterThanOrEqual(1);

    // Edit Answer jumps back to Q1 and accepts a custom text override on SINGLE_CHOICE
    await user.click(
      screen.getByRole('button', { name: 'Edit answer for question 1' }),
    );
    await user.type(
      screen.getByLabelText('Or provide a custom answer'),
      'Magic link email sign-in',
    );
    await user.click(screen.getByRole('button', { name: 'Review' }));
    expect(screen.getByText('Custom: Magic link email sign-in')).toBeInTheDocument();
  });

  it('triggers follow-up generation from selected answers and handles Not Sure status', async () => {
    const user = userEvent.setup();
    const onGenerateFollowUps = vi.fn();

    render(
      <InteractiveQuestionnairePanel
        questionnaire={SAMPLE_QUESTIONNAIRE}
        onGenerateFollowUps={onGenerateFollowUps}
        followUpRound={1}
      />,
    );

    expect(
      screen.getByText(/Follow-up questions updated from your selected answers/i),
    ).toBeInTheDocument();
    expect(screen.getByText('Single Choice MCQ')).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Generate Follow-Ups' }),
    ).toBeDisabled();

    // Mark Q1 Not Sure, then answer Q2 and trigger Generate Follow-Ups
    await user.click(screen.getByRole('button', { name: 'Not Sure' }));
    expect(screen.getByText('Question 2 of 5')).toBeInTheDocument();
    await user.click(screen.getByRole('checkbox', { name: /PDF Export/i }));

    await user.click(
      screen.getByRole('button', { name: 'Generate Follow-Ups' }),
    );
    expect(onGenerateFollowUps).toHaveBeenCalledTimes(1);
    expect(onGenerateFollowUps.mock.calls[0][0]).toEqual([
      expect.objectContaining({
        questionId: 'Q-1',
        status: 'NOT_SURE',
      }),
      expect.objectContaining({
        questionId: 'Q-2',
        status: 'ANSWERED',
        selectedOptionIds: ['OPT-PDF'],
      }),
    ]);
  });

  it('renders payment gateway comparison guide with Razorpay, Cashfree, Stripe, PayPal, alternatives, docs links, custom provider, and undecided support', async () => {
    const user = userEvent.setup();
    const paymentQuestionnaire: Questionnaire = {
      id: 'QNR-PAY-1',
      title: 'E-commerce Discovery Questionnaire',
      questions: [
        {
          id: 'Q-PAY-1',
          question: 'Which payment gateway or checkout provider should we support?',
          reason: 'Triggered for online store checkout.',
          priority: 'HIGH',
          dimension: 'scope',
          inputType: 'MULTIPLE_CHOICE',
          options: [
            {
              id: 'OPT-RAZORPAY',
              label: 'Razorpay (India / INR / UPI)',
              description: 'Hosted checkout and UPI.',
            },
            {
              id: 'OPT-CASHFREE',
              label: 'Cashfree Payments (India / Payouts)',
              description: 'UPI and marketplace payouts.',
            },
            {
              id: 'OPT-STRIPE',
              label: 'Stripe (Global Cards & Subscriptions)',
              description: 'Global cards and subscriptions.',
            },
            {
              id: 'OPT-PAYPAL',
              label: 'PayPal (Global Digital Wallet)',
              description: 'Global PayPal wallet button.',
            },
            {
              id: 'OPT-PADDLE',
              label: 'Paddle (Merchant-of-Record Alternative)',
              description: 'Handles global SaaS VAT.',
            },
          ],
          relatedRequirementIds: ['CTX-PAYMENT-METHODS'],
          allowCustomAnswer: true,
          allowNotSure: true,
          allowSkip: true,
          placeholder: 'Or enter custom provider (e.g. Adyen, Braintree)...',
          unit: null,
          paymentGuidance: {
            applicable: true,
            applicabilityReason:
              'Payment guidance shown because this project handles online checkout.',
            advisoryNote:
              'Never invent live fee percentages or availability; check official docs.',
            comparisonSummary: [
              'Razorpay and Cashfree lead for India UPI; Stripe and PayPal cover global checkout.',
            ],
            options: [
              {
                id: 'PG-RAZORPAY',
                name: 'Razorpay',
                overview: 'Indian payment gateway supporting UPI and cards.',
                idealUseCases: ['Indian D2C stores', 'UPI checkouts'],
                integrationComplexity: 'LOW',
                integrationSummary: 'Hosted checkout + signed webhook.',
                geographicConsiderations:
                  'Primarily India INR merchants; international currency requires KYC approval.',
                pricingAndAvailabilityNote:
                  'Refer to official Razorpay docs for live pricing and eligibility.',
                officialDocsUrl: 'https://razorpay.com/docs/',
              },
              {
                id: 'PG-CASHFREE',
                name: 'Cashfree Payments',
                overview: 'Indian payment and marketplace payout gateway.',
                idealUseCases: ['Indian marketplaces', 'UPI collections'],
                integrationComplexity: 'LOW',
                integrationSummary: 'Drop-in checkout + order verification.',
                geographicConsiderations:
                  'Domestic Indian focus; verify cross-border entity support in docs.',
                pricingAndAvailabilityNote:
                  'Refer to official Cashfree docs for live pricing and eligibility.',
                officialDocsUrl: 'https://www.cashfree.com/docs/',
              },
              {
                id: 'PG-STRIPE',
                name: 'Stripe',
                overview: 'Global cards, wallets, and subscriptions API.',
                idealUseCases: ['Global multi-currency stores', 'SaaS billing'],
                integrationComplexity: 'MEDIUM',
                integrationSummary: 'Stripe Checkout + webhook reconciliation.',
                geographicConsiderations:
                  'Broad global coverage subject to country onboarding rules.',
                pricingAndAvailabilityNote:
                  'Refer to official Stripe docs for live pricing and country availability.',
                officialDocsUrl: 'https://docs.stripe.com/',
              },
              {
                id: 'PG-PAYPAL',
                name: 'PayPal',
                overview: 'Cross-border digital wallet and card checkout.',
                idealUseCases: ['Global wallet checkout buyers'],
                integrationComplexity: 'MEDIUM',
                integrationSummary: 'Orders v2 REST API + JS Checkout SDK.',
                geographicConsiderations:
                  'Global consumer wallet support; domestic INR rules vary.',
                pricingAndAvailabilityNote:
                  'Refer to official PayPal docs for current fees.',
                officialDocsUrl: 'https://developer.paypal.com/docs/',
              },
              {
                id: 'PG-PADDLE',
                name: 'Paddle (Merchant of Record Alternative)',
                overview: 'Merchant-of-Record SaaS tax and subscription billing.',
                idealUseCases: ['Global digital software & VAT handling'],
                integrationComplexity: 'LOW',
                integrationSummary: 'Paddle.js overlay + subscription webhooks.',
                geographicConsiderations:
                  'Global SaaS digital sales; prohibited-product rules apply.',
                pricingAndAvailabilityNote:
                  'Refer to official Paddle docs for fees and supported regions.',
                officialDocsUrl: 'javascript:alert(1)',
              },
            ],
          },
        },
      ],
    };

    const onVerifyAnswers = vi.fn().mockResolvedValue({
      valid: true,
      errors: [],
      originalClientConfirmed: [],
      userProvidedDecisions: [],
      clientApprovedDecisions: [],
      aiRecommendations: [],
      unresolvedDecisions: [
        {
          questionId: 'Q-PAY-1',
          inputType: 'MULTIPLE_CHOICE',
          status: 'NOT_SURE',
          provenance: 'UNRESOLVED',
          resolvedSummary: 'Marked Not Sure — requires client follow-up.',
          relatedRequirementIds: ['CTX-PAYMENT-METHODS'],
          requiresClientSignOff: true,
        },
      ],
    });

    render(
      <InteractiveQuestionnairePanel
        questionnaire={paymentQuestionnaire}
        onVerifyAnswers={onVerifyAnswers}
      />,
    );

    expect(
      screen.getByLabelText('Payment gateway decision comparison'),
    ).toBeInTheDocument();
    expect(screen.getByText('Payment Gateway Guide (Advisory)')).toBeInTheDocument();
    expect(screen.getByText('Verify Docs for Live Pricing')).toBeInTheDocument();
    expect(screen.getByText('Razorpay')).toBeInTheDocument();
    expect(screen.getByText('Cashfree Payments')).toBeInTheDocument();
    expect(screen.getByText('Stripe')).toBeInTheDocument();
    expect(screen.getByText('PayPal')).toBeInTheDocument();
    expect(
      screen.getByText('Paddle (Merchant of Record Alternative)'),
    ).toBeInTheDocument();
    expect(screen.getAllByText('Low Complexity')).toHaveLength(3);
    expect(screen.getAllByText('Medium Complexity')).toHaveLength(2);
    expect(
      screen.getByRole('link', { name: 'Razorpay Official Docs' }),
    ).toHaveAttribute('href', 'https://razorpay.com/docs/');
    expect(
      screen.getByRole('link', { name: 'Cashfree Payments Official Docs' }),
    ).toHaveAttribute('href', 'https://www.cashfree.com/docs/');
    expect(
      screen.getByRole('link', { name: 'Stripe Official Docs' }),
    ).toHaveAttribute('href', 'https://docs.stripe.com/');
    expect(
      screen.getByRole('link', { name: 'PayPal Official Docs' }),
    ).toHaveAttribute('href', 'https://developer.paypal.com/docs/');
    // Unsafe javascript: URL in alternative option must be neutralized
    expect(screen.getByText('Docs URL unavailable')).toBeInTheDocument();

    // Choose directly from guide + enter custom provider option
    await user.click(screen.getByRole('button', { name: 'Choose Razorpay' }));
    expect(
      screen.getByRole('checkbox', { name: /Razorpay \(India \/ INR \/ UPI\)/i }),
    ).toBeChecked();

    await user.type(
      screen.getByPlaceholderText('Or enter custom provider (e.g. Adyen, Braintree)...'),
      'Adyen',
    );
    expect(
      screen.getByPlaceholderText('Or enter custom provider (e.g. Adyen, Braintree)...'),
    ).toHaveValue('Adyen');

    // Undecided option ('Not Sure') moves cleanly to review & keeps decision unresolved
    expect(
      screen.getByText(/Undecided\? Pick Not Sure or add a custom provider/i),
    ).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Not Sure' }));
    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));

    await waitFor(() => {
      expect(onVerifyAnswers).toHaveBeenCalledWith(
        expect.objectContaining({
          questionnaireId: 'QNR-PAY-1',
          answers: [
            expect.objectContaining({
              questionId: 'Q-PAY-1',
              status: 'NOT_SURE',
            }),
          ],
        }),
      );
    });
  });
});
