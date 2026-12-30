import { useState, type FormEvent } from 'react';
import { BriefResultsView } from './components/results';
import { Badge, Button, Card, Textarea } from './components/ui';
import { useBackendHealth } from './hooks/useBackendHealth';
import { useBriefAnalysis } from './hooks/useBriefAnalysis';

const SAMPLE_CLIENT_REQUEST =
  'We need a B2B client portal web app with role-based login, PDF invoice export, and an admin analytics dashboard. Launch is targeted for June 15, though Phase 1 must wait until October 1 after legal review. Exact user roles and third-party CRM sync scope are still open, and hosting ownership needs confirmation.';

export function App() {
  const health = useBackendHealth();
  const analysis = useBriefAnalysis();
  const [draftRequest, setDraftRequest] = useState('');

  const handleAnalyzeSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void analysis.analyze(draftRequest);
  };

  const handleLoadSample = () => {
    setDraftRequest(SAMPLE_CLIENT_REQUEST);
    if (analysis.status === 'error') {
      analysis.reset();
    }
  };

  const handleClear = () => {
    setDraftRequest('');
    analysis.reset();
  };

  const aiMode = health.data?.aiMode;
  const aiModeBadge =
    health.status === 'connected' && aiMode === 'DEMO' ? (
      <Badge
        variant="unclear"
        label="Demo Mode"
        title="Running with deterministic sample analyzer"
      />
    ) : health.status === 'connected' && aiMode === 'LIVE' ? (
      <Badge
        variant="confirmed"
        label="Live AI"
        title="Connected to live Gemini AI analysis"
      />
    ) : health.status === 'connected' && aiMode === 'LIVE_UNCONFIGURED' ? (
      <Badge
        variant="unclear"
        label="Live AI (Key Required)"
        title="Live AI provider active; Gemini API key not yet configured"
      />
    ) : null;

  const headerStatusIndicator =
    health.status === 'connected' ? (
      <div role="status" className="flex items-center gap-2">
        <Badge variant="confirmed" label="Service Online" />
        <button
          type="button"
          onClick={health.retry}
          aria-label="Refresh service status"
          className="rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
        >
          Refresh
        </button>
      </div>
    ) : health.status === 'error' ? (
      <div role="status" className="flex items-center gap-2">
        <Badge variant="missing" label="Service Offline" />
        <button
          type="button"
          onClick={health.retry}
          className="rounded-lg border border-red-200 bg-red-50 px-2.5 py-1 text-xs font-semibold text-red-700 transition-colors hover:bg-red-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-600"
        >
          Retry Connection
        </button>
      </div>
    ) : (
      <div role="status" aria-live="polite">
        <Badge variant="info" label="Checking Status..." />
      </div>
    );

  const isAnalyzing = analysis.status === 'loading';
  const hasResults = analysis.status === 'success' && Boolean(analysis.data);

  return (
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-2.5">
            <div
              aria-hidden="true"
              className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-600 text-xs font-semibold tracking-tight text-white"
            >
              BR
            </div>
            <div>
              <h1 className="text-base font-semibold tracking-tight text-slate-900">
                BriefReady
              </h1>
              <p className="text-xs text-slate-600">
                Turn raw client messages into a clear, verified project plan
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {aiModeBadge}
            {headerStatusIndicator}
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-5 sm:px-6">
        {health.status === 'error' && (
          <div
            role="alert"
            className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-2.5 text-xs text-red-800"
          >
            <span>
              Service temporarily unreachable
              {health.error ? `: ${health.error}` : '.'}
            </span>
            <Button variant="outline" size="sm" onClick={health.retry}>
              Retry Connection
            </Button>
          </div>
        )}

        <Card
          title="Client Request Workspace"
          subtitle="Paste your client's email, chat message, or project notes below to review what is clear, what needs questions, and what to build."
          headerAction={
            <Button
              variant="outline"
              size="sm"
              onClick={handleLoadSample}
              disabled={isAnalyzing}
            >
              Load Sample Request
            </Button>
          }
        >
          <form onSubmit={handleAnalyzeSubmit} className="space-y-3.5">
            <Textarea
              label="Client Request Input"
              placeholder="Paste raw client request text here (minimum 10 characters)..."
              rows={hasResults ? 4 : 6}
              value={draftRequest}
              onChange={(e) => setDraftRequest(e.target.value)}
              disabled={isAnalyzing}
              showCount
              maxLength={20000}
              helperText="Every extracted detail is checked word-for-word against your original text. Unclear or missing decisions are flagged automatically."
            />

            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2">
                <Button
                  type="submit"
                  variant="primary"
                  isLoading={isAnalyzing}
                  loadingText="Analyzing Request..."
                  disabled={draftRequest.trim().length === 0}
                >
                  Analyze Client Request
                </Button>
                <Button
                  variant="outline"
                  onClick={handleClear}
                  disabled={
                    isAnalyzing ||
                    (draftRequest.length === 0 && analysis.status === 'idle')
                  }
                >
                  Clear Input
                </Button>
              </div>

              <div className="flex flex-wrap items-center gap-1.5">
                <Badge variant="confirmed" label="Confirmed" />
                <Badge variant="unclear" label="Unclear" />
                <Badge variant="missing" label="Missing" />
              </div>
            </div>
          </form>

          {!hasResults && !isAnalyzing && analysis.status !== 'error' && (
            <div className="mt-4 grid grid-cols-1 gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-600 sm:grid-cols-3">
              <div>
                <p className="font-semibold text-slate-900">1. Paste & Check</p>
                <p className="mt-0.5">
                  Separate verified scope from unclear wording and missing decisions.
                </p>
              </div>
              <div>
                <p className="font-semibold text-slate-900">2. Answer & Clarify</p>
                <p className="mt-0.5">
                  Review client questions, deliverables, and readiness scores step by step.
                </p>
              </div>
              <div>
                <p className="font-semibold text-slate-900">3. Export & Build</p>
                <p className="mt-0.5">
                  Copy your final brief, tech stack choices, and coding prompts.
                </p>
              </div>
            </div>
          )}

          {isAnalyzing && (
            <div
              role="status"
              aria-live="polite"
              className="mt-4 flex items-center gap-2.5 rounded-lg border border-blue-200 bg-blue-50 p-3 text-sm text-blue-900"
            >
              <span
                aria-hidden="true"
                className="h-4 w-4 shrink-0 animate-spin rounded-full border-2 border-blue-600 border-t-transparent"
              />
              <span>Analyzing client request and verifying source evidence...</span>
            </div>
          )}

          {analysis.status === 'error' && analysis.error && (
            <div
              role="alert"
              className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-900"
            >
              <div>
                <p className="font-semibold">Analysis failed</p>
                <p className="mt-0.5 text-xs text-red-800">{analysis.error}</p>
              </div>
              <Button
                variant="outline"
                size="sm"
                onClick={() => void analysis.analyze(draftRequest)}
              >
                Retry Analysis
              </Button>
            </div>
          )}
        </Card>

        {analysis.status === 'success' && analysis.data && (
          <BriefResultsView
            key={analysis.runId}
            analysis={analysis.data}
            onResetAnalysis={analysis.reset}
          />
        )}
      </main>

      <footer className="border-t border-slate-200 bg-white py-3 text-center text-xs text-slate-500">
        BriefReady • Evidence-Grounded Project Brief Workspace
      </footer>
    </div>
  );
}

export default App;
