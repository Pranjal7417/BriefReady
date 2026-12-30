import type { HTMLAttributes, ReactNode } from 'react';

export type CardTone = 'light' | 'navy';

export interface CardProps extends HTMLAttributes<HTMLElement> {
  title?: string;
  subtitle?: string;
  headerAction?: ReactNode;
  tone?: CardTone;
  children: ReactNode;
}

export function Card({
  title,
  subtitle,
  headerAction,
  className = '',
  children,
  ...props
}: CardProps) {
  return (
    <section
      className={[
        'rounded-xl border border-slate-200 bg-white p-4 text-slate-900 sm:p-5',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...props}
    >
      {(title || subtitle || headerAction) && (
        <div className="mb-3.5 flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-3">
          <div>
            {title && (
              <h2 className="text-base font-semibold tracking-tight text-slate-900">
                {title}
              </h2>
            )}
            {subtitle && (
              <p className="mt-0.5 text-xs leading-relaxed text-slate-600 sm:text-sm">
                {subtitle}
              </p>
            )}
          </div>
          {headerAction && <div className="shrink-0">{headerAction}</div>}
        </div>
      )}
      {children}
    </section>
  );
}
