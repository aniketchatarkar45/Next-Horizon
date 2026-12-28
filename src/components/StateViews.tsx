import type { ReactNode } from 'react';

export function LoadingState({ rows = 4, label = 'Loading records...' }: { rows?: number; label?: string }) {
  return (
    <div className="nh-surface p-4" role="status" aria-label={label}>
      <div className="small text-muted mb-3">{label}</div>
      <div className="d-flex flex-column gap-2">
        {Array.from({ length: rows }).map((_, i) => (
          <div key={i} className="nh-skeleton" style={{ height: i === 0 ? 22 : 34, width: i === 0 ? '42%' : '100%' }} />
        ))}
      </div>
    </div>
  );
}

export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <div className="nh-surface p-5 text-center">
      <h5 className="nh-serif mb-2">{title}</h5>
      <p className="text-muted mx-auto mb-3 nh-measure" style={{ fontSize: '0.92rem' }}>
        {description}
      </p>
      {action}
    </div>
  );
}

export function ErrorBanner({
  message,
  onRetry,
}: {
  message: string;
  onRetry?: () => void;
}) {
  return (
    <div className="nh-surface p-4 d-flex flex-column flex-md-row align-items-md-center justify-content-between gap-3" role="alert" style={{ borderColor: '#D6A4A4', backgroundColor: '#FDF6F6' }}>
      <div>
        <div className="nh-status nh-status-danger mb-1">Request Unavailable</div>
        <div style={{ fontSize: '0.9rem', color: 'var(--nh-ink)' }}>{message}</div>
      </div>
      {onRetry && (
        <button type="button" className="btn btn-outline-dark btn-sm" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}

export function StatusLabel({ value }: { value: string }) {
  const norm = value.toUpperCase();
  let cls = 'nh-status-muted';
  if (['APPROVED', 'COMPLETED', 'SELECTED', 'VERIFIED', 'MET', 'ACTIVE', 'SUBMITTED'].includes(norm)) cls = 'nh-status-success';
  else if (['PENDING', 'PARTIAL_GAP', 'IN_PROGRESS', 'MEDIUM', 'SHORTLISTED', 'OVERESTIMATED', 'UNASSESSED_CLAIM'].includes(norm)) cls = 'nh-status-warning';
  else if (['REJECTED', 'HIGH', 'CONFIRMED_ZERO', 'MISSING_UNASSESSED', 'WITHDRAWN', 'CRITICAL'].includes(norm)) cls = 'nh-status-danger';
  else if (['INTERVIEW', 'ASSESSED_ONLY', 'APPLIED', 'CORE', 'UNDERESTIMATED'].includes(norm)) cls = 'nh-status-info';

  return <span className={`nh-status ${cls}`}>{norm.replace(/_/g, ' ')}</span>;
}

export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel = 'Confirm',
  onConfirm,
  onCancel,
}: {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  if (!open) return null;
  return (
    <div className="modal d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(30,27,24,0.45)' }} role="dialog" aria-modal="true">
      <div className="modal-dialog modal-dialog-centered">
        <div className="modal-content nh-surface border-0 p-1">
          <div className="modal-header border-0 pb-1">
            <h5 className="modal-title nh-serif">{title}</h5>
            <button type="button" className="btn-close" aria-label="Close" onClick={onCancel} />
          </div>
          <div className="modal-body text-muted" style={{ fontSize: '0.92rem' }}>{message}</div>
          <div className="modal-footer border-0 pt-1">
            <button type="button" className="btn btn-outline-dark btn-sm" onClick={onCancel}>Cancel</button>
            <button type="button" className="btn btn-primary btn-sm" onClick={onConfirm}>{confirmLabel}</button>
          </div>
        </div>
      </div>
    </div>
  );
}
