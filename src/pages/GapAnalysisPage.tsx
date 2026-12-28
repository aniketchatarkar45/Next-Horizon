import { useEffect, useState } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { Bar } from 'react-chartjs-2';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { apiRequest } from '../services/api';
import type { AnalysisSummary, JobRole } from '../types/api';
import { EDITORIAL_CHART_COLORS } from '../utils/charts';

export function GapAnalysisPage() {
  const [searchParams] = useSearchParams();
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [roleId, setRoleId] = useState(searchParams.get('roleId') || '');
  const [basis, setBasis] = useState<'ASSESSED' | 'VERIFIED'>('ASSESSED');
  const [summary, setSummary] = useState<AnalysisSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiRequest<JobRole[]>('/roles')
      .then((list) => {
        setRoles(list);
        if (!roleId && list.length > 0) setRoleId(String(list[0].roleId));
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'Unable to load roles.'));
  }, []);

  const loadAnalysis = async (rid = roleId, b = basis) => {
    if (!rid) return;
    setLoading(true); setError(null);
    try {
      setSummary(await apiRequest<AnalysisSummary>(`/analysis/gap?roleId=${rid}&basis=${b}`));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Gap analysis failed.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (roleId) void loadAnalysis(roleId, basis);
  }, [roleId, basis]);

  const chartData = summary && summary.items.length > 0 ? {
    labels: summary.items.map((i) => i.skillName),
    datasets: [
      { label: 'Required Level', data: summary.items.map((i) => i.requiredLevel), backgroundColor: EDITORIAL_CHART_COLORS.beige },
      { label: basis === 'VERIFIED' ? 'Verified Level' : 'Assessed Level', data: summary.items.map((i) => i.userProficiency ?? 0), backgroundColor: EDITORIAL_CHART_COLORS.accent },
    ],
  } : null;

  return (
    <WorkspaceLayout
      title="Skill Gap & Smart Priority"
      breadcrumb="Modules 6 & 7 · G = max(0, R − U)"
      actions={<Link to="/roadmaps" className="btn btn-primary btn-sm">Generate Roadmap</Link>}
    >
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-3 align-items-end justify-content-between">
        <div>
          <label className="form-label small mb-1" htmlFor="ga-role">Target Job Role</label>
          <select id="ga-role" className="form-select form-select-sm" value={roleId} onChange={(e) => setRoleId(e.target.value)}>
            {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name} (v{r.currentVersion})</option>)}
          </select>
        </div>
        <div className="nh-segmented">
          <button type="button" className={basis === 'ASSESSED' ? 'active' : ''} onClick={() => setBasis('ASSESSED')}>Assessed Skills</button>
          <button type="button" className={basis === 'VERIFIED' ? 'active' : ''} onClick={() => setBasis('VERIFIED')}>Verified Evidence Only</button>
        </div>
      </div>

      {loading && <LoadingState rows={6} />}
      {!loading && error && <ErrorBanner message={error} onRetry={() => loadAnalysis()} />}
      {!loading && !error && summary?.noActiveRequirements && (
        <EmptyState title="No Active Requirements" description="This job role currently has zero active required skill weight (R = 0 or total weight = 0)." />
      )}
      {!loading && !error && summary && !summary.noActiveRequirements && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-6 col-md-3"><div className="nh-surface p-3"><div className="small text-muted">Readiness</div><div className="h4 mb-0 nh-num">{summary.readinessPercent}%</div></div></div>
            <div className="col-6 col-md-3"><div className="nh-surface p-3"><div className="small text-muted">Completed</div><div className="h4 mb-0 nh-num">{summary.completedCount}</div></div></div>
            <div className="col-6 col-md-3"><div className="nh-surface p-3"><div className="small text-muted">Partial / Zero</div><div className="h4 mb-0 nh-num">{summary.weakCount}</div></div></div>
            <div className="col-6 col-md-3"><div className="nh-surface p-3"><div className="small text-muted">Unassessed (Missing)</div><div className="h4 mb-0 nh-num">{summary.missingCount}</div></div></div>
          </div>

          {chartData && (
            <div className="nh-surface p-4 mb-4">
              <h2 className="h5 mb-3">Required vs. Current Proficiency</h2>
              <div style={{ height: 300 }}>
                <Bar data={chartData} options={{ responsive: true, maintainAspectRatio: false, scales: { y: { beginAtZero: true, max: 5, grid: { color: EDITORIAL_CHART_COLORS.grid } } } }} />
              </div>
            </div>
          )}

          <div className="nh-surface p-4">
            <h2 className="h5 mb-3">Priority-Ranked Skill Breakdown</h2>
            <div className="table-responsive">
              <table className="table align-middle">
                <thead>
                  <tr><th>Skill</th><th className="text-end">Req</th><th className="text-end">You</th><th className="text-end">Gap</th><th className="text-end">Priority</th><th>Status &amp; Rationale</th></tr>
                </thead>
                <tbody>
                  {summary.items.map((item) => (
                    <tr key={item.skillId}>
                      <td><div className="fw-medium">{item.skillName}</div><div className="small text-muted">{item.categoryName} · wt {item.weight}</div></td>
                      <td className="text-end nh-num">{item.requiredLevel}</td>
                      <td className="text-end nh-num">{item.unassessed ? '—' : item.userProficiency}</td>
                      <td className="text-end nh-num fw-semibold">{item.gap}</td>
                      <td className="text-end nh-num">{item.priorityScore.toFixed(1)}</td>
                      <td>
                        <div className="mb-1"><StatusLabel value={item.priorityLevel} /> · <StatusLabel value={item.status} /></div>
                        <div className="small text-muted">{item.rationale}</div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </WorkspaceLayout>
  );
}
