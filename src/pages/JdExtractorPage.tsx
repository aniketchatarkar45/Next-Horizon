import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { FileSearch, Save, Trash2 } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { ConfirmDialog, EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { ApiError, apiRequest } from '../services/api';
import type { JdExtractionResult, JdSavedAnalysis } from '../types/api';

function parseMatchedNames(json: string): Array<{ skillName: string; matchedTerms?: string[] }> {
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function JdExtractorPage() {
  const { notify } = useToast();
  const [jobTitle, setJobTitle] = useState('');
  const [companyName, setCompanyName] = useState('');
  const [rawText, setRawText] = useState('');
  const [extracting, setExtracting] = useState(false);
  const [saving, setSaving] = useState(false);
  const [result, setResult] = useState<JdExtractionResult | null>(null);
  const [formError, setFormError] = useState<string | null>(null);

  const [saved, setSaved] = useState<JdSavedAnalysis[]>([]);
  const [loadingSaved, setLoadingSaved] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<JdSavedAnalysis | null>(null);

  const loadSaved = useCallback(async () => {
    setLoadingSaved(true);
    setLoadError(null);
    try {
      const data = await apiRequest<JdSavedAnalysis[]>('/jd');
      setSaved(data || []);
    } catch (err) {
      setLoadError(err instanceof ApiError ? err.message : 'Unable to load saved analyses.');
    } finally {
      setLoadingSaved(false);
    }
  }, []);

  useEffect(() => {
    void loadSaved();
  }, [loadSaved]);

  const handleExtract = async (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    if (rawText.trim().length < 20) {
      setFormError('Paste at least 20 characters of job description text.');
      return;
    }
    setExtracting(true);
    try {
      const data = await apiRequest<JdExtractionResult>('/jd/extract', {
        method: 'POST',
        body: { rawText },
      });
      setResult(data);
      notify(`Matched ${data.matchedSkills.length} dictionary skills.`, 'success');
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Extraction failed.';
      setFormError(msg);
      notify(msg, 'error');
    } finally {
      setExtracting(false);
    }
  };

  const handleSave = async () => {
    setFormError(null);
    if (!jobTitle.trim() || rawText.trim().length < 20) {
      setFormError('Provide a job title and at least 20 characters of job description text before saving.');
      return;
    }
    setSaving(true);
    try {
      const data = await apiRequest<{ analysisId: number; result: JdExtractionResult }>('/jd/save', {
        method: 'POST',
        body: { jobTitle: jobTitle.trim(), companyName: companyName.trim(), rawText },
      });
      setResult(data.result);
      notify('Job description analysis saved to your history.', 'success');
      await loadSaved();
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Unable to save analysis.';
      setFormError(msg);
      notify(msg, 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await apiRequest(`/jd/${deleteTarget.analysisId}`, { method: 'DELETE' });
      notify('Saved analysis deleted.', 'info');
      setDeleteTarget(null);
      await loadSaved();
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to delete analysis.', 'error');
    }
  };

  return (
    <WorkspaceLayout
      title="Job Description Skill Extractor"
      breadcrumb="Career Planning / Module 12"
    >
      <div className="row g-4">
        <div className="col-lg-7">
          <div className="nh-surface p-4">
            <div className="d-flex flex-wrap align-items-baseline justify-content-between gap-2 mb-3">
              <div>
                <h2 className="h5 nh-serif mb-1">Paste Job Description</h2>
                <p className="text-muted small mb-0">
                  Method: deterministic rule-based keyword &amp; alias dictionary matching against Oracle master skills. No AI or LLM inference is used.
                </p>
              </div>
              <StatusLabel value="RULE BASED" />
            </div>

            {formError && (
              <div className="alert alert-danger py-2 small" role="alert">{formError}</div>
            )}

            <form onSubmit={handleExtract}>
              <div className="row g-3 mb-3">
                <div className="col-md-7">
                  <label htmlFor="jdTitle" className="form-label small fw-semibold">Job Title (required to save)</label>
                  <input
                    id="jdTitle"
                    className="form-control"
                    placeholder="e.g., Java Full Stack Developer"
                    value={jobTitle}
                    onChange={(e) => setJobTitle(e.target.value)}
                  />
                </div>
                <div className="col-md-5">
                  <label htmlFor="jdCompany" className="form-label small fw-semibold">Company (optional)</label>
                  <input
                    id="jdCompany"
                    className="form-control"
                    placeholder="e.g., Acme Systems"
                    value={companyName}
                    onChange={(e) => setCompanyName(e.target.value)}
                  />
                </div>
              </div>

              <div className="mb-3">
                <label htmlFor="jdRawText" className="form-label small fw-semibold">Job Description Text</label>
                <textarea
                  id="jdRawText"
                  className="form-control"
                  rows={8}
                  placeholder="Paste requirements, responsibilities, and preferred technical stack..."
                  value={rawText}
                  onChange={(e) => setRawText(e.target.value)}
                />
                <div className="form-text">{rawText.trim().length} characters entered (minimum 20).</div>
              </div>

              <div className="d-flex flex-wrap gap-2">
                <button type="submit" className="btn btn-primary d-inline-flex align-items-center gap-2" disabled={extracting}>
                  <FileSearch size={16} />
                  {extracting ? 'Matching Dictionary...' : 'Extract Skills'}
                </button>
                <button
                  type="button"
                  className="btn btn-outline-dark d-inline-flex align-items-center gap-2"
                  onClick={handleSave}
                  disabled={saving}
                >
                  <Save size={16} />
                  {saving ? 'Saving...' : 'Extract & Save to History'}
                </button>
              </div>
            </form>
          </div>
        </div>

        <div className="col-lg-5">
          <div className="nh-surface p-4 h-100">
            <h2 className="h5 nh-serif mb-1">Extraction Output</h2>
            <p className="text-muted small mb-3">
              Matched canonical skills from <code className="small">NH_SKILL_ALIASES</code> and unrecognized capitalized/technical tokens.
            </p>

            {!result ? (
              <div className="py-5 text-center text-muted small">
                Run keyword extraction on a job description to inspect matched skills and unrecognized tokens.
              </div>
            ) : (
              <div>
                <div className="d-flex justify-content-between align-items-center nh-hairline-b pb-2 mb-3">
                  <span className="small text-muted">Dictionary Engine</span>
                  <span className="nh-num small fw-semibold">{result.method || 'RULE_BASED_DICTIONARY'}</span>
                </div>

                <h3 className="h6 fw-semibold mb-2">
                  Matched Skills (<span className="nh-num">{result.matchedSkills.length}</span>)
                </h3>
                {result.matchedSkills.length === 0 ? (
                  <p className="small text-muted mb-3">No canonical master skills matched the pasted text.</p>
                ) : (
                  <div className="table-responsive mb-4">
                    <table className="table nh-table table-sm mb-0">
                      <thead>
                        <tr>
                          <th>Skill</th>
                          <th>Category</th>
                          <th>Matched Terms</th>
                        </tr>
                      </thead>
                      <tbody>
                        {result.matchedSkills.map((m) => (
                          <tr key={m.skillId}>
                            <td className="fw-semibold">{m.skillName}</td>
                            <td className="text-muted small">{m.categoryName}</td>
                            <td className="small nh-mono">{m.matchedTerms.join(', ')}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                <h3 className="h6 fw-semibold mb-2">
                  Unrecognized Technical Keywords (<span className="nh-num">{result.unrecognizedKeywords.length}</span>)
                </h3>
                {result.unrecognizedKeywords.length === 0 ? (
                  <p className="small text-muted mb-0">No unrecognized technical tokens flagged.</p>
                ) : (
                  <p className="small nh-mono text-muted mb-0" style={{ lineHeight: 1.7 }}>
                    {result.unrecognizedKeywords.join(' · ')}
                  </p>
                )}
              </div>
            )}
          </div>
        </div>
      </div>

      <div className="mt-4">
        <h2 className="h5 nh-serif mb-3">Saved Analyses</h2>
        {loadError && <ErrorBanner message={loadError} onRetry={() => void loadSaved()} />}
        {!loadError && loadingSaved && <LoadingState rows={3} label="Loading saved job descriptions..." />}
        {!loadError && !loadingSaved && saved.length === 0 && (
          <EmptyState
            title="No saved analyses yet"
            description="Extract and save a job description to compare required skills over time."
          />
        )}
        {!loadError && !loadingSaved && saved.length > 0 && (
          <div className="nh-surface p-0 overflow-hidden">
            <div className="table-responsive">
              <table className="table nh-table mb-0">
                <thead>
                  <tr>
                    <th>Job Title</th>
                    <th>Company</th>
                    <th className="text-end">Matches</th>
                    <th>Matched Skills</th>
                    <th>Saved On</th>
                    <th className="text-end">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {saved.map((item) => {
                    const matched = parseMatchedNames(item.matchedSkillsJson);
                    return (
                      <tr key={item.analysisId}>
                        <td className="fw-semibold">{item.jobTitle}</td>
                        <td className="text-muted">{item.companyName || '—'}</td>
                        <td className="text-end nh-num">{item.matchCount}</td>
                        <td className="small text-muted">
                          {matched.length > 0 ? matched.slice(0, 6).map((m) => m.skillName).join(', ') : 'None'}
                          {matched.length > 6 ? ` (+${matched.length - 6} more)` : ''}
                        </td>
                        <td className="small text-muted nh-num">
                          {item.createdAt ? new Date(item.createdAt).toLocaleDateString() : '—'}
                        </td>
                        <td className="text-end">
                          <button
                            type="button"
                            className="btn btn-sm btn-ghost text-danger d-inline-flex align-items-center gap-1"
                            onClick={() => setDeleteTarget(item)}
                          >
                            <Trash2 size={14} /> Delete
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete saved analysis?"
        message={`Remove "${deleteTarget?.jobTitle ?? ''}" from your saved job description history?`}
        confirmLabel="Delete"
        onConfirm={() => void handleDelete()}
        onCancel={() => setDeleteTarget(null)}
      />
    </WorkspaceLayout>
  );
}
