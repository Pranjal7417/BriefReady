import { useState, type FormEvent } from 'react';
import type { Deliverable, EvidenceItem } from '../../api/types';
import { Badge, Button, Card } from '../ui';
import { InlineSourceViewer } from './InlineSourceViewer';

export interface DeliverablesChecklistPanelProps {
  deliverables: Deliverable[];
  originalRequest?: string;
  evidence?: EvidenceItem[];
  onToggleDeliverable: (id: string) => void;
  onUpdateDeliverable: (id: string, description: string) => void;
  onAddDeliverable: (description: string) => void;
  onRemoveDeliverable: (id: string) => void;
  onCopyChecklist: () => void;
  checklistCopyState: 'idle' | 'copied' | 'error';
}

export function DeliverablesChecklistPanel({
  deliverables,
  originalRequest,
  evidence = [],
  onToggleDeliverable,
  onUpdateDeliverable,
  onAddDeliverable,
  onRemoveDeliverable,
  onCopyChecklist,
  checklistCopyState,
}: DeliverablesChecklistPanelProps) {
  const [newDeliverable, setNewDeliverable] = useState('');
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingText, setEditingText] = useState('');

  const confirmedCount = deliverables.filter((d) => d.confirmed).length;

  const handleAddSubmit = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = newDeliverable.trim();
    if (!trimmed) {
      return;
    }
    onAddDeliverable(trimmed);
    setNewDeliverable('');
  };

  const startEdit = (item: Deliverable) => {
    setEditingId(item.id);
    setEditingText(item.description);
  };

  const saveEdit = (id: string) => {
    const trimmed = editingText.trim();
    if (trimmed) {
      onUpdateDeliverable(id, trimmed);
    }
    setEditingId(null);
    setEditingText('');
  };

  return (
    <Card
      title="Deliverables Checklist"
      subtitle="Toggle confirmation, edit items, or add custom deliverables."
      headerAction={
        <div className="flex flex-wrap items-center gap-2">
          <Badge
            variant={confirmedCount > 0 ? 'confirmed' : 'unclear'}
            label={`${confirmedCount} / ${deliverables.length} Confirmed`}
          />
          <Button variant="secondary" size="sm" onClick={onCopyChecklist}>
            {checklistCopyState === 'copied'
              ? 'Copied Checklist'
              : checklistCopyState === 'error'
                ? 'Copy Failed'
                : 'Copy Checklist'}
          </Button>
        </div>
      }
    >
      {deliverables.length === 0 ? (
        <p className="rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-xs text-slate-600">
          No deliverables extracted yet. Add one below if needed.
        </p>
      ) : (
        <ul className="space-y-3">
          {deliverables.map((item) => {
            const isEditing = editingId === item.id;
            return (
              <li
                key={item.id}
                className={[
                  'rounded-lg border p-3',
                  item.userAdded
                    ? 'border-blue-200 bg-blue-50/40'
                    : 'border-slate-200 bg-slate-50/70',
                ].join(' ')}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-900">
                      <input
                        type="checkbox"
                        checked={item.confirmed}
                        aria-label={`Confirm deliverable: ${item.description}`}
                        onChange={() => onToggleDeliverable(item.id)}
                        className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
                      />
                      <span className="sr-only">Confirmed</span>
                    </label>
                    {item.confirmed ? (
                      <Badge
                        variant="confirmed"
                        label="Confirmed Deliverable"
                      />
                    ) : (
                      <Badge variant="unclear" label="To Be Confirmed" />
                    )}
                    {item.userAdded && (
                      <Badge variant="neutral" label="User Added" />
                    )}
                  </div>

                  <div className="flex items-center gap-1.5">
                    <span className="font-mono text-[11px] text-slate-500">
                      {item.id}
                    </span>
                    {!isEditing && (
                      <Button
                        variant="ghost"
                        size="sm"
                        aria-label={`Edit deliverable ${item.id}`}
                        onClick={() => startEdit(item)}
                      >
                        Edit
                      </Button>
                    )}
                    <Button
                      variant="ghost"
                      size="sm"
                      aria-label={`Remove deliverable ${item.id}`}
                      onClick={() => onRemoveDeliverable(item.id)}
                    >
                      Remove
                    </Button>
                  </div>
                </div>

                {isEditing ? (
                  <div className="mt-2 flex items-center gap-2">
                    <input
                      type="text"
                      aria-label={`Edit description for ${item.id}`}
                      value={editingText}
                      onChange={(e) => setEditingText(e.target.value)}
                      className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                    />
                    <Button
                      variant="primary"
                      size="sm"
                      onClick={() => saveEdit(item.id)}
                    >
                      Save
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => setEditingId(null)}
                    >
                      Cancel
                    </Button>
                  </div>
                ) : (
                  <p className="mt-2 text-sm font-medium text-slate-900">
                    {item.description}
                  </p>
                )}

                {item.source && (
                  <InlineSourceViewer
                    quote={item.source}
                    originalRequest={originalRequest}
                    evidenceItems={evidence}
                    itemLabel={item.description}
                  />
                )}
              </li>
            );
          })}
        </ul>
      )}

      <form
        onSubmit={handleAddSubmit}
        className="mt-4 flex flex-wrap items-center gap-2 border-t border-slate-200 pt-3.5"
      >
        <input
          type="text"
          aria-label="New deliverable description"
          placeholder="Add custom deliverable..."
          value={newDeliverable}
          onChange={(e) => setNewDeliverable(e.target.value)}
          className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
        />
        <Button
          type="submit"
          variant="outline"
          size="sm"
          disabled={newDeliverable.trim().length === 0}
        >
          Add Deliverable
        </Button>
      </form>
    </Card>
  );
}
