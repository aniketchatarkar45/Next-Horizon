import { useCallback, useEffect, useState } from 'react';
import { Bar, Line } from 'react-chartjs-2';
import { Link } from 'react-router-dom';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState } from '../components/StateViews';
import { ApiError, apiRequest } from '../services/api';
import type { ApplicationInsights, AssessmentHistoryItem, ReadinessSnapshot, Roadmap } from '../types/api';
import { EDITORIAL_CHART_COLORS } from '../utils/charts';

interface ProgressPayload {
  snapshots: ReadinessSnapshot[];
  attempts: AssessmentHistoryItem[];
  roadmaps: Roadmap[];
  applications: ApplicationInsights;
}

export function ProgressAnalyticsPage() {
  const [data, setData] = useState<ProgressPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const payload = await apiRequest<ProgressPayload>('/analysis/progress');
      setData(payload);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load progress analytics.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const submittedAttempts = (data?.attempts || []).filter((a) => a.status === 'SUBMITTED');
  const snapshots = data?.snapshots || [];
  const roadmaps = data?.roadmaps || [];
  const avgRoadmap = roadmaps.length === 0 ? 0 : roadmaps.reduce((s, r) => s + r.progressPercent, 0) / roadmaps.length;

  return (
    <WorkspaceLayout title="Historical Progress Analytics" breadcrumb="Job Search / Module 17">
      {error && <ErrorBanner message={error} onRetry={() => void load()} />}
      {!error && loading && <LoadingState rows={5} label="Loading longitudinal progress records..." />}

      {!error && !loading && data && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Readiness Snapshots</div>
                <div className="display-6 nh-serif nh-num">{snapshots.length}</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Submitted Assessments</div>
                <div className="display-6 nh-serif nh-num">{submittedAttempts.length}</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Avg Roadmap Progress</div>
                <div className="display-6 nh-serif nh-num">{avgRoadmap.toFixed(0)}%</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Applications Tracked</div>
                <div className="display-6 nh-serif nh-num">{data.applications.total}</div>
              </div>
            </div>
          </div>

          <div className="row g-4 mb-4">
            <div className="col-lg-6">
              <div className="nh-surface p-4 h-100">
                <div className="d-flex justify-content-between align-items-baseline mb-3">
                  <h2 className="h5 nh-serif mb-0">Readiness Trend Over Time</h2>
                  <Link to="/readiness" className="small">Save Snapshot</Link>
                </div>
                {snapshots.length === 0 ? (
                  <EmptyState
                    title="No snapshots saved yet"
                    description="Save readiness snapshots from the Readiness Simulator to track real score changes across time."
                  />
                ) : (
                  <div style={{ height: 260 }}>
                    <Line
                      data={{
                        labels: snapshots.map((s) => `${new Date(s.capturedAt).toLocaleDateString()} · ${s.roleName}`),
                        datasets: [
                          {
                            label: 'Readiness %',
                            data: snapshots.map((s) => s.readinessPercent),
                            borderColor: EDITORIAL_CHART_COLORS.accent,
                            backgroundColor: EDITORIAL_CHART_COLORS.accentSoft,
                            fill: true,
                            tension: 0.25,
                          },
                          {
                            label: 'Coverage %',
                            data: snapshots.map((s) => s.coveragePercent),
                            borderColor: EDITORIAL_CHART_COLORS.ink,
                            fill: false,
                            tension: 0.25,
                          },
                        ],
                      }}
                      options={{
                        responsive: true,
                        maintainAspectRatio: false,
                        scales: {
                          y: { min: 0, max: 100, grid: { color: EDITORIAL_CHART_COLORS.grid } },
                          x: { grid: { display: false } },
                        },
                      }}
                    />
                  </div>
                )}
              </div>
            </div>

            <div className="col-lg-6">
              <div className="nh-surface p-4 h-100">
                <div className="d-flex justify-content-between align-items-baseline mb-3">
                  <h2 className="h5 nh-serif mb-0">Assessment Performance History</h2>
                  <Link to="/assessments" className="small">Take Assessment</Link>
                </div>
                {submittedAttempts.length === 0 ? (
                  <EmptyState
                    title="No submitted assessments yet"
                    description="Complete an MCQ assessment to populate real score history."
                  />
                ) : (
                  <div style={{ height: 260 }}>
                    <Bar
                      data={{
                        labels: submittedAttempts.slice().reverse().map((a) => a.title),
                        datasets: [
                          {
                            label: 'Score %',
                            data: submittedAttempts.slice().reverse().map((a) => a.scorePercent),
                            backgroundColor: EDITORIAL_CHART_COLORS.ink,
                          },
                        ],
                      }}
                      options={{
                        responsive: true,
                        maintainAspectRatio: false,
                        scales: {
                          y: { min: 0, max: 100, grid: { color: EDITORIAL_CHART_COLORS.grid } },
                          x: { grid: { display: false } },
                        },
                      }}
                    />
                  </div>
                )}
              </div>
            </div>
          </div>

          <div className="nh-surface p-0 overflow-hidden">
            <div className="p-3 nh-hairline-b d-flex justify-content-between align-items-center">
              <h2 className="h5 nh-serif mb-0">Roadmap Completion Summary</h2>
              <Link to="/roadmaps" className="small">Manage Roadmaps</Link>
            </div>
            {roadmaps.length === 0 ? (
              <div className="p-4 text-center text-muted small">No roadmaps created yet.</div>
            ) : (
              <div className="table-responsive">
                <table className="table nh-table mb-0">
                  <thead>
                    <tr>
                      <th>Roadmap Title</th>
                      <th>Role Track</th>
                      <th className="text-end">Version</th>
                      <th className="text-end">Tasks</th>
                      <th className="text-end">Progress</th>
                    </tr>
                  </thead>
                  <tbody>
                    {roadmaps.map((rm) => (
                      <tr key={rm.roadmapId}>
                        <td className="fw-semibold">{rm.title}</td>
                        <td className="text-muted">{rm.roleName}</td>
                        <td className="text-end nh-num">v{rm.roleVersion}</td>
                        <td className="text-end nh-num">{rm.tasks?.length ?? 0}</td>
                        <td className="text-end nh-num">{rm.progressPercent.toFixed(0)}%</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </WorkspaceLayout>
  );
}
