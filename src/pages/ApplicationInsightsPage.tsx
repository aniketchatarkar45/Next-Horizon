import { useCallback, useEffect, useState } from 'react';
import { Bar, Doughnut } from 'react-chartjs-2';
import { Link } from 'react-router-dom';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState } from '../components/StateViews';
import { ApiError, apiRequest } from '../services/api';
import type { ApplicationInsights } from '../types/api';
import { EDITORIAL_CHART_COLORS } from '../utils/charts';

const STATUS_COLOR_MAP: Record<string, string> = {
  APPLIED: EDITORIAL_CHART_COLORS.info,
  SHORTLISTED: EDITORIAL_CHART_COLORS.warning,
  INTERVIEW: EDITORIAL_CHART_COLORS.accent,
  SELECTED: EDITORIAL_CHART_COLORS.success,
  REJECTED: EDITORIAL_CHART_COLORS.danger,
  WITHDRAWN: EDITORIAL_CHART_COLORS.muted,
};

export function ApplicationInsightsPage() {
  const [insights, setInsights] = useState<ApplicationInsights | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiRequest<ApplicationInsights>('/applications/insights');
      setInsights(data);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load application insights.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const statusEntries = insights ? Object.entries(insights.byStatus) : [];

  return (
    <WorkspaceLayout title="Application Pattern Insights" breadcrumb="Job Search / Module 16">
      {error && <ErrorBanner message={error} onRetry={() => void load()} />}
      {!error && loading && <LoadingState rows={4} label="Aggregating application statistics..." />}

      {!error && !loading && insights && insights.total === 0 && (
        <EmptyState
          title="No application data yet"
          description="Insights are computed exclusively from your real job applications in Oracle. Record applications to unlock status breakdowns and monthly interview trends."
          action={<Link to="/applications" className="btn btn-primary btn-sm">Open Applications Tracker</Link>}
        />
      )}

      {!error && !loading && insights && insights.total > 0 && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Total Applications</div>
                <div className="display-6 nh-serif nh-num">{insights.total}</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Active Interviews</div>
                <div className="display-6 nh-serif nh-num">{insights.interviews}</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Interview Rate</div>
                <div className="display-6 nh-serif nh-num">{insights.interviewRatePercent.toFixed(1)}%</div>
              </div>
            </div>
            <div className="col-sm-6 col-xl-3">
              <div className="nh-surface p-3">
                <div className="small text-muted">Selection Rate</div>
                <div className="display-6 nh-serif nh-num">{insights.selectionRatePercent.toFixed(1)}%</div>
              </div>
            </div>
          </div>

          <div className="row g-4">
            <div className="col-lg-5">
              <div className="nh-surface p-4 h-100">
                <h2 className="h5 nh-serif mb-3">Status Breakdown</h2>
                <div style={{ maxHeight: 280 }} className="d-flex justify-content-center">
                  <Doughnut
                    data={{
                      labels: statusEntries.map(([k]) => k.replace(/_/g, ' ')),
                      datasets: [
                        {
                          data: statusEntries.map(([, v]) => v),
                          backgroundColor: statusEntries.map(([k]) => STATUS_COLOR_MAP[k] || EDITORIAL_CHART_COLORS.beige),
                          borderColor: '#FFFDFA',
                          borderWidth: 2,
                        },
                      ],
                    }}
                    options={{
                      responsive: true,
                      maintainAspectRatio: false,
                      plugins: { legend: { position: 'bottom' } },
                    }}
                  />
                </div>
              </div>
            </div>

            <div className="col-lg-7">
              <div className="nh-surface p-4 h-100">
                <h2 className="h5 nh-serif mb-3">Monthly Activity</h2>
                <div style={{ height: 280 }}>
                  <Bar
                    data={{
                      labels: insights.monthlyActivity.map((m) => m.month),
                      datasets: [
                        {
                          label: 'Applications',
                          data: insights.monthlyActivity.map((m) => m.applications),
                          backgroundColor: EDITORIAL_CHART_COLORS.ink,
                        },
                        {
                          label: 'Interviews Scheduled',
                          data: insights.monthlyActivity.map((m) => m.interviews),
                          backgroundColor: EDITORIAL_CHART_COLORS.accent,
                        },
                      ],
                    }}
                    options={{
                      responsive: true,
                      maintainAspectRatio: false,
                      scales: {
                        x: { grid: { display: false } },
                        y: { beginAtZero: true, ticks: { precision: 0 }, grid: { color: EDITORIAL_CHART_COLORS.grid } },
                      },
                    }}
                  />
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </WorkspaceLayout>
  );
}
