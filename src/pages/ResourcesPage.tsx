import { useEffect, useState } from 'react';
import { ExternalLink } from 'lucide-react';
import { PublicHeader, WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';
import type { LearningResource } from '../types/api';

export function ResourcesPage() {
  const { user } = useAuth();
  const [resources, setResources] = useState<LearningResource[]>([]);
  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const p = new URLSearchParams();
      if (search.trim()) p.set('search', search.trim());
      if (difficulty) p.set('difficulty', difficulty);
      setResources(await apiRequest<LearningResource[]>(`/resources${p.toString() ? `?${p}` : ''}`));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load learning resources.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [difficulty]);

  const content = (
    <>
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-2 align-items-end">
        <div>
          <label className="form-label small mb-1" htmlFor="res-q">Search</label>
          <input id="res-q" className="form-control form-control-sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Oracle, React, Docker..." />
        </div>
        <div>
          <label className="form-label small mb-1" htmlFor="res-d">Difficulty</label>
          <select id="res-d" className="form-select form-select-sm" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
            <option value="">All difficulties</option>
            <option value="BEGINNER">Beginner</option>
            <option value="INTERMEDIATE">Intermediate</option>
            <option value="ADVANCED">Advanced</option>
          </select>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={load}>Filter</button>
      </div>

      {loading && <LoadingState rows={5} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && resources.length === 0 && (
        <EmptyState title="No resources found" description="Try another search keyword or difficulty filter." />
      )}
      {!loading && !error && resources.length > 0 && (
        <div className="row g-3">
          {resources.map((r) => (
            <div className="col-md-6 col-xl-4" key={r.resourceId}>
              <div className="nh-surface p-4 h-100 d-flex flex-column">
                <div className="nh-meta mb-2">
                  <span>{r.skillName}</span>
                  <span className="nh-meta-sep">·</span>
                  <span>{r.provider}</span>
                  <span className="nh-meta-sep">·</span>
                  <StatusLabel value={r.difficulty} />
                </div>
                <h2 className="h6 fw-semibold mb-2">{r.title}</h2>
                <p className="small text-muted flex-grow-1">{r.description}</p>
                <div className="d-flex justify-content-between align-items-center pt-3 nh-hairline-t">
                  <span className="nh-mono small text-muted">{r.estimatedHours} hrs</span>
                  <a href={r.resourceUrl} target="_blank" rel="noreferrer" className="btn btn-outline-dark btn-sm d-inline-flex align-items-center gap-1">
                    Open Docs <ExternalLink size={12} />
                  </a>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </>
  );

  if (user) return <WorkspaceLayout title="Learning Resources" breadcrumb="Module 9 · Official Documentation">{content}</WorkspaceLayout>;
  return (
    <div className="min-vh-100 d-flex flex-column">
      <PublicHeader />
      <main className="container-xl py-4 flex-grow-1">
        <div className="small text-muted mb-1">Module 9 · Curated References</div>
        <h1 className="h2 mb-4">Learning Resources</h1>
        {content}
      </main>
    </div>
  );
}
