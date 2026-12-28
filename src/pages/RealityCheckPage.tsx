import { useEffect, useState } from 'react';
import { Bar } from 'react-chartjs-2';
import { WorkspaceLayout } from '../components/AppShell';
import { ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { apiRequest } from '../services/api';
import type { JobRole, RealityCheckRow } from '../types/api';
import { EDITORIAL_CHART_COLORS } from '../utils/charts';

export function RealityCheckPage() {
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [roleId, setRoleId] = useState('');
  const [rows, setRows] = useState<RealityCheckRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async (rid = roleId) => {
    setLoading(true); setError(null);
    try {
      const [rList, data] = await Promise.all([
        apiRequest<JobRole[]>('/roles'),
        apiRequest<RealityCheckRow[]>(`/analysis/reality-check${rid ? `?roleId=${rid}` : ''}`),
      ]);
      setRoles(rList);
      setRows(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load skill reality check.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(roleId); }, [roleId]);

  const activeRows = rows.filter((r) => r.claimedLevel !== null || r.assessedLevel !== null || r.verified);
  const chartData = activeRows.length > 0 ? {
    labels: activeRows.map((r) => r.skillName),
    datasets: [
      { label: 'Self-Claimed', data: activeRows.map((r) => r.claimedLevel ?? 0), backgroundColor: EDITORIAL_CHART_COLORS.beige },
      { label: 'Assessed (MCQ)', data: activeRows.map((r) => r.assessedLevel ?? 0), backgroundColor: EDITORIAL_CHART_COLORS.info },
      { label: 'Verified (Approved)', data: activeRows.map((r) => r.verified ? (r.assessedLevel ?? 3) : 0), backgroundColor: EDITORIAL_CHART_COLORS.success },
    ],
  } : null;

  return (
    <WorkspaceLayout title="Skill Reality Check" breadcrumb="Module 11 · Claimed vs. Assessed vs. Verified">
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-3 align-items-end justify-content-between">
        <div>
          <label className="form-label small mb-1" htmlFor="rc-role">Filter by job role</label>
          <select id="rc-role" className="form-select form-select-sm" value={roleId} onChange={(e) => setRoleId(e.target.value)}>
            <option value="">All 26 skills</option>
            {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
          </select>
        </div>
        <span className="small text-muted">Self-declared claims never count as verified proof.</span>
      </div>

      {loading && <LoadingState rows={6} />}
      {!loading && error && <ErrorBanner message={error} onRetry={() => load()} />}
      {!loading && !error && (
        <>
          {chartData && (
            <div className="nh-surface p-4 mb-4">
              <h2 className="h5 mb-3">Three-State Comparison</h2>
              <div style={{ height: 280 }}>
                <Bar data={chartData} options={{ responsive: true, maintainAspectRatio: false, scales: { y: { beginAtZero: true, max: 5, grid: { color: EDITORIAL_CHART_COLORS.grid } } } }} />
              </div>
            </div>
          )}

          <div className="nh-surface p-0 overflow-hidden">
            <div className="table-responsive">
              <table className="table align-middle">
                <thead>
                  <tr><th>Skill</th><th>Category</th><th className="text-end">Self-Claimed</th><th className="text-end">Assessed</th><th>Verified Evidence</th><th>Alignment</th></tr>
                </thead>
                <tbody>
                  {rows.map((r) => (
                    <tr key={r.skillId}>
                      <td className="fw-medium">{r.skillName}</td>
                      <td className="small text-muted">{r.categoryName}</td>
                      <td className="text-end nh-num">{r.claimedLevel ?? '—'}</td>
                      <td className="text-end nh-num">{r.assessedLevel ?? '—'}</td>
                      <td>{r.verified ? <span className="nh-status nh-status-success">APPROVED</span> : <span className="nh-status nh-status-muted">Not Verified</span>}</td>
                      <td><StatusLabel value={r.alignment} /></td>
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
