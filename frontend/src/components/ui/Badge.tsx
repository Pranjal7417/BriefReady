import type { HTMLAttributes, ReactNode } from 'react';

export type BadgeVariant =
  | 'confirmed'
  | 'unclear'
  | 'missing'
  | 'info'
  | 'neutral';

export interface BadgeProps extends HTMLAttributes<HTMLSpanElement> {
  variant?: BadgeVariant;
  label?: string;
  children?: ReactNode;
}

const DEFAULT_LABELS: Record<BadgeVariant, string> = {
  confirmed: 'Confirmed',
  unclear: 'Unclear',
  missing: 'Missing',
  info: 'Info',
  neutral: 'Status',
};

const VARIANT_CLASSES: Record<BadgeVariant, string> = {
  confirmed:
    'bg-emerald-50 text-emerald-800 border-emerald-200',
  unclear:
    'bg-amber-50 text-amber-800 border-amber-200',
  missing:
    'bg-red-50 text-red-800 border-red-200',
  info:
    'bg-blue-50 text-blue-800 border-blue-200',
  neutral:
    'bg-slate-100 text-slate-700 border-slate-200',
};

const INDICATOR_PREFIX: Record<BadgeVariant, string> = {
  confirmed: '✓',
  unclear: '?',
  missing: '!',
  info: '•',
  neutral: '•',
};

export function Badge({
  variant = 'neutral',
  label,
  children,
  className = '',
  ...props
}: BadgeProps) {
  const textContent = children ?? label ?? DEFAULT_LABELS[variant];

  return (
    <span
      className={[
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold tracking-wide',
        VARIANT_CLASSES[variant],
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...props}
    >
      <span aria-hidden="true" className="font-bold leading-none">
        {INDICATOR_PREFIX[variant]}
      </span>
      <span>{textContent}</span>
    </span>
  );
}
