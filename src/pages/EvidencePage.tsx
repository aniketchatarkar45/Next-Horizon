import { useEffect, useState, type FormEvent } from 'react';
import { ExternalLink } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { ConfirmDialog, EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../services/api';
import type { Skill, SkillEvidence } from '../types/api';

export function EvidencePage() {
  const { notify } = useToast();
  const [skills, setSkills] = useState<Skill[]>([]);
  const [items, setItems] = useState<SkillEvidence[]>([]);
  const [form, setForm] = useState({ skillId: '', evidenceType: 'GITHUB_REPO', title: '', evidenceUrl: '', description: '' });
  const [deleteId, setDeleteId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const [sk, ev] = await Promise.all([apiRequest<Skill[]>('/skills'), apiRequest<SkillEvidence[]>('/evidence')]);
      setSkills(sk);
      setItems(ev);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load evidence records.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await apiRequest('/evidence', {
        method: 'POST',
        body: { ...form, skillId: Number(form.skillId) },
      });
      setForm({ skillId: '', evidenceType: 'GITHUB_REPO', title: '', evidenceUrl: '', description: '' });
      notify('Evidence submitted for administrator review.', 'success');
      void load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Submission failed.', 'error');
    } finally {
      setSaving(false);
    }
  };

  const confirmDelete = async () => {
    if (!deleteId) return;
    try {
      await apiRequest(`/evidence/${deleteId}`, { method: 'DELETE' });
      notify('Evidence removed.', 'info');
      setDeleteId(null);
      void load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Delete failed.', 'error');
      setDeleteId(null);
    }
  };

  return (
    <WorkspaceLayout title="Skill Evidence & Proof of Learning" breadcrumb="Module 10 · Verified Skills">
      <div className="nh-surface p-4 mb-4">
        <h2 className="h5 mb-3">Submit Proof of Learning</h2>
        <form onSubmit={submit} className="row g-3">
          <div className="col-md-4">
            <label className="form-label" htmlFor="ev-sk">Skill</label>
            <select id="ev-sk" className="form-select" value={form.skillId} onChange={(e) => setForm({ ...form, skillId: e.target.value })} required>
              <option value="">Choose skill...</option>
              {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
            </select>
          </div>
          <div className="col-md-4">
            <label className="form-label" htmlFor="ev-type">Evidence type</label>
            <select id="ev-type" className="form-select" value={form.evidenceType} onChange={(e) => setForm({ ...form, evidenceType: e.target.value })}>
              <option value="GITHUB_REPO">GitHub Repository</option>
              <option value="PROJECT">Project</option>
              <option value="CERTIFICATE">Certificate</option>
              <option value="PORTFOLIO">Portfolio URL</option>
              <option value="OTHER">Other Proof</option>
            </select>
          </div>
          <div className="col-md-4">
            <label className="form-label" htmlFor="ev-title">Title</label>
            <input id="ev-title" className="form-control" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
          </div>
          <div className="col-md-6">
            <label className="form-label" htmlFor="ev-url">Evidence URL (http/https)</label>
            <input id="ev-url" type="url" className="form-control" placeholder="https://github.com/..." value={form.evidenceUrl} onChange={(e) => setForm({ ...form, evidenceUrl: e.target.value })} required />
          </div>
          <div className="col-md-6">
            <label className="form-label" htmlFor="ev-desc">Description (min 10 chars)</label>
            <input id="ev-desc" className="form-control" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} required />
          </div>
          <div className="col-12 d-flex justify-content-between align-items-center">
            <span className="small text-muted">Only APPROVED evidence counts toward verified skill status.</span>
            <button type="submit" className="btn btn-primary btn-sm px-4" disabled={saving}>{saving ? 'Submitting...' : 'Submit Evidence'}</button>
          </div>
        </form>
      </div>

      {loading && <LoadingState rows={4} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && items.length === 0 && (
        <EmptyState title="No evidence submitted yet" description="Link GitHub repositories, deployed projects, or certificates above for administrator review." />
      )}
      {!loading && !error && items.length > 0 && (
        <div className="nh-surface p-0 overflow-hidden">
          <div className="table-responsive">
            <table className="table align-middle">
              <thead><tr><th>Title</th><th>Skill</th><th>Type</th><th>Status</th><th>Review Note</th><th className="text-end">Action</th></tr></thead>
              <tbody>
                {items.map((ev) => (
                  <tr key={ev.evidenceId}>
                    <td>
                      <div className="fw-medium">{ev.title}</div>
                      <a href={ev.evidenceUrl} target="_blank" rel="noreferrer" className="small text-decoration-none d-inline-flex align-items-center gap-1">View link <ExternalLink size={11} /></a>
                    </td>
                    <td>{ev.skillName}</td>
                    <td className="small text-muted">{ev.evidenceType.replace(/_/g, ' ')}</td>
                    <td><StatusLabel value={ev.status} /></td>
                    <td className="small text-muted">{ev.reviewNotes || '—'}</td>
                    <td className="text-end">
                      {ev.status !== 'APPROVED' && (
                        <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => setDeleteId(ev.evidenceId)}>Delete</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={deleteId !== null}
        title="Delete Evidence?"
        message="This will remove your unapproved evidence record permanently."
        confirmLabel="Delete"
        onConfirm={confirmDelete}
        onCancel={() => setDeleteId(null)}
      />
    </WorkspaceLayout>
  );
}
