import { useEffect, useState } from 'react';
import { WorkspaceLayout } from '../components/AppShell';
import { ErrorBanner, LoadingState } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../services/api';
import type { Skill, SkillCategory } from '../types/api';

export function SkillsPage() {
  const { notify } = useToast();
  const [categories, setCategories] = useState<SkillCategory[]>([]);
  const [skills, setSkills] = useState<Skill[]>([]);
  const [claimed, setClaimed] = useState<Record<number, number>>({});
  const [search, setSearch] = useState('');
  const [catId, setCatId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const params = new URLSearchParams();
      if (search.trim()) params.set('search', search.trim());
      if (catId) params.set('categoryId', catId);
      const [cats, list, myClaimed] = await Promise.all([
        apiRequest<SkillCategory[]>('/skills/categories'),
        apiRequest<Skill[]>(`/skills${params.toString() ? `?${params}` : ''}`),
        apiRequest<Record<number, number>>('/skills/claimed'),
      ]);
      setCategories(cats);
      setSkills(list);
      setClaimed(myClaimed || {});
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load skills catalog.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [catId]);

  const updateClaim = async (skillId: number, proficiencyLevel: number) => {
    try {
      const updated = await apiRequest<Record<number, number>>('/skills/claimed', {
        method: 'PUT',
        body: { skillId, proficiencyLevel },
      });
      setClaimed(updated);
      notify('Self-claimed proficiency saved (marked unverified until assessed or approved).', 'success');
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to save skill claim.', 'error');
    }
  };

  return (
    <WorkspaceLayout title="Skills Catalog & Self-Claim" breadcrumb="Module 4 · Skills Management">
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-2 align-items-end">
        <div>
          <label className="form-label small mb-1" htmlFor="sk-search">Search skills</label>
          <input id="sk-search" className="form-control form-control-sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Oracle, React, Docker..." />
        </div>
        <div>
          <label className="form-label small mb-1" htmlFor="sk-cat">Category</label>
          <select id="sk-cat" className="form-select form-select-sm" value={catId} onChange={(e) => setCatId(e.target.value)}>
            <option value="">All categories</option>
            {categories.map((c) => <option key={c.categoryId} value={c.categoryId}>{c.name}</option>)}
          </select>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={load}>Apply</button>
        <div className="ms-auto small text-muted">Self-declared levels are never treated as verified skills.</div>
      </div>

      {loading && <LoadingState rows={6} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && (
        <div className="nh-surface p-0 overflow-hidden">
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead>
                <tr>
                  <th>Skill</th>
                  <th>Category</th>
                  <th>Description</th>
                  <th style={{ width: 170 }}>Self-Claimed (0–5)</th>
                </tr>
              </thead>
              <tbody>
                {skills.map((s) => (
                  <tr key={s.skillId}>
                    <td className="fw-medium">{s.name}</td>
                    <td className="text-muted small">{s.categoryName}</td>
                    <td className="small text-muted">{s.description}</td>
                    <td>
                      <select
                        className="form-select form-select-sm nh-num"
                        aria-label={`Self-claimed proficiency for ${s.name}`}
                        value={claimed[s.skillId] ?? ''}
                        onChange={(e) => {
                          if (e.target.value !== '') void updateClaim(s.skillId, Number(e.target.value));
                        }}
                      >
                        <option value="">Not claimed</option>
                        {[0, 1, 2, 3, 4, 5].map((lvl) => (
                          <option key={lvl} value={lvl}>Level {lvl} / 5</option>
                        ))}
                      </select>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </WorkspaceLayout>
  );
}
