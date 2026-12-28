import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Pencil, Plus, Trash2 } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { ConfirmDialog, EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { ApiError, apiRequest } from '../services/api';
import type { JobApplication, PagedResult } from '../types/api';

const STATUS_OPTIONS: Array<JobApplication['status']> = [
  'APPLIED',
  'SHORTLISTED',
  'INTERVIEW',
  'SELECTED',
  'REJECTED',
  'WITHDRAWN',
];

const EMPTY_FORM = {
  companyName: '',
  jobTitle: '',
  jobUrl: '',
  location: '',
  applicationDate: new Date().toISOString().slice(0, 10),
  interviewDate: '',
  status: 'APPLIED' as JobApplication['status'],
  salaryRange: '',
  notes: '',
};

export function ApplicationsPage() {
  const { notify } = useToast();
  const [paged, setPaged] = useState<PagedResult<JobApplication>>({ items: [], total: 0, page: 1, pageSize: 10 });
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});
  const [submitting, setSubmitting] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<JobApplication | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const params = new URLSearchParams({ page: String(page), pageSize: '10' });
    if (search.trim()) params.set('search', search.trim());
    if (statusFilter) params.set('status', statusFilter);
    try {
      const data = await apiRequest<PagedResult<JobApplication>>(`/applications?${params.toString()}`);
      setPaged(data);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load job applications.');
    } finally {
      setLoading(false);
    }
  }, [page, search, statusFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const openCreate = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setFormErrors({});
    setModalOpen(true);
  };

  const openEdit = (item: JobApplication) => {
    setEditingId(item.applicationId);
    setForm({
      companyName: item.companyName,
      jobTitle: item.jobTitle,
      jobUrl: item.jobUrl || '',
      location: item.location || '',
      applicationDate: item.applicationDate,
      interviewDate: item.interviewDate || '',
      status: item.status,
      salaryRange: item.salaryRange || '',
      notes: item.notes || '',
    });
    setFormErrors({});
    setModalOpen(true);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setFormErrors({});
    const localErrors: Record<string, string> = {};
    if (!form.companyName.trim()) localErrors.companyName = 'Company name is required.';
    if (!form.jobTitle.trim()) localErrors.jobTitle = 'Job title is required.';
    if (!form.applicationDate) localErrors.applicationDate = 'Application date is required.';
    if (form.interviewDate && form.interviewDate < form.applicationDate) {
      localErrors.interviewDate = 'Interview date cannot be before application date.';
    }
    if (Object.keys(localErrors).length > 0) {
      setFormErrors(localErrors);
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        ...form,
        interviewDate: form.interviewDate || null,
        jobUrl: form.jobUrl || null,
        location: form.location || null,
        salaryRange: form.salaryRange || null,
        notes: form.notes || null,
      };
      if (editingId) {
        await apiRequest(`/applications/${editingId}`, { method: 'PUT', body: payload });
        notify('Job application updated.', 'success');
      } else {
        await apiRequest('/applications', { method: 'POST', body: payload });
        notify('Job application recorded.', 'success');
      }
      setModalOpen(false);
      await load();
    } catch (err) {
      if (err instanceof ApiError && err.errors && typeof err.errors === 'object') {
        setFormErrors(err.errors);
      }
      notify(err instanceof ApiError ? err.message : 'Unable to save application.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await apiRequest(`/applications/${deleteTarget.applicationId}`, { method: 'DELETE' });
      notify('Application deleted.', 'info');
      setDeleteTarget(null);
      await load();
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to delete application.', 'error');
    }
  };

  const totalPages = Math.max(1, Math.ceil(paged.total / paged.pageSize));

  return (
    <WorkspaceLayout
      title="Job Applications Tracker"
      breadcrumb="Job Search / Module 15"
      actions={
        <button type="button" className="btn btn-primary btn-sm d-inline-flex align-items-center gap-1" onClick={openCreate}>
          <Plus size={15} /> Add Application
        </button>
      }
    >
      <div className="nh-surface p-3 mb-4">
        <div className="row g-2 align-items-center">
          <div className="col-md-5">
            <input
              type="search"
              className="form-control form-control-sm"
              placeholder="Search company or job title..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
            />
          </div>
          <div className="col-md-4">
            <select
              className="form-select form-select-sm"
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(1);
              }}
            >
              <option value="">All Statuses</option>
              {STATUS_OPTIONS.map((st) => (
                <option key={st} value={st}>{st}</option>
              ))}
            </select>
          </div>
          <div className="col-md-3 text-md-end small text-muted nh-num">
            {paged.total} application{paged.total === 1 ? '' : 's'}
          </div>
        </div>
      </div>

      {error && <ErrorBanner message={error} onRetry={() => void load()} />}
      {!error && loading && <LoadingState rows={5} label="Loading applications..." />}
      {!error && !loading && paged.items.length === 0 && (
        <EmptyState
          title="No job applications recorded"
          description="Track companies, application dates, interview schedules, and outcomes directly inside Oracle."
          action={<button type="button" className="btn btn-primary btn-sm" onClick={openCreate}>Add First Application</button>}
        />
      )}

      {!error && !loading && paged.items.length > 0 && (
        <div className="nh-surface p-0 overflow-hidden">
          <div className="table-responsive">
            <table className="table nh-table mb-0">
              <thead>
                <tr>
                  <th>Company</th>
                  <th>Role Title</th>
                  <th>Applied</th>
                  <th>Interview</th>
                  <th>Status</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {paged.items.map((item) => (
                  <tr key={item.applicationId}>
                    <td>
                      <div className="fw-semibold">{item.companyName}</div>
                      {item.location && <div className="small text-muted">{item.location}</div>}
                    </td>
                    <td>
                      <div>{item.jobTitle}</div>
                      {item.salaryRange && <div className="small text-muted nh-num">{item.salaryRange}</div>}
                    </td>
                    <td className="small nh-num">{item.applicationDate}</td>
                    <td className="small nh-num text-muted">{item.interviewDate || '—'}</td>
                    <td><StatusLabel value={item.status} /></td>
                    <td className="text-end">
                      <button type="button" className="btn btn-sm btn-ghost me-1" aria-label="Edit" onClick={() => openEdit(item)}>
                        <Pencil size={14} />
                      </button>
                      <button type="button" className="btn btn-sm btn-ghost text-danger" aria-label="Delete" onClick={() => setDeleteTarget(item)}>
                        <Trash2 size={14} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="d-flex justify-content-between align-items-center px-3 py-2 nh-hairline-t small">
            <span className="text-muted nh-num">Page {page} of {totalPages}</span>
            <div className="d-flex gap-2">
              <button type="button" className="btn btn-outline-dark btn-sm" disabled={page <= 1} onClick={() => setPage((p) => p - 1)}>Previous</button>
              <button type="button" className="btn btn-outline-dark btn-sm" disabled={page >= totalPages} onClick={() => setPage((p) => p + 1)}>Next</button>
            </div>
          </div>
        </div>
      )}

      {modalOpen && (
        <div className="modal d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(30,27,24,0.45)' }} role="dialog" aria-modal="true">
          <div className="modal-dialog modal-lg modal-dialog-centered">
            <div className="modal-content nh-surface border-0">
              <form onSubmit={handleSubmit}>
                <div className="modal-header nh-hairline-b">
                  <h5 className="modal-title nh-serif">{editingId ? 'Edit Job Application' : 'Add Job Application'}</h5>
                  <button type="button" className="btn-close" aria-label="Close" onClick={() => setModalOpen(false)} />
                </div>
                <div className="modal-body">
                  <div className="row g-3">
                    <div className="col-md-6">
                      <label className="form-label small fw-semibold">Company Name *</label>
                      <input className={`form-control ${formErrors.companyName ? 'is-invalid' : ''}`} value={form.companyName} onChange={(e) => setForm({ ...form, companyName: e.target.value })} />
                      {formErrors.companyName && <div className="invalid-feedback">{formErrors.companyName}</div>}
                    </div>
                    <div className="col-md-6">
                      <label className="form-label small fw-semibold">Job Title *</label>
                      <input className={`form-control ${formErrors.jobTitle ? 'is-invalid' : ''}`} value={form.jobTitle} onChange={(e) => setForm({ ...form, jobTitle: e.target.value })} />
                      {formErrors.jobTitle && <div className="invalid-feedback">{formErrors.jobTitle}</div>}
                    </div>
                    <div className="col-md-4">
                      <label className="form-label small fw-semibold">Application Date *</label>
                      <input type="date" className={`form-control ${formErrors.applicationDate ? 'is-invalid' : ''}`} value={form.applicationDate} onChange={(e) => setForm({ ...form, applicationDate: e.target.value })} />
                      {formErrors.applicationDate && <div className="invalid-feedback">{formErrors.applicationDate}</div>}
                    </div>
                    <div className="col-md-4">
                      <label className="form-label small fw-semibold">Interview Date</label>
                      <input type="date" className={`form-control ${formErrors.interviewDate ? 'is-invalid' : ''}`} value={form.interviewDate} onChange={(e) => setForm({ ...form, interviewDate: e.target.value })} />
                      {formErrors.interviewDate && <div className="invalid-feedback">{formErrors.interviewDate}</div>}
                    </div>
                    <div className="col-md-4">
                      <label className="form-label small fw-semibold">Status *</label>
                      <select className="form-select" value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value as JobApplication['status'] })}>
                        {STATUS_OPTIONS.map((st) => (
                          <option key={st} value={st}>{st}</option>
                        ))}
                      </select>
                    </div>
                    <div className="col-md-6">
                      <label className="form-label small fw-semibold">Location</label>
                      <input className="form-control" placeholder="Remote / Bengaluru / Hybrid" value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} />
                    </div>
                    <div className="col-md-6">
                      <label className="form-label small fw-semibold">Salary Range</label>
                      <input className="form-control" placeholder="Optional" value={form.salaryRange} onChange={(e) => setForm({ ...form, salaryRange: e.target.value })} />
                    </div>
                    <div className="col-12">
                      <label className="form-label small fw-semibold">Job Posting URL</label>
                      <input type="url" className={`form-control ${formErrors.jobUrl ? 'is-invalid' : ''}`} placeholder="https://..." value={form.jobUrl} onChange={(e) => setForm({ ...form, jobUrl: e.target.value })} />
                      {formErrors.jobUrl && <div className="invalid-feedback">{formErrors.jobUrl}</div>}
                    </div>
                    <div className="col-12">
                      <label className="form-label small fw-semibold">Notes</label>
                      <textarea className="form-control" rows={3} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
                    </div>
                  </div>
                </div>
                <div className="modal-footer nh-hairline-t">
                  <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => setModalOpen(false)}>Cancel</button>
                  <button type="submit" className="btn btn-primary btn-sm" disabled={submitting}>
                    {submitting ? 'Saving...' : editingId ? 'Save Changes' : 'Create Application'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete application?"
        message={`Permanently delete your application to ${deleteTarget?.companyName ?? ''} for ${deleteTarget?.jobTitle ?? ''}?`}
        confirmLabel="Delete"
        onConfirm={() => void handleDelete()}
        onCancel={() => setDeleteTarget(null)}
      />
    </WorkspaceLayout>
  );
}
