import { useEffect, useState } from 'react';
import { ArrowDown, ArrowUp, ExternalLink } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../services/api';
import type { JobRole, Roadmap, RoadmapTask } from '../types/api';

export function RoadmapsPage() {
  const { notify } = useToast();
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [selectedRoleId, setSelectedRoleId] = useState('');
  const [roadmaps, setRoadmaps] = useState<Roadmap[]>([]);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const [rList, rmList] = await Promise.all([
        apiRequest<JobRole[]>('/roles'),
        apiRequest<Roadmap[]>('/roadmaps'),
      ]);
      setRoles(rList);
      setRoadmaps(rmList);
      if (!selectedRoleId && rList.length > 0) setSelectedRoleId(String(rList[0].roleId));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load roadmaps.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  const generate = async () => {
    if (!selectedRoleId) return;
    setGenerating(true);
    try {
      const res = await apiRequest<{ roadmaps: Roadmap[] }>('/roadmaps/generate', {
        method: 'POST',
        body: { roleId: Number(selectedRoleId) },
      });
      setRoadmaps(res.roadmaps);
      notify('Prerequisite-ordered roadmap generated and saved to Oracle.', 'success');
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Roadmap generation failed.', 'error');
    } finally {
      setGenerating(false);
    }
  };

  const updateTask = async (task: RoadmapTask, status: RoadmapTask['status'], progressPercent: number) => {
    try {
      const updated = await apiRequest<Roadmap[]>(`/roadmaps/tasks/${task.taskId}`, {
        method: 'PUT',
        body: {
          title: task.title,
          description: task.description || '',
          priority: task.priority,
          status,
          progressPercent,
          sortOrder: task.sortOrder,
        },
      });
      setRoadmaps(updated);
      notify('Task progress saved.', 'success');
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Update failed.', 'error');
    }
  };

  const moveTask = async (rm: Roadmap, index: number, delta: number) => {
    const target = index + delta;
    if (target < 0 || target >= rm.tasks.length) return;
    const copy = [...rm.tasks];
    const [moved] = copy.splice(index, 1);
    copy.splice(target, 0, moved);
    try {
      const updated = await apiRequest<Roadmap[]>(`/roadmaps/${rm.roadmapId}/reorder`, {
        method: 'POST',
        body: { taskIds: copy.map((t) => t.taskId) },
      });
      setRoadmaps(updated);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Reorder failed.', 'error');
    }
  };

  return (
    <WorkspaceLayout title="Personalized Learning Roadmap" breadcrumb="Module 8 · Persistent Study Plans">
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-2 align-items-end">
        <div>
          <label className="form-label small mb-1" htmlFor="rm-role">Generate from role gaps</label>
          <select id="rm-role" className="form-select form-select-sm" value={selectedRoleId} onChange={(e) => setSelectedRoleId(e.target.value)}>
            {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
          </select>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={generate} disabled={generating}>
          {generating ? 'Generating...' : 'Generate New Roadmap'}
        </button>
      </div>

      {loading && <LoadingState rows={5} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && roadmaps.length === 0 && (
        <EmptyState title="No roadmaps yet" description="Choose a target role above to generate a prerequisite-ordered roadmap from your real skill gaps." />
      )}
      {!loading && !error && roadmaps.map((rm) => (
        <div key={rm.roadmapId} className="nh-surface p-4 mb-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
            <div>
              <h2 className="h5 mb-1">{rm.title}</h2>
              <div className="small text-muted">{rm.objective}</div>
            </div>
            <div className="text-end" style={{ minWidth: 140 }}>
              <div className="nh-num fw-semibold">{rm.progressPercent}% Complete</div>
              <div className="nh-progress-track mt-1">
                <div className="nh-progress-fill" style={{ width: '100%', transform: `scaleX(${rm.progressPercent / 100})` }} />
              </div>
            </div>
          </div>

          <div className="d-flex flex-column mt-3">
            {rm.tasks.map((task, idx) => (
              <div key={task.taskId} className="py-3 nh-hairline-t d-flex flex-wrap gap-3 justify-content-between align-items-center">
                <div className="flex-grow-1" style={{ minWidth: 240 }}>
                  <div className="nh-meta mb-1">
                    <span className="nh-num">#{idx + 1}</span>
                    <span className="nh-meta-sep">·</span>
                    <span>{task.skillName}</span>
                    <span className="nh-meta-sep">·</span>
                    <StatusLabel value={task.priority} />
                    <span className="nh-meta-sep">·</span>
                    <span className="nh-num">{task.estimatedHours}h</span>
                  </div>
                  <div className="fw-medium">{task.title}</div>
                  {task.resourceUrl && (
                    <a href={task.resourceUrl} target="_blank" rel="noreferrer" className="small text-decoration-none d-inline-flex align-items-center gap-1 mt-1">
                      {task.resourceTitle || 'Open resource'} <ExternalLink size={12} />
                    </a>
                  )}
                </div>
                <div className="d-flex align-items-center gap-2">
                  <select
                    className="form-select form-select-sm"
                    style={{ width: 140 }}
                    value={task.status}
                    aria-label={`Status for ${task.title}`}
                    onChange={(e) => {
                      const nextStatus = e.target.value as RoadmapTask['status'];
                      const nextPct = nextStatus === 'COMPLETED' ? 100 : nextStatus === 'IN_PROGRESS' ? Math.max(25, task.progressPercent || 50) : 0;
                      void updateTask(task, nextStatus, nextPct);
                    }}
                  >
                    <option value="NOT_STARTED">Not Started</option>
                    <option value="IN_PROGRESS">In Progress</option>
                    <option value="COMPLETED">Completed</option>
                  </select>
                  <button type="button" className="btn btn-outline-dark btn-sm" aria-label="Move task up" disabled={idx === 0} onClick={() => moveTask(rm, idx, -1)}><ArrowUp size={14} /></button>
                  <button type="button" className="btn btn-outline-dark btn-sm" aria-label="Move task down" disabled={idx === rm.tasks.length - 1} onClick={() => moveTask(rm, idx, 1)}><ArrowDown size={14} /></button>
                </div>
              </div>
            ))}
          </div>
        </div>
      ))}
    </WorkspaceLayout>
  );
}
