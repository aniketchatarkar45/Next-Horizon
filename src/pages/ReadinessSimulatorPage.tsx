import { useCallback, useEffect, useState } from 'react';
import { Camera } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { ApiError, apiRequest } from '../services/api';
import type { AnalysisSummary, JobRole } from '../types/api';

export function ReadinessSimulatorPage() {
  const { notify } = useToast();
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [roleAId, setRoleAId] = useState<string>('');
  const [roleBId, setRoleBId] = useState<string>('');
  const [basis, setBasis] = useState<'ASSESSED' | 'VERIFIED'>('ASSESSED');

  const [analysisA, setAnalysisA] = useState<AnalysisSummary | null>(null);
  const [analysisB, setAnalysisB] = useState<AnalysisSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadRoles = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiRequest<JobRole[]>('/roles');
      setRoles(data || []);
      if (data && data.length > 0) {
        setRoleAId((prev) => prev || String(data[0].roleId));
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load job roles.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadRoles();
  }, [loadRoles]);

  const runSimulation = useCallback(async () => {
    if (!roleAId) return;
    setAnalyzing(true);
    setError(null);
    try {
      const primary = await apiRequest<AnalysisSummary>(`/analysis/readiness?roleId=${roleAId}&basis=${basis}`);
      setAnalysisA(primary);

      if (roleBId && roleBId !== roleAId) {
        const secondary = await apiRequest<AnalysisSummary>(`/analysis/readiness?roleId=${roleBId}&basis=${basis}`);
        setAnalysisB(secondary);
      } else {
        setAnalysisB(null);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to compute readiness.');
    } finally {
      setAnalyzing(false);
    }
  }, [roleAId, roleBId, basis]);

  useEffect(() => {
    if (roleAId) {
      void runSimulation();
    }
  }, [roleAId, roleBId, basis, runSimulation]);

  const handleSaveSnapshot = async () => {
    if (!roleAId) return;
    setSaving(true);
    try {
      await apiRequest('/analysis/snapshots', {
        method: 'POST',
        body: { roleId: Number(roleAId), basis },
      });
      notify('Readiness snapshot saved to your progress history.', 'success');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to save snapshot.', 'error');
    } finally {
      setSaving(false);
    }
  };

  const renderSummaryCard = (label: string, summary: AnalysisSummary) => (
    <div className="nh-surface p-4 h-100">
      <div className="d-flex justify-content-between align-items-start gap-2 mb-3">
        <div>
          <div className="small text-muted">{label}</div>
          <h3 className="h5 nh-serif mb-0">{summary.roleName}</h3>
          <div className="small text-muted">Version v{summary.roleVersion} · Basis: {summary.basis}</div>
        </div>
        <StatusLabel value={summary.noActiveRequirements ? 'NO ACTIVE REQUIREMENTS' : summary.basis} />
      </div>

      {summary.noActiveRequirements ? (
        <div className="alert alert-light border small mb-0">
          {summary.message || 'No Active Requirements: all active skill weights equal zero.'}
        </div>
      ) : (
        <>
          <div className="row g-3 mb-3">
            <div className="col-6">
              <div className="p-3 rounded" style={{ backgroundColor: 'var(--nh-beige)' }}>
                <div className="small text-muted">Weighted Readiness</div>
                <div className="display-6 nh-serif nh-num">{summary.readinessPercent.toFixed(1)}%</div>
              </div>
            </div>
            <div className="col-6">
              <div className="p-3 rounded" style={{ backgroundColor: 'var(--nh-beige)' }}>
                <div className="small text-muted">Skill Coverage</div>
                <div className="display-6 nh-serif nh-num">{summary.coveragePercent.toFixed(1)}%</div>
              </div>
            </div>
          </div>

          <div className="row g-2 text-center nh-hairline-t pt-3">
            <div className="col-4">
              <div className="h5 nh-num mb-0" style={{ color: 'var(--nh-success)' }}>{summary.strongCount}</div>
              <div className="small text-muted">Strong / Met</div>
            </div>
            <div className="col-4">
              <div className="h5 nh-num mb-0" style={{ color: 'var(--nh-warning)' }}>{summary.weakCount}</div>
              <div className="small text-muted">Weak</div>
            </div>
            <div className="col-4">
              <div className="h5 nh-num mb-0" style={{ color: 'var(--nh-danger)' }}>{summary.missingCount}</div>
              <div className="small text-muted">Missing</div>
            </div>
          </div>
          <div className="small text-muted mt-3">
            Total Active Weight: <span className="nh-num fw-semibold">{summary.totalWeight.toFixed(2)}</span>
          </div>
        </>
      )}
    </div>
  );

  return (
    <WorkspaceLayout
      title="Career Readiness Simulator"
      breadcrumb="Career Planning / Module 13"
      actions={
        <button
          type="button"
          className="btn btn-primary btn-sm d-inline-flex align-items-center gap-1"
          disabled={!analysisA || analysisA.noActiveRequirements || saving}
          onClick={() => void handleSaveSnapshot()}
        >
          <Camera size={14} />
          {saving ? 'Saving...' : 'Save Snapshot'}
        </button>
      }
    >
      {error && <div className="mb-3"><ErrorBanner message={error} onRetry={() => void loadRoles()} /></div>}

      {loading ? (
        <LoadingState rows={4} label="Loading career tracks..." />
      ) : roles.length === 0 ? (
        <EmptyState title="No roles available" description="Job role benchmarks must be present in Oracle to run readiness simulations." />
      ) : (
        <>
          <div className="nh-surface p-4 mb-4">
            <div className="row g-3 align-items-end">
              <div className="col-md-4">
                <label htmlFor="simRoleA" className="form-label small fw-semibold">Primary Role</label>
                <select id="simRoleA" className="form-select" value={roleAId} onChange={(e) => setRoleAId(e.target.value)}>
                  {roles.map((r) => (
                    <option key={r.roleId} value={r.roleId}>{r.name} (v{r.currentVersion})</option>
                  ))}
                </select>
              </div>
              <div className="col-md-4">
                <label htmlFor="simRoleB" className="form-label small fw-semibold">Compare Against Role (optional)</label>
                <select id="simRoleB" className="form-select" value={roleBId} onChange={(e) => setRoleBId(e.target.value)}>
                  <option value="">No comparison</option>
                  {roles
                    .filter((r) => String(r.roleId) !== roleAId)
                    .map((r) => (
                      <option key={r.roleId} value={r.roleId}>{r.name} (v{r.currentVersion})</option>
                    ))}
                </select>
              </div>
              <div className="col-md-4">
                <label htmlFor="simBasis" className="form-label small fw-semibold">Scoring Basis</label>
                <select id="simBasis" className="form-select" value={basis} onChange={(e) => setBasis(e.target.value as 'ASSESSED' | 'VERIFIED')}>
                  <option value="ASSESSED">Assessed (MCQ scores only)</option>
                  <option value="VERIFIED">Verified (Assessed + Approved Evidence)</option>
                </select>
              </div>
            </div>
            <div className="small text-muted mt-3">
              Formula: weighted readiness = <span className="nh-mono">Σ(min(U, R) / R × W) / ΣW × 100</span> for active skills where <span className="nh-mono">R &gt; 0</span>. Self-claimed skills never count toward readiness.
            </div>
          </div>

          {analyzing ? (
            <LoadingState rows={4} label="Calculating weighted readiness..." />
          ) : (
            analysisA && (
              <>
                <div className="row g-4 mb-4">
                  <div className={analysisB ? 'col-lg-6' : 'col-12'}>
                    {renderSummaryCard('Primary Track', analysisA)}
                  </div>
                  {analysisB && (
                    <div className="col-lg-6">
                      {renderSummaryCard('Comparison Track', analysisB)}
                    </div>
                  )}
                </div>

                {!analysisA.noActiveRequirements && analysisA.items.length > 0 && (
                  <div className="nh-surface p-0 overflow-hidden">
                    <div className="p-3 nh-hairline-b">
                      <h3 className="h6 nh-serif mb-0">Skill Breakdown — {analysisA.roleName}</h3>
                    </div>
                    <div className="table-responsive">
                      <table className="table nh-table mb-0">
                        <thead>
                          <tr>
                            <th>Skill</th>
                            <th className="text-end">Required (R)</th>
                            <th className="text-end">Current (U)</th>
                            <th className="text-end">Gap</th>
                            <th className="text-end">Weight</th>
                            <th>Status</th>
                            <th>Verified</th>
                          </tr>
                        </thead>
                        <tbody>
                          {analysisA.items.map((item) => (
                            <tr key={item.skillId}>
                              <td className="fw-semibold">{item.skillName}</td>
                              <td className="text-end nh-num">{item.requiredLevel}</td>
                              <td className="text-end nh-num">{item.unassessed ? 'Unassessed' : item.userProficiency}</td>
                              <td className="text-end nh-num">{item.gap.toFixed(1)}</td>
                              <td className="text-end nh-num">{item.weight.toFixed(1)}</td>
                              <td><StatusLabel value={item.status} /></td>
                              <td><StatusLabel value={item.verified ? 'VERIFIED' : 'PENDING'} /></td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </div>
                )}
              </>
            )
          )}
        </>
      )}
    </WorkspaceLayout>
  );
}
