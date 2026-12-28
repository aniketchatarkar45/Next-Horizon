import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { PublicHeader, WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';
import type { JobRole } from '../types/api';

function PageShell({ title, breadcrumb, children }: { title: string; breadcrumb: string; children: React.ReactNode }) {
  const { user } = useAuth();
  if (user) return <WorkspaceLayout title={title} breadcrumb={breadcrumb}>{children}</WorkspaceLayout>;
  return (
    <div className="min-vh-100 d-flex flex-column">
      <PublicHeader />
      <main className="container-xl py-4 flex-grow-1">
        <div className="small text-muted mb-1">{breadcrumb}</div>
        <h1 className="h2 mb-4">{title}</h1>
        {children}
      </main>
    </div>
  );
}

export function RolesExplorerPage() {
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [search, setSearch] = useState('');
  const [level, setLevel] = useState('');
  const [compareLeft, setCompareLeft] = useState('');
  const [compareRight, setCompareRight] = useState('');
  const [comparison, setComparison] = useState<{ left: JobRole; right: JobRole } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const params = new URLSearchParams();
      if (search.trim()) params.set('search', search.trim());
      if (level) params.set('level', level);
      const data = await apiRequest<JobRole[]>(`/roles${params.toString() ? `?${params}` : ''}`);
      setRoles(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load job roles.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [level]);

  const runCompare = async () => {
    if (!compareLeft || !compareRight) return;
    try {
      const data = await apiRequest<{ left: JobRole; right: JobRole }>(`/roles/compare?leftId=${compareLeft}&rightId=${compareRight}`);
      setComparison(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Comparison failed.');
    }
  };

  return (
    <PageShell title="Job Role Explorer" breadcrumb="Module 3 · Roles & Versions">
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-2 align-items-end justify-content-between">
        <div className="d-flex flex-wrap gap-2 align-items-end">
          <div>
            <label className="form-label small mb-1" htmlFor="role-search">Search roles</label>
            <input id="role-search" className="form-control form-control-sm" placeholder="Java, Data, DevOps..." value={search} onChange={(e) => setSearch(e.target.value)} />
          </div>
          <div>
            <label className="form-label small mb-1" htmlFor="role-level">Experience level</label>
            <select id="role-level" className="form-select form-select-sm" value={level} onChange={(e) => setLevel(e.target.value)}>
              <option value="">All levels</option>
              <option value="ENTRY">Entry</option>
              <option value="JUNIOR">Junior</option>
              <option value="MID">Mid</option>
              <option value="SENIOR">Senior</option>
            </select>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={load}>Filter</button>
        </div>

        <div className="d-flex flex-wrap gap-2 align-items-end">
          <select className="form-select form-select-sm" style={{ width: 180 }} value={compareLeft} onChange={(e) => setCompareLeft(e.target.value)} aria-label="First role to compare">
            <option value="">Compare role A...</option>
            {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
          </select>
          <select className="form-select form-select-sm" style={{ width: 180 }} value={compareRight} onChange={(e) => setCompareRight(e.target.value)} aria-label="Second role to compare">
            <option value="">Compare role B...</option>
            {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
          </select>
          <button type="button" className="btn btn-outline-dark btn-sm" onClick={runCompare} disabled={!compareLeft || !compareRight}>Compare</button>
        </div>
      </div>

      {loading && <LoadingState rows={5} label="Loading job roles..." />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && roles.length === 0 && (
        <EmptyState title="No job roles matched" description="Try clearing the search or level filter." />
      )}
      {!loading && !error && roles.length > 0 && (
        <div className="row g-3 mb-4">
          {roles.map((role) => (
            <div className="col-md-6 col-xl-4" key={role.roleId}>
              <div className="nh-surface p-4 h-100 d-flex flex-column">
                <div className="nh-meta mb-2">
                  <span>{role.category}</span>
                  <span className="nh-meta-sep">·</span>
                  <span>{role.experienceLevel}</span>
                  <span className="nh-meta-sep">·</span>
                  <span className="nh-num">v{role.currentVersion}</span>
                </div>
                <h2 className="h5 mb-2">{role.name}</h2>
                <p className="small text-muted flex-grow-1">{role.description}</p>
                <div className="d-flex justify-content-between align-items-center pt-3 nh-hairline-t">
                  <span className="nh-mono small text-muted">{role.activeSkillCount ?? 0} skills · w {role.totalWeight ?? 0}</span>
                  <Link to={`/roles/${role.roleId}`} className="btn btn-outline-dark btn-sm">Inspect Role</Link>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {comparison && (
        <div className="nh-surface p-4">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h3 className="h5 mb-0">Comparison: {comparison.left.name} vs {comparison.right.name}</h3>
            <button type="button" className="btn btn-sm btn-ghost" onClick={() => setComparison(null)}>Close</button>
          </div>
          <div className="row g-4">
            {[comparison.left, comparison.right].map((r) => (
              <div className="col-md-6" key={r.roleId}>
                <h4 className="h6 mb-2">{r.name} (v{r.currentVersion})</h4>
                <table className="table table-sm">
                  <thead><tr><th>Skill</th><th className="text-end">Req</th><th className="text-end">Wt</th></tr></thead>
                  <tbody>
                    {(r.skills || []).map((s) => (
                      <tr key={s.mappingId}><td>{s.skillName}</td><td className="text-end nh-num">{s.requiredLevel}/5</td><td className="text-end nh-num">{s.weight}</td></tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ))}
          </div>
        </div>
      )}
    </PageShell>
  );
}

interface DiffRow {
  skillName: string;
  changeType: string;
  oldRequiredLevel: number;
  newRequiredLevel: number;
  oldWeight: number;
  newWeight: number;
}

export function RoleDetailPage() {
  const { roleId } = useParams();
  const [role, setRole] = useState<JobRole | null>(null);
  const [version, setVersion] = useState<number | null>(null);
  const [diffRows, setDiffRows] = useState<DiffRow[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async (ver?: number) => {
    if (!roleId) return;
    setLoading(true); setError(null);
    try {
      const data = await apiRequest<JobRole>(`/roles/${roleId}${ver ? `?version=${ver}` : ''}`);
      setRole(data);
      setVersion(data.selectedVersion || data.currentVersion);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load role details.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [roleId]);

  const compareVersions = async (fromV: number, toV: number) => {
    if (!roleId) return;
    try {
      const res = await apiRequest<{ changes: DiffRow[] }>(`/roles/${roleId}/diff?from=${fromV}&to=${toV}`);
      setDiffRows(res.changes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Diff unavailable.');
    }
  };

  return (
    <PageShell title={role?.name || 'Job Role Details'} breadcrumb="Module 3 · Role Specification">
      {loading && <LoadingState rows={6} />}
      {!loading && error && <ErrorBanner message={error} onRetry={() => load(version ?? undefined)} />}
      {!loading && !error && role && (
        <>
          <div className="nh-surface p-4 mb-4">
            <div className="nh-meta mb-2">
              <span>{role.category}</span>
              <span className="nh-meta-sep">·</span>
              <span>{role.experienceLevel}</span>
              <span className="nh-meta-sep">·</span>
              <StatusLabel value={role.status} />
            </div>
            <p className="text-muted nh-measure mb-3">{role.description}</p>
            <div className="d-flex flex-wrap gap-2 align-items-center">
              <div className="nh-segmented">
                {(role.versions || []).map((v) => (
                  <button key={v.versionId} type="button" className={version === v.versionNumber ? 'active' : ''} onClick={() => void load(v.versionNumber)}>
                    Version {v.versionNumber}
                  </button>
                ))}
              </div>
              {role.versions && role.versions.length >= 2 && (
                <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => compareVersions(1, role.currentVersion)}>
                  Diff v1 → v{role.currentVersion}
                </button>
              )}
              <Link to={`/gap-analysis?roleId=${role.roleId}`} className="btn btn-primary btn-sm ms-auto">Analyze My Gap</Link>
            </div>
          </div>

          <div className="nh-surface p-4 mb-4">
            <h2 className="h5 mb-3">Required Skills (Version {version})</h2>
            <div className="table-responsive">
              <table className="table align-middle">
                <thead>
                  <tr><th>Skill</th><th>Category</th><th>Importance</th><th className="text-end">Required Level</th><th className="text-end">Weight</th></tr>
                </thead>
                <tbody>
                  {(role.skills || []).map((s) => (
                    <tr key={s.mappingId}>
                      <td className="fw-medium">{s.skillName}</td>
                      <td className="text-muted">{s.categoryName}</td>
                      <td><StatusLabel value={s.importance} /></td>
                      <td className="text-end nh-num">{s.requiredLevel} / 5</td>
                      <td className="text-end nh-num">{s.weight}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {diffRows && (
            <div className="nh-surface p-4">
              <h3 className="h5 mb-3">Version Differences</h3>
              <div className="table-responsive">
                <table className="table table-sm align-middle">
                  <thead><tr><th>Skill</th><th>Change</th><th className="text-end">Req Level</th><th className="text-end">Weight</th></tr></thead>
                  <tbody>
                    {diffRows.map((d) => (
                      <tr key={d.skillName}>
                        <td className="fw-medium">{d.skillName}</td>
                        <td><span className={`nh-status ${d.changeType === 'ADDED' ? 'nh-status-success' : d.changeType === 'MODIFIED' ? 'nh-status-warning' : d.changeType === 'REMOVED' ? 'nh-status-danger' : 'nh-status-muted'}`}>{d.changeType}</span></td>
                        <td className="text-end nh-num">{d.oldRequiredLevel} → {d.newRequiredLevel}</td>
                        <td className="text-end nh-num">{d.oldWeight} → {d.newWeight}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </>
      )}
    </PageShell>
  );
}
