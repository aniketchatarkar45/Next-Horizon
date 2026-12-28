import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';
import type { ApplicationInsights, AssessmentHistoryItem, ReadinessSnapshot, Roadmap } from '../types/api';

interface ProgressPayload {
  snapshots: ReadinessSnapshot[];
  attempts: AssessmentHistoryItem[];
  roadmaps: Roadmap[];
  applications: ApplicationInsights;
}

export function DashboardPage() {
  const { user } = useAuth();
  const [data, setData] = useState<ProgressPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<ProgressPayload>('/analysis/progress');
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const latestSnapshot = data && data.snapshots.length > 0 ? data.snapshots[data.snapshots.length - 1] : null;
  const activeRoadmap = data && data.roadmaps.length > 0 ? data.roadmaps[0] : null;
  const completedAttempts = data ? data.attempts.filter((a) => a.status === 'SUBMITTED') : [];

  return (
    <WorkspaceLayout
      title={`Welcome, ${user?.fullName || 'Learner'}`}
      breadcrumb="Overview"
      actions={
        <Link to="/assessments" className="btn btn-primary btn-sm">Take Assessment</Link>
      }
    >
      {loading && <LoadingState rows={5} label="Loading workspace metrics from Oracle..." />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && data && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-6 col-xl-3">
              <div className="nh-surface p-3 h-100">
                <div className="small text-muted mb-1">Latest Readiness</div>
                <div className="nh-num h3 mb-0">
                  {latestSnapshot ? `${latestSnapshot.readinessPercent}%` : '—'}
                </div>
                <div className="small text-muted mt-1">{latestSnapshot ? latestSnapshot.roleName : 'No snapshot yet'}</div>
              </div>
            </div>
            <div className="col-6 col-xl-3">
              <div className="nh-surface p-3 h-100">
                <div className="small text-muted mb-1">Assessments Completed</div>
                <div className="nh-num h3 mb-0">{completedAttempts.length}</div>
                <div className="small text-muted mt-1">Server-graded MCQ attempts</div>
              </div>
            </div>
            <div className="col-6 col-xl-3">
              <div className="nh-surface p-3 h-100">
                <div className="small text-muted mb-1">Roadmap Progress</div>
                <div className="nh-num h3 mb-0">
                  {activeRoadmap ? `${activeRoadmap.progressPercent}%` : '—'}
                </div>
                <div className="small text-muted mt-1">{activeRoadmap ? activeRoadmap.title : 'Generate a roadmap'}</div>
              </div>
            </div>
            <div className="col-6 col-xl-3">
              <div className="nh-surface p-3 h-100">
                <div className="small text-muted mb-1">Job Applications</div>
                <div className="nh-num h3 mb-0">{data.applications.total}</div>
                <div className="small text-muted mt-1">{data.applications.interviews} interviews · {data.applications.selected} selected</div>
              </div>
            </div>
          </div>

          <div className="row g-4">
            <div className="col-lg-7">
              <div className="nh-surface p-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h2 className="h5 mb-0">Recent Assessments</h2>
                  <Link to="/assessments" className="small text-decoration-none">View all</Link>
                </div>
                {completedAttempts.length === 0 ? (
                  <EmptyState
                    title="No assessments recorded yet"
                    description="Start a timed MCQ assessment to generate real, server-graded proficiency scores."
                    action={<Link to="/assessments" className="btn btn-primary btn-sm">Browse Assessments</Link>}
                  />
                ) : (
                  <div className="table-responsive">
                    <table className="table align-middle">
                      <thead>
                        <tr>
                          <th>Assessment</th>
                          <th className="text-end">Score</th>
                          <th>Status</th>
                        </tr>
                      </thead>
                      <tbody>
                        {completedAttempts.slice(0, 5).map((a) => (
                          <tr key={a.attemptId}>
                            <td className="fw-medium">{a.title}</td>
                            <td className="text-end nh-num">{a.scorePercent}% ({a.correctCount}/{a.totalQuestions})</td>
                            <td><StatusLabel value={a.status} /></td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>

            <div className="col-lg-5">
              <div className="nh-surface p-4 h-100">
                <h2 className="h5 mb-3">Recommended Next Steps</h2>
                <div className="d-flex flex-column gap-3">
                  <Link to="/profile" className="text-decoration-none d-flex justify-content-between py-2 nh-hairline-b" style={{ color: 'inherit' }}>
                    <span className="small fw-medium">01. Complete academic profile &amp; target role</span>
                    <span className="small text-muted">Open</span>
                  </Link>
                  <Link to="/gap-analysis" className="text-decoration-none d-flex justify-content-between py-2 nh-hairline-b" style={{ color: 'inherit' }}>
                    <span className="small fw-medium">02. Run weighted skill gap analysis</span>
                    <span className="small text-muted">Open</span>
                  </Link>
                  <Link to="/roadmaps" className="text-decoration-none d-flex justify-content-between py-2 nh-hairline-b" style={{ color: 'inherit' }}>
                    <span className="small fw-medium">03. Generate prerequisite learning roadmap</span>
                    <span className="small text-muted">Open</span>
                  </Link>
                  <Link to="/evidence" className="text-decoration-none d-flex justify-content-between py-2 nh-hairline-b" style={{ color: 'inherit' }}>
                    <span className="small fw-medium">04. Submit proof of learning for verification</span>
                    <span className="small text-muted">Open</span>
                  </Link>
                  <Link to="/applications" className="text-decoration-none d-flex justify-content-between py-2" style={{ color: 'inherit' }}>
                    <span className="small fw-medium">05. Log active job applications</span>
                    <span className="small text-muted">Open</span>
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </WorkspaceLayout>
  );
}
