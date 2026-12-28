import { useState, type ReactNode } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  BarChart3, BookOpen, Briefcase, CheckSquare, Compass, FileSearch,
  GitBranch, Layers, LayoutDashboard, LogOut, Menu, ShieldCheck,
  Target, TrendingUp, User, X, Award, Scale, HelpCircle,
} from 'lucide-react';
import { BrandLogo } from './BrandLogo';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function PublicHeader() {
  const { user } = useAuth();
  return (
    <header className="nh-topbar d-flex align-items-center">
      <div className="container-xl d-flex align-items-center justify-content-between gap-4">
        <Link to="/" className="text-decoration-none flex-shrink-0">
          <BrandLogo variant="light" size={28} />
        </Link>
        <nav className="d-none d-md-flex align-items-center gap-4" aria-label="Primary">
          <Link to="/roles" className="nh-nav-link">Job Roles</Link>
          <Link to="/resources" className="nh-nav-link">Resources</Link>
          <Link to="/interviews" className="nh-nav-link">Interview Bank</Link>
          <Link to="/setup-admin" className="nh-nav-link">Admin Setup</Link>
        </nav>
        <div className="flex-shrink-0">
          {user ? (
            <Link to="/dashboard" className="btn btn-primary btn-sm px-3">Open Workspace</Link>
          ) : (
            <Link to="/login" className="btn btn-primary btn-sm px-3">Sign In</Link>
          )}
        </div>
      </div>
    </header>
  );
}

const NAV_GROUPS = [
  {
    label: 'Overview',
    items: [
      { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
      { to: '/profile', label: 'Profile & Academics', icon: User },
    ],
  },
  {
    label: 'Skill Intelligence',
    items: [
      { to: '/roles', label: 'Job Role Explorer', icon: Compass },
      { to: '/skills', label: 'Skills Catalog', icon: Layers },
      { to: '/assessments', label: 'Assessments', icon: CheckSquare },
      { to: '/interviews', label: 'Interview Bank', icon: HelpCircle },
      { to: '/gap-analysis', label: 'Gap & Priority', icon: Target },
      { to: '/reality-check', label: 'Reality Check', icon: Scale },
    ],
  },
  {
    label: 'Career Planning',
    items: [
      { to: '/roadmaps', label: 'Learning Roadmap', icon: BookOpen },
      { to: '/resources', label: 'Learning Resources', icon: BookOpen },
      { to: '/evidence', label: 'Skill Evidence', icon: Award },
      { to: '/jd-extractor', label: 'JD Skill Extractor', icon: FileSearch },
      { to: '/readiness', label: 'Readiness Simulator', icon: TrendingUp },
      { to: '/dependencies', label: 'Dependency Map', icon: GitBranch },
    ],
  },
  {
    label: 'Job Search',
    items: [
      { to: '/applications', label: 'Applications', icon: Briefcase },
      { to: '/application-insights', label: 'Application Insights', icon: BarChart3 },
      { to: '/progress', label: 'Progress Analytics', icon: TrendingUp },
    ],
  },
];

export function WorkspaceLayout({
  title,
  breadcrumb,
  actions,
  children,
}: {
  title: string;
  breadcrumb?: string;
  actions?: ReactNode;
  children: ReactNode;
}) {
  const { user, logout } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [drawerOpen, setDrawerOpen] = useState(false);

  const handleLogout = async () => {
    await logout();
    notify('Signed out safely.', 'info');
    navigate('/');
  };

  return (
    <div className="nh-workspace">
      {drawerOpen && <div className="nh-sidebar-backdrop d-lg-none" onClick={() => setDrawerOpen(false)} />}
      <aside className={`nh-sidebar ${drawerOpen ? 'open' : ''}`} aria-label="Workspace Navigation">
        <div className="d-flex align-items-center justify-content-between px-3 py-3 nh-hairline-b">
          <Link to="/" className="text-decoration-none" onClick={() => setDrawerOpen(false)}>
            <BrandLogo variant="light" size={26} />
          </Link>
          <button type="button" className="btn btn-sm btn-ghost d-lg-none" aria-label="Close navigation" onClick={() => setDrawerOpen(false)}>
            <X size={18} />
          </button>
        </div>

        <div className="flex-grow-1 pb-3">
          {NAV_GROUPS.map((group) => (
            <div key={group.label}>
              <div className="nh-sidebar-group">{group.label}</div>
              {group.items.map(({ to, label, icon: Icon }) => (
                <NavLink
                  key={to}
                  to={to}
                  onClick={() => setDrawerOpen(false)}
                  className={({ isActive }) => `nh-side-link ${isActive ? 'active' : ''}`}
                >
                  <Icon size={16} strokeWidth={1.8} />
                  <span>{label}</span>
                </NavLink>
              ))}
            </div>
          ))}

          {user?.role === 'ADMIN' && (
            <div>
              <div className="nh-sidebar-group">Administration</div>
              <NavLink
                to="/admin"
                onClick={() => setDrawerOpen(false)}
                className={({ isActive }) => `nh-side-link ${isActive ? 'active' : ''}`}
              >
                <ShieldCheck size={16} strokeWidth={1.8} />
                <span>Admin Console</span>
              </NavLink>
            </div>
          )}
        </div>

        <div className="p-3 nh-hairline-t">
          <div className="small fw-semibold text-truncate">{user?.fullName || 'Account'}</div>
          <div className="nh-meta mb-2">
            <span className="text-truncate">{user?.email || 'Not signed in'}</span>
          </div>
          <div className="d-flex gap-2">
            <button type="button" className="btn btn-outline-dark btn-sm w-100 d-inline-flex align-items-center justify-content-center gap-1" onClick={handleLogout}>
              <LogOut size={14} /> Sign Out
            </button>
          </div>
        </div>
      </aside>

      <div className="nh-main-col">
        <header className="nh-ws-header">
          <div className="d-flex align-items-center gap-3 min-w-0">
            <button
              type="button"
              className="btn btn-sm btn-ghost d-lg-none"
              aria-label="Open navigation"
              onClick={() => setDrawerOpen(true)}
            >
              <Menu size={18} />
            </button>
            <div className="text-truncate">
              <div className="small text-muted" style={{ lineHeight: 1.1 }}>{breadcrumb || 'Next Horizon Workspace'}</div>
              <div className="fw-semibold text-truncate" style={{ fontSize: '0.96rem' }}>{title}</div>
            </div>
          </div>
          <div className="d-flex align-items-center gap-2 flex-shrink-0">{actions}</div>
        </header>

        <main className="nh-content flex-grow-1">
          {children}
        </main>
      </div>
    </div>
  );
}
