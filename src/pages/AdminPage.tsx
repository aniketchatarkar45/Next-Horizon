import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Trash2 } from 'lucide-react';
import { WorkspaceLayout } from '../components/AppShell';
import { ConfirmDialog, EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { ApiError, apiRequest } from '../services/api';
import type {
  Assessment,
  JobRole,
  LearningResource,
  PagedResult,
  Skill,
  SkillCategory,
  SkillDependency,
  SkillEvidence,
} from '../types/api';

type AdminTab = 'overview' | 'users' | 'roles' | 'skills' | 'dependencies' | 'questions' | 'resources' | 'evidence' | 'audit';

interface AdminStats {
  totalUsers: number;
  totalRoles: number;
  totalSkills: number;
  totalDependencies: number;
  totalMcqQuestions: number;
  totalInterviewQuestions: number;
  totalResources: number;
  pendingEvidence: number;
  totalAttempts: number;
  totalApplications: number;
}

interface AdminUserRow {
  userId: number;
  email: string;
  fullName?: string;
  role: 'USER' | 'ADMIN';
  active: boolean;
  collegeUniversity?: string | null;
  graduationYear?: number | null;
  lastLoginAt?: string | null;
  createdAt?: string | null;
}

interface AuditLogRow {
  auditId: number;
  actorEmail?: string | null;
  actionType: string;
  entityType: string;
  entityId?: number | null;
  summary: string;
  createdAt?: string | null;
}

const TABS: Array<{ key: AdminTab; label: string }> = [
  { key: 'overview', label: 'Overview' },
  { key: 'users', label: 'Users' },
  { key: 'roles', label: 'Roles & Versions' },
  { key: 'skills', label: 'Skills & Categories' },
  { key: 'dependencies', label: 'Dependencies' },
  { key: 'questions', label: 'MCQs & Interviews' },
  { key: 'resources', label: 'Resources' },
  { key: 'evidence', label: 'Evidence Queue' },
  { key: 'audit', label: 'Audit Logs' },
];

export function AdminPage() {
  const { user: currentUser } = useAuth();
  const { notify } = useToast();
  const [tab, setTab] = useState<AdminTab>('overview');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [stats, setStats] = useState<AdminStats | null>(null);
  const [users, setUsers] = useState<PagedResult<AdminUserRow>>({ items: [], total: 0, page: 1, pageSize: 15 });
  const [userSearch, setUserSearch] = useState('');
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [categories, setCategories] = useState<SkillCategory[]>([]);
  const [skills, setSkills] = useState<Skill[]>([]);
  const [deps, setDeps] = useState<SkillDependency[]>([]);
  const [assessments, setAssessments] = useState<Assessment[]>([]);
  const [resources, setResources] = useState<LearningResource[]>([]);
  const [evidenceQueue, setEvidenceQueue] = useState<SkillEvidence[]>([]);
  const [evidenceFilter, setEvidenceFilter] = useState('PENDING');
  const [auditLogs, setAuditLogs] = useState<AuditLogRow[]>([]);

  // Forms
  const [roleForm, setRoleForm] = useState({ name: '', category: '', experienceLevel: 'ENTRY', description: '' });
  const [versionForm, setVersionForm] = useState({ roleId: '', changeSummary: '' });
  const [mappingForm, setMappingForm] = useState({ roleId: '', roleVersion: '1', skillId: '', requiredLevel: '3', weight: '2', importance: 'CORE' });
  const [catForm, setCatForm] = useState({ name: '', description: '', displayOrder: '0' });
  const [skillForm, setSkillForm] = useState({ categoryId: '', name: '', description: '' });
  const [depForm, setDepForm] = useState({ prerequisiteId: '', skillId: '', strength: 'REQUIRED', rationale: '' });
  const [resourceForm, setResourceForm] = useState({ skillId: '', category: 'Documentation', title: '', provider: '', resourceUrl: '', difficulty: 'BEGINNER', estimatedHours: '2', description: '' });
  const [mcqForm, setMcqForm] = useState({
    assessmentId: '',
    skillId: '',
    topic: '',
    difficulty: 'INTERMEDIATE',
    questionText: '',
    explanation: '',
    optA: '',
    optB: '',
    optC: '',
    optD: '',
    correct: 'A',
  });
  const [interviewForm, setInterviewForm] = useState({ roleId: '', skillId: '', topic: '', difficulty: 'INTERMEDIATE', questionText: '', answerGuide: '' });
  const [reviewNotes, setReviewNotes] = useState<Record<number, string>>({});
  const [confirmDelete, setConfirmDelete] = useState<{ label: string; endpoint: string } | null>(null);

  const loadTabData = useCallback(async (targetTab: AdminTab) => {
    setLoading(true);
    setError(null);
    try {
      if (targetTab === 'overview') {
        setStats(await apiRequest<AdminStats>('/admin/stats'));
      } else if (targetTab === 'users') {
        const qs = userSearch.trim() ? `?search=${encodeURIComponent(userSearch.trim())}` : '';
        setUsers(await apiRequest<PagedResult<AdminUserRow>>(`/admin/users${qs}`));
      } else if (targetTab === 'roles') {
        const [r, s] = await Promise.all([
          apiRequest<JobRole[]>('/admin/roles'),
          apiRequest<Skill[]>('/skills'),
        ]);
        setRoles(r || []);
        setSkills(s || []);
      } else if (targetTab === 'skills') {
        const [c, s] = await Promise.all([
          apiRequest<SkillCategory[]>('/skills/categories'),
          apiRequest<Skill[]>('/skills'),
        ]);
        setCategories(c || []);
        setSkills(s || []);
      } else if (targetTab === 'dependencies') {
        const [d, s] = await Promise.all([
          apiRequest<{ edges: SkillDependency[] }>('/skills/dependencies'),
          apiRequest<Skill[]>('/skills'),
        ]);
        setDeps(d.edges || []);
        setSkills(s || []);
      } else if (targetTab === 'questions') {
        const [a, s, r] = await Promise.all([
          apiRequest<Assessment[]>('/assessments'),
          apiRequest<Skill[]>('/skills'),
          apiRequest<JobRole[]>('/admin/roles'),
        ]);
        setAssessments(a || []);
        setSkills(s || []);
        setRoles(r || []);
      } else if (targetTab === 'resources') {
        const [resList, s] = await Promise.all([
          apiRequest<LearningResource[]>('/resources'),
          apiRequest<Skill[]>('/skills'),
        ]);
        setResources(resList || []);
        setSkills(s || []);
      } else if (targetTab === 'evidence') {
        const qs = evidenceFilter ? `?status=${evidenceFilter}` : '';
        setEvidenceQueue(await apiRequest<SkillEvidence[]>(`/admin/evidence${qs}`));
      } else if (targetTab === 'audit') {
        setAuditLogs(await apiRequest<AuditLogRow[]>('/admin/audit-logs'));
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load administration data.');
    } finally {
      setLoading(false);
    }
  }, [userSearch, evidenceFilter]);

  useEffect(() => {
    void loadTabData(tab);
  }, [tab, loadTabData]);

  const handleToggleUser = async (u: AdminUserRow) => {
    try {
      await apiRequest(`/admin/users/${u.userId}/status`, {
        method: 'PUT',
        body: { active: !u.active },
      });
      notify(`${u.email} ${u.active ? 'deactivated' : 'activated'}.`, 'success');
      await loadTabData('users');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to update user status.', 'error');
    }
  };

  const handleCreateRole = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/roles', { method: 'POST', body: roleForm });
      notify('Job role created with version 1.', 'success');
      setRoleForm({ name: '', category: '', experienceLevel: 'ENTRY', description: '' });
      await loadTabData('roles');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to create role.', 'error');
    }
  };

  const handleCreateVersion = async (e: FormEvent) => {
    e.preventDefault();
    if (!versionForm.roleId) return;
    try {
      await apiRequest(`/admin/roles/${versionForm.roleId}/versions`, {
        method: 'POST',
        body: { changeSummary: versionForm.changeSummary },
      });
      notify('New immutable role version created.', 'success');
      setVersionForm({ roleId: '', changeSummary: '' });
      await loadTabData('roles');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to create role version.', 'error');
    }
  };

  const handleSaveMapping = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/mappings', {
        method: 'POST',
        body: {
          roleId: Number(mappingForm.roleId),
          roleVersion: Number(mappingForm.roleVersion),
          skillId: Number(mappingForm.skillId),
          requiredLevel: Number(mappingForm.requiredLevel),
          weight: Number(mappingForm.weight),
          importance: mappingForm.importance,
        },
      });
      notify('Role-skill mapping saved.', 'success');
      await loadTabData('roles');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to save mapping.', 'error');
    }
  };

  const handleCreateCategory = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/categories', {
        method: 'POST',
        body: { name: catForm.name, description: catForm.description, displayOrder: Number(catForm.displayOrder) || 0 },
      });
      notify('Skill category created.', 'success');
      setCatForm({ name: '', description: '', displayOrder: '0' });
      await loadTabData('skills');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to create category.', 'error');
    }
  };

  const handleCreateSkill = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/skills', {
        method: 'POST',
        body: { categoryId: Number(skillForm.categoryId), name: skillForm.name, description: skillForm.description },
      });
      notify('Skill created.', 'success');
      setSkillForm({ categoryId: '', name: '', description: '' });
      await loadTabData('skills');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to create skill.', 'error');
    }
  };

  const handleCreateDependency = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/dependencies', {
        method: 'POST',
        body: {
          prerequisiteId: Number(depForm.prerequisiteId),
          skillId: Number(depForm.skillId),
          strength: depForm.strength,
          rationale: depForm.rationale,
        },
      });
      notify('Prerequisite dependency added.', 'success');
      setDepForm({ prerequisiteId: '', skillId: '', strength: 'REQUIRED', rationale: '' });
      await loadTabData('dependencies');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Dependency rejected by cycle/duplicate check.', 'error');
    }
  };

  const handleCreateResource = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/resources', {
        method: 'POST',
        body: {
          ...resourceForm,
          skillId: Number(resourceForm.skillId),
          estimatedHours: Number(resourceForm.estimatedHours) || 2,
        },
      });
      notify('Learning resource added.', 'success');
      setResourceForm({ skillId: '', category: 'Documentation', title: '', provider: '', resourceUrl: '', difficulty: 'BEGINNER', estimatedHours: '2', description: '' });
      await loadTabData('resources');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to add learning resource.', 'error');
    }
  };

  const handleCreateMcq = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/mcqs', {
        method: 'POST',
        body: {
          assessmentId: Number(mcqForm.assessmentId),
          skillId: Number(mcqForm.skillId),
          topic: mcqForm.topic,
          difficulty: mcqForm.difficulty,
          questionText: mcqForm.questionText,
          explanation: mcqForm.explanation,
          options: [
            { label: 'A', text: mcqForm.optA, correct: mcqForm.correct === 'A' },
            { label: 'B', text: mcqForm.optB, correct: mcqForm.correct === 'B' },
            { label: 'C', text: mcqForm.optC, correct: mcqForm.correct === 'C' },
            { label: 'D', text: mcqForm.optD, correct: mcqForm.correct === 'D' },
          ],
        },
      });
      notify('MCQ question added.', 'success');
      setMcqForm({ ...mcqForm, questionText: '', explanation: '', optA: '', optB: '', optC: '', optD: '', correct: 'A' });
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to add MCQ question.', 'error');
    }
  };

  const handleCreateInterview = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/admin/interviews', {
        method: 'POST',
        body: {
          roleId: interviewForm.roleId ? Number(interviewForm.roleId) : null,
          skillId: Number(interviewForm.skillId),
          topic: interviewForm.topic,
          difficulty: interviewForm.difficulty,
          questionText: interviewForm.questionText,
          answerGuide: interviewForm.answerGuide,
        },
      });
      notify('Interview question added.', 'success');
      setInterviewForm({ ...interviewForm, questionText: '', answerGuide: '' });
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to add interview question.', 'error');
    }
  };

  const handleReviewEvidence = async (evidenceId: number, decision: 'APPROVED' | 'REJECTED') => {
    try {
      await apiRequest(`/admin/evidence/${evidenceId}/review`, {
        method: 'PUT',
        body: { decision, notes: reviewNotes[evidenceId] || '' },
      });
      notify(`Evidence marked ${decision}.`, 'success');
      await loadTabData('evidence');
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to record review.', 'error');
    }
  };

  const executeConfirmDelete = async () => {
    if (!confirmDelete) return;
    try {
      await apiRequest(confirmDelete.endpoint, { method: 'DELETE' });
      notify(`${confirmDelete.label} deleted.`, 'info');
      setConfirmDelete(null);
      await loadTabData(tab);
    } catch (err) {
      notify(err instanceof ApiError ? err.message : 'Unable to delete record.', 'error');
    }
  };

  return (
    <WorkspaceLayout title="Administration Console" breadcrumb="Administration / Module 18">
      <div className="d-flex flex-wrap gap-2 mb-4 nh-hairline-b pb-3" role="tablist">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={tab === t.key}
            className={`btn btn-sm ${tab === t.key ? 'btn-primary' : 'btn-outline-dark'}`}
            onClick={() => setTab(t.key)}
          >
            {t.label}
          </button>
        ))}
      </div>

      {error && <div className="mb-3"><ErrorBanner message={error} onRetry={() => void loadTabData(tab)} /></div>}
      {loading && <LoadingState rows={5} label={`Loading ${tab}...`} />}

      {!loading && !error && tab === 'overview' && stats && (
        <div className="row g-3">
          {[
            ['Total Users', stats.totalUsers],
            ['Job Roles', stats.totalRoles],
            ['Master Skills', stats.totalSkills],
            ['Dependencies', stats.totalDependencies],
            ['MCQ Questions', stats.totalMcqQuestions],
            ['Interview Qs', stats.totalInterviewQuestions],
            ['Learning Resources', stats.totalResources],
            ['Pending Evidence', stats.pendingEvidence],
            ['Submitted Attempts', stats.totalAttempts],
            ['Job Applications', stats.totalApplications],
          ].map(([label, val]) => (
            <div className="col-6 col-md-4 col-xl-2" key={String(label)}>
              <div className="nh-surface p-3 h-100">
                <div className="small text-muted">{label}</div>
                <div className="h3 nh-serif nh-num mb-0">{val}</div>
              </div>
            </div>
          ))}
        </div>
      )}

      {!loading && !error && tab === 'users' && (
        <div className="nh-surface p-0 overflow-hidden">
          <div className="p-3 nh-hairline-b d-flex flex-wrap justify-content-between align-items-center gap-2">
            <h2 className="h5 nh-serif mb-0">Registered Accounts ({users.total})</h2>
            <input
              type="search"
              className="form-control form-control-sm"
              style={{ maxWidth: 260 }}
              placeholder="Search email or name..."
              value={userSearch}
              onChange={(e) => setUserSearch(e.target.value)}
            />
          </div>
          {users.items.length === 0 ? (
            <div className="p-4 text-center text-muted small">No matching user accounts.</div>
          ) : (
            <div className="table-responsive">
              <table className="table nh-table mb-0">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Role</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th className="text-end">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {users.items.map((u) => (
                    <tr key={u.userId}>
                      <td className="fw-semibold">{u.fullName || '—'}</td>
                      <td className="small">{u.email}</td>
                      <td><StatusLabel value={u.role} /></td>
                      <td><StatusLabel value={u.active ? 'ACTIVE' : 'REJECTED'} /></td>
                      <td className="small nh-num text-muted">{u.createdAt ? new Date(u.createdAt).toLocaleDateString() : '—'}</td>
                      <td className="text-end">
                        {u.userId !== currentUser?.userId && (
                          <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => void handleToggleUser(u)}>
                            {u.active ? 'Deactivate' : 'Activate'}
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {!loading && !error && tab === 'roles' && (
        <div className="row g-4">
          <div className="col-lg-5 d-flex flex-column gap-4">
            <form className="nh-surface p-4" onSubmit={handleCreateRole}>
              <h3 className="h5 nh-serif mb-3">Create Job Role (v1)</h3>
              <div className="mb-2"><input required className="form-control form-control-sm" placeholder="Role name" value={roleForm.name} onChange={(e) => setRoleForm({ ...roleForm, name: e.target.value })} /></div>
              <div className="mb-2"><input required className="form-control form-control-sm" placeholder="Category (e.g., Engineering)" value={roleForm.category} onChange={(e) => setRoleForm({ ...roleForm, category: e.target.value })} /></div>
              <div className="mb-2">
                <select className="form-select form-select-sm" value={roleForm.experienceLevel} onChange={(e) => setRoleForm({ ...roleForm, experienceLevel: e.target.value })}>
                  <option value="ENTRY">ENTRY</option><option value="JUNIOR">JUNIOR</option><option value="MID">MID</option><option value="SENIOR">SENIOR</option>
                </select>
              </div>
              <div className="mb-3"><textarea className="form-control form-control-sm" rows={2} placeholder="Description" value={roleForm.description} onChange={(e) => setRoleForm({ ...roleForm, description: e.target.value })} /></div>
              <button type="submit" className="btn btn-primary btn-sm">Create Role</button>
            </form>

            <form className="nh-surface p-4" onSubmit={handleCreateVersion}>
              <h3 className="h5 nh-serif mb-3">Create Immutable Role Version</h3>
              <div className="mb-2">
                <select required className="form-select form-select-sm" value={versionForm.roleId} onChange={(e) => setVersionForm({ ...versionForm, roleId: e.target.value })}>
                  <option value="">Select role...</option>
                  {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name} (current v{r.currentVersion})</option>)}
                </select>
              </div>
              <div className="mb-3"><input required className="form-control form-control-sm" placeholder="Change summary" value={versionForm.changeSummary} onChange={(e) => setVersionForm({ ...versionForm, changeSummary: e.target.value })} /></div>
              <button type="submit" className="btn btn-outline-dark btn-sm">Publish New Version</button>
            </form>

            <form className="nh-surface p-4" onSubmit={handleSaveMapping}>
              <h3 className="h5 nh-serif mb-3">Upsert Role-Skill Mapping</h3>
              <div className="row g-2 mb-2">
                <div className="col-8">
                  <select required className="form-select form-select-sm" value={mappingForm.roleId} onChange={(e) => setMappingForm({ ...mappingForm, roleId: e.target.value })}>
                    <option value="">Select role...</option>
                    {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
                  </select>
                </div>
                <div className="col-4"><input required type="number" min={1} className="form-control form-control-sm" placeholder="Ver" value={mappingForm.roleVersion} onChange={(e) => setMappingForm({ ...mappingForm, roleVersion: e.target.value })} /></div>
              </div>
              <div className="mb-2">
                <select required className="form-select form-select-sm" value={mappingForm.skillId} onChange={(e) => setMappingForm({ ...mappingForm, skillId: e.target.value })}>
                  <option value="">Select skill...</option>
                  {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                </select>
              </div>
              <div className="row g-2 mb-3">
                <div className="col-4"><input required type="number" min={0} max={5} className="form-control form-control-sm" placeholder="Level 0-5" value={mappingForm.requiredLevel} onChange={(e) => setMappingForm({ ...mappingForm, requiredLevel: e.target.value })} /></div>
                <div className="col-4"><input required type="number" min={0} step="0.5" className="form-control form-control-sm" placeholder="Weight" value={mappingForm.weight} onChange={(e) => setMappingForm({ ...mappingForm, weight: e.target.value })} /></div>
                <div className="col-4">
                  <select className="form-select form-select-sm" value={mappingForm.importance} onChange={(e) => setMappingForm({ ...mappingForm, importance: e.target.value })}>
                    <option value="CRITICAL">CRITICAL</option><option value="CORE">CORE</option><option value="OPTIONAL">OPTIONAL</option>
                  </select>
                </div>
              </div>
              <button type="submit" className="btn btn-primary btn-sm">Save Mapping</button>
            </form>
          </div>

          <div className="col-lg-7">
            <div className="nh-surface p-0 overflow-hidden">
              <div className="p-3 nh-hairline-b"><h3 className="h5 nh-serif mb-0">Catalog Job Roles</h3></div>
              <div className="table-responsive">
                <table className="table nh-table mb-0">
                  <thead><tr><th>Role</th><th>Category</th><th>Level</th><th className="text-end">Version</th><th className="text-end">Active Skills</th></tr></thead>
                  <tbody>
                    {roles.map((r) => (
                      <tr key={r.roleId}>
                        <td className="fw-semibold">{r.name}</td>
                        <td className="small text-muted">{r.category}</td>
                        <td className="small">{r.experienceLevel}</td>
                        <td className="text-end nh-num">v{r.currentVersion}</td>
                        <td className="text-end nh-num">{r.activeSkillCount ?? 0}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      )}

      {!loading && !error && tab === 'skills' && (
        <div className="row g-4">
          <div className="col-lg-4 d-flex flex-column gap-4">
            <form className="nh-surface p-4" onSubmit={handleCreateCategory}>
              <h3 className="h5 nh-serif mb-3">Create Skill Category</h3>
              <div className="mb-2"><input required className="form-control form-control-sm" placeholder="Category name" value={catForm.name} onChange={(e) => setCatForm({ ...catForm, name: e.target.value })} /></div>
              <div className="mb-2"><input className="form-control form-control-sm" placeholder="Description" value={catForm.description} onChange={(e) => setCatForm({ ...catForm, description: e.target.value })} /></div>
              <div className="mb-3"><input type="number" className="form-control form-control-sm" placeholder="Display order" value={catForm.displayOrder} onChange={(e) => setCatForm({ ...catForm, displayOrder: e.target.value })} /></div>
              <button type="submit" className="btn btn-outline-dark btn-sm">Add Category</button>
            </form>

            <form className="nh-surface p-4" onSubmit={handleCreateSkill}>
              <h3 className="h5 nh-serif mb-3">Create Skill</h3>
              <div className="mb-2">
                <select required className="form-select form-select-sm" value={skillForm.categoryId} onChange={(e) => setSkillForm({ ...skillForm, categoryId: e.target.value })}>
                  <option value="">Select category...</option>
                  {categories.map((c) => <option key={c.categoryId} value={c.categoryId}>{c.name}</option>)}
                </select>
              </div>
              <div className="mb-2"><input required className="form-control form-control-sm" placeholder="Skill name" value={skillForm.name} onChange={(e) => setSkillForm({ ...skillForm, name: e.target.value })} /></div>
              <div className="mb-3"><textarea className="form-control form-control-sm" rows={2} placeholder="Description" value={skillForm.description} onChange={(e) => setSkillForm({ ...skillForm, description: e.target.value })} /></div>
              <button type="submit" className="btn btn-primary btn-sm">Add Skill</button>
            </form>
          </div>
          <div className="col-lg-8">
            <div className="nh-surface p-0 overflow-hidden">
              <div className="p-3 nh-hairline-b"><h3 className="h5 nh-serif mb-0">Master Skills ({skills.length})</h3></div>
              <div className="table-responsive">
                <table className="table nh-table mb-0">
                  <thead><tr><th>Skill</th><th>Category</th><th className="text-end">Action</th></tr></thead>
                  <tbody>
                    {skills.map((s) => (
                      <tr key={s.skillId}>
                        <td className="fw-semibold">{s.name}</td>
                        <td className="small text-muted">{s.categoryName}</td>
                        <td className="text-end">
                          <button type="button" className="btn btn-sm btn-ghost text-danger" onClick={() => setConfirmDelete({ label: s.name, endpoint: `/admin/skills/${s.skillId}` })}>
                            <Trash2 size={14} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      )}

      {!loading && !error && tab === 'dependencies' && (
        <div className="row g-4">
          <div className="col-lg-4">
            <form className="nh-surface p-4" onSubmit={handleCreateDependency}>
              <h3 className="h5 nh-serif mb-3">Add Prerequisite Edge</h3>
              <p className="small text-muted">Self-dependencies, duplicate edges, and circular cycles are rejected by the Java graph validator.</p>
              <div className="mb-2">
                <label className="form-label small fw-semibold">Prerequisite Skill</label>
                <select required className="form-select form-select-sm" value={depForm.prerequisiteId} onChange={(e) => setDepForm({ ...depForm, prerequisiteId: e.target.value })}>
                  <option value="">Choose prerequisite...</option>
                  {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                </select>
              </div>
              <div className="mb-2">
                <label className="form-label small fw-semibold">Target Skill</label>
                <select required className="form-select form-select-sm" value={depForm.skillId} onChange={(e) => setDepForm({ ...depForm, skillId: e.target.value })}>
                  <option value="">Choose target skill...</option>
                  {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                </select>
              </div>
              <div className="mb-2">
                <select className="form-select form-select-sm" value={depForm.strength} onChange={(e) => setDepForm({ ...depForm, strength: e.target.value })}>
                  <option value="REQUIRED">REQUIRED</option><option value="RECOMMENDED">RECOMMENDED</option>
                </select>
              </div>
              <div className="mb-3"><input className="form-control form-control-sm" placeholder="Rationale" value={depForm.rationale} onChange={(e) => setDepForm({ ...depForm, rationale: e.target.value })} /></div>
              <button type="submit" className="btn btn-primary btn-sm">Add Dependency</button>
            </form>
          </div>
          <div className="col-lg-8">
            <div className="nh-surface p-0 overflow-hidden">
              <div className="p-3 nh-hairline-b"><h3 className="h5 nh-serif mb-0">Existing Dependencies ({deps.length})</h3></div>
              <div className="table-responsive">
                <table className="table nh-table mb-0">
                  <thead><tr><th>Prerequisite</th><th>Target</th><th>Strength</th><th className="text-end">Action</th></tr></thead>
                  <tbody>
                    {deps.map((d) => (
                      <tr key={d.dependencyId}>
                        <td className="fw-semibold">{d.prerequisiteName}</td>
                        <td>{d.skillName}</td>
                        <td><StatusLabel value={d.strength} /></td>
                        <td className="text-end">
                          <button type="button" className="btn btn-sm btn-ghost text-danger" onClick={() => setConfirmDelete({ label: 'dependency edge', endpoint: `/admin/dependencies/${d.dependencyId}` })}>
                            <Trash2 size={14} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      )}

      {!loading && !error && tab === 'questions' && (
        <div className="row g-4">
          <div className="col-lg-6">
            <form className="nh-surface p-4" onSubmit={handleCreateMcq}>
              <h3 className="h5 nh-serif mb-3">Add MCQ Question</h3>
              <div className="row g-2 mb-2">
                <div className="col-6">
                  <select required className="form-select form-select-sm" value={mcqForm.assessmentId} onChange={(e) => setMcqForm({ ...mcqForm, assessmentId: e.target.value })}>
                    <option value="">Assessment...</option>
                    {assessments.map((a) => <option key={a.assessmentId} value={a.assessmentId}>{a.title}</option>)}
                  </select>
                </div>
                <div className="col-6">
                  <select required className="form-select form-select-sm" value={mcqForm.skillId} onChange={(e) => setMcqForm({ ...mcqForm, skillId: e.target.value })}>
                    <option value="">Skill...</option>
                    {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                  </select>
                </div>
              </div>
              <div className="row g-2 mb-2">
                <div className="col-6"><input className="form-control form-control-sm" placeholder="Topic" value={mcqForm.topic} onChange={(e) => setMcqForm({ ...mcqForm, topic: e.target.value })} /></div>
                <div className="col-6">
                  <select className="form-select form-select-sm" value={mcqForm.difficulty} onChange={(e) => setMcqForm({ ...mcqForm, difficulty: e.target.value })}>
                    <option value="BEGINNER">BEGINNER</option><option value="INTERMEDIATE">INTERMEDIATE</option><option value="ADVANCED">ADVANCED</option>
                  </select>
                </div>
              </div>
              <div className="mb-2"><textarea required className="form-control form-control-sm" rows={2} placeholder="Question text" value={mcqForm.questionText} onChange={(e) => setMcqForm({ ...mcqForm, questionText: e.target.value })} /></div>
              <div className="row g-2 mb-2">
                <div className="col-6"><input required className="form-control form-control-sm" placeholder="Option A" value={mcqForm.optA} onChange={(e) => setMcqForm({ ...mcqForm, optA: e.target.value })} /></div>
                <div className="col-6"><input required className="form-control form-control-sm" placeholder="Option B" value={mcqForm.optB} onChange={(e) => setMcqForm({ ...mcqForm, optB: e.target.value })} /></div>
                <div className="col-6"><input required className="form-control form-control-sm" placeholder="Option C" value={mcqForm.optC} onChange={(e) => setMcqForm({ ...mcqForm, optC: e.target.value })} /></div>
                <div className="col-6"><input required className="form-control form-control-sm" placeholder="Option D" value={mcqForm.optD} onChange={(e) => setMcqForm({ ...mcqForm, optD: e.target.value })} /></div>
              </div>
              <div className="row g-2 mb-3">
                <div className="col-4">
                  <select className="form-select form-select-sm" value={mcqForm.correct} onChange={(e) => setMcqForm({ ...mcqForm, correct: e.target.value })}>
                    <option value="A">Correct: A</option><option value="B">Correct: B</option><option value="C">Correct: C</option><option value="D">Correct: D</option>
                  </select>
                </div>
                <div className="col-8"><input className="form-control form-control-sm" placeholder="Explanation (shown after submit)" value={mcqForm.explanation} onChange={(e) => setMcqForm({ ...mcqForm, explanation: e.target.value })} /></div>
              </div>
              <button type="submit" className="btn btn-primary btn-sm">Add MCQ Question</button>
            </form>
          </div>

          <div className="col-lg-6">
            <form className="nh-surface p-4" onSubmit={handleCreateInterview}>
              <h3 className="h5 nh-serif mb-3">Add Interview Question</h3>
              <div className="row g-2 mb-2">
                <div className="col-6">
                  <select className="form-select form-select-sm" value={interviewForm.roleId} onChange={(e) => setInterviewForm({ ...interviewForm, roleId: e.target.value })}>
                    <option value="">General (all roles)</option>
                    {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name}</option>)}
                  </select>
                </div>
                <div className="col-6">
                  <select required className="form-select form-select-sm" value={interviewForm.skillId} onChange={(e) => setInterviewForm({ ...interviewForm, skillId: e.target.value })}>
                    <option value="">Skill...</option>
                    {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                  </select>
                </div>
              </div>
              <div className="row g-2 mb-2">
                <div className="col-6"><input className="form-control form-control-sm" placeholder="Topic" value={interviewForm.topic} onChange={(e) => setInterviewForm({ ...interviewForm, topic: e.target.value })} /></div>
                <div className="col-6">
                  <select className="form-select form-select-sm" value={interviewForm.difficulty} onChange={(e) => setInterviewForm({ ...interviewForm, difficulty: e.target.value })}>
                    <option value="BEGINNER">BEGINNER</option><option value="INTERMEDIATE">INTERMEDIATE</option><option value="ADVANCED">ADVANCED</option>
                  </select>
                </div>
              </div>
              <div className="mb-2"><textarea required className="form-control form-control-sm" rows={3} placeholder="Interview question" value={interviewForm.questionText} onChange={(e) => setInterviewForm({ ...interviewForm, questionText: e.target.value })} /></div>
              <div className="mb-3"><textarea className="form-control form-control-sm" rows={3} placeholder="Model answer guide" value={interviewForm.answerGuide} onChange={(e) => setInterviewForm({ ...interviewForm, answerGuide: e.target.value })} /></div>
              <button type="submit" className="btn btn-primary btn-sm">Add Interview Question</button>
            </form>
          </div>
        </div>
      )}

      {!loading && !error && tab === 'resources' && (
        <div className="row g-4">
          <div className="col-lg-4">
            <form className="nh-surface p-4" onSubmit={handleCreateResource}>
              <h3 className="h5 nh-serif mb-3">Add Learning Resource</h3>
              <div className="mb-2">
                <select required className="form-select form-select-sm" value={resourceForm.skillId} onChange={(e) => setResourceForm({ ...resourceForm, skillId: e.target.value })}>
                  <option value="">Skill...</option>
                  {skills.map((s) => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}
                </select>
              </div>
              <div className="mb-2"><input required className="form-control form-control-sm" placeholder="Title" value={resourceForm.title} onChange={(e) => setResourceForm({ ...resourceForm, title: e.target.value })} /></div>
              <div className="mb-2"><input required type="url" className="form-control form-control-sm" placeholder="https://official-docs..." value={resourceForm.resourceUrl} onChange={(e) => setResourceForm({ ...resourceForm, resourceUrl: e.target.value })} /></div>
              <div className="row g-2 mb-2">
                <div className="col-6"><input className="form-control form-control-sm" placeholder="Provider" value={resourceForm.provider} onChange={(e) => setResourceForm({ ...resourceForm, provider: e.target.value })} /></div>
                <div className="col-6"><input className="form-control form-control-sm" placeholder="Category" value={resourceForm.category} onChange={(e) => setResourceForm({ ...resourceForm, category: e.target.value })} /></div>
              </div>
              <div className="row g-2 mb-2">
                <div className="col-6">
                  <select className="form-select form-select-sm" value={resourceForm.difficulty} onChange={(e) => setResourceForm({ ...resourceForm, difficulty: e.target.value })}>
                    <option value="BEGINNER">BEGINNER</option><option value="INTERMEDIATE">INTERMEDIATE</option><option value="ADVANCED">ADVANCED</option>
                  </select>
                </div>
                <div className="col-6"><input type="number" step="0.5" min="0.5" className="form-control form-control-sm" placeholder="Hours" value={resourceForm.estimatedHours} onChange={(e) => setResourceForm({ ...resourceForm, estimatedHours: e.target.value })} /></div>
              </div>
              <div className="mb-3"><textarea className="form-control form-control-sm" rows={2} placeholder="Description" value={resourceForm.description} onChange={(e) => setResourceForm({ ...resourceForm, description: e.target.value })} /></div>
              <button type="submit" className="btn btn-primary btn-sm">Add Resource</button>
            </form>
          </div>
          <div className="col-lg-8">
            <div className="nh-surface p-0 overflow-hidden">
              <div className="p-3 nh-hairline-b"><h3 className="h5 nh-serif mb-0">Official Resources ({resources.length})</h3></div>
              <div className="table-responsive">
                <table className="table nh-table mb-0">
                  <thead><tr><th>Title</th><th>Skill</th><th>Provider</th><th className="text-end">Action</th></tr></thead>
                  <tbody>
                    {resources.map((r) => (
                      <tr key={r.resourceId}>
                        <td className="fw-semibold">{r.title}</td>
                        <td className="small text-muted">{r.skillName}</td>
                        <td className="small">{r.provider}</td>
                        <td className="text-end">
                          <button type="button" className="btn btn-sm btn-ghost text-danger" onClick={() => setConfirmDelete({ label: r.title, endpoint: `/admin/resources/${r.resourceId}` })}>
                            <Trash2 size={14} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      )}

      {!loading && !error && tab === 'evidence' && (
        <div>
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h2 className="h5 nh-serif mb-0">Evidence Review Queue</h2>
            <select className="form-select form-select-sm" style={{ maxWidth: 180 }} value={evidenceFilter} onChange={(e) => setEvidenceFilter(e.target.value)}>
              <option value="PENDING">Pending</option>
              <option value="APPROVED">Approved</option>
              <option value="REJECTED">Rejected</option>
              <option value="">All</option>
            </select>
          </div>
          {evidenceQueue.length === 0 ? (
            <EmptyState title="No evidence records" description="No submissions match the selected review filter." />
          ) : (
            <div className="d-flex flex-column gap-3">
              {evidenceQueue.map((ev) => (
                <div key={ev.evidenceId} className="nh-surface p-4">
                  <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                    <div>
                      <div className="fw-semibold">{ev.title}</div>
                      <div className="small text-muted">{ev.userName || ev.userEmail} · {ev.skillName} · {ev.evidenceType}</div>
                    </div>
                    <StatusLabel value={ev.status} />
                  </div>
                  <p className="small text-muted mb-2">{ev.description}</p>
                  <div className="small mb-3"><a href={ev.evidenceUrl} target="_blank" rel="noreferrer">{ev.evidenceUrl}</a></div>
                  {ev.status === 'PENDING' && (
                    <div className="row g-2 align-items-center">
                      <div className="col-md-7">
                        <input
                          className="form-control form-control-sm"
                          placeholder="Reviewer notes (optional)"
                          value={reviewNotes[ev.evidenceId] || ''}
                          onChange={(e) => setReviewNotes({ ...reviewNotes, [ev.evidenceId]: e.target.value })}
                        />
                      </div>
                      <div className="col-md-5 d-flex gap-2 justify-content-md-end">
                        <button type="button" className="btn btn-primary btn-sm" onClick={() => void handleReviewEvidence(ev.evidenceId, 'APPROVED')}>Approve</button>
                        <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => void handleReviewEvidence(ev.evidenceId, 'REJECTED')}>Reject</button>
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {!loading && !error && tab === 'audit' && (
        <div className="nh-surface p-0 overflow-hidden">
          <div className="p-3 nh-hairline-b"><h2 className="h5 nh-serif mb-0">Recent Administrative Audit Logs</h2></div>
          {auditLogs.length === 0 ? (
            <div className="p-4 text-center text-muted small">No administrative actions recorded yet.</div>
          ) : (
            <div className="table-responsive">
              <table className="table nh-table mb-0">
                <thead><tr><th>Timestamp</th><th>Actor</th><th>Action</th><th>Entity</th><th>Summary</th></tr></thead>
                <tbody>
                  {auditLogs.map((log) => (
                    <tr key={log.auditId}>
                      <td className="small nh-num text-muted">{log.createdAt ? new Date(log.createdAt).toLocaleString() : '—'}</td>
                      <td className="small">{log.actorEmail || 'system'}</td>
                      <td className="small nh-mono">{log.actionType}</td>
                      <td className="small text-muted">{log.entityType}{log.entityId ? ` #${log.entityId}` : ''}</td>
                      <td className="small">{log.summary}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      <ConfirmDialog
        open={Boolean(confirmDelete)}
        title="Confirm deletion"
        message={`Delete "${confirmDelete?.label ?? ''}" permanently from Oracle?`}
        confirmLabel="Delete"
        onConfirm={() => void executeConfirmDelete()}
        onCancel={() => setConfirmDelete(null)}
      />
    </WorkspaceLayout>
  );
}
