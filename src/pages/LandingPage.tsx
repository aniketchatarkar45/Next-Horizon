import { Link } from 'react-router-dom';
import { ArrowRight, BookOpen, Compass, ShieldCheck, Target } from 'lucide-react';
import { PublicHeader } from '../components/AppShell';
import { BrandLogo } from '../components/BrandLogo';

const TRACKS = [
  {
    index: '01',
    name: 'Java Full Stack Developer',
    focus: 'Java 25 · Servlet 4.0 · JDBC · Oracle SQL · React.js',
    summary: 'End-to-end layered web engineering with secure HttpSession workflows and Maven WAR deployment.',
  },
  {
    index: '02',
    name: 'Frontend Engineer',
    focus: 'HTML5 · CSS3 · Bootstrap 5 · JavaScript · TypeScript · Chart.js',
    summary: 'Accessible, responsive interfaces grounded in semantic markup, clean API contracts, and honest charts.',
  },
  {
    index: '03',
    name: 'Backend Engineer',
    focus: 'REST APIs · Database Design · Automated Testing · Web Security',
    summary: 'Parameterized persistence, transaction boundaries, RBAC filtering, and resilient service layers.',
  },
  {
    index: '04',
    name: 'Data Engineer & Analyst',
    focus: 'Oracle SQL & PL/SQL · Python · ETL · Apache Spark',
    summary: 'Normalized schemas, idempotent pipelines, query tuning, and transparent analytical storytelling.',
  },
  {
    index: '05',
    name: 'DevOps Engineer',
    focus: 'Linux · Docker · CI/CD · Kubernetes · IaC · Monitoring',
    summary: 'Repeatable builds, container hardening, declarative infrastructure, and production observability.',
  },
];

const WORKFLOW_PILLARS = [
  {
    icon: Compass,
    title: 'Explore Versioned Roles',
    text: 'Compare job roles, skill weights, and immutable version diffs before investing a single study hour.',
  },
  {
    icon: Target,
    title: 'Formula-Driven Gap Analysis',
    text: 'Measure G = max(0, R − U) with zero-weight exclusions, unassessed vs. zero clarity, and unlock-aware priority.',
  },
  {
    icon: ShieldCheck,
    title: 'Reality Check & Verification',
    text: 'Separate self-claimed levels from server-graded MCQ results and admin-approved proof of learning.',
  },
  {
    icon: BookOpen,
    title: 'Roadmaps & Application Insights',
    text: 'Follow prerequisite-ordered study plans and analyze real job application patterns from Oracle records.',
  },
];

export function LandingPage() {
  return (
    <div className="d-flex flex-column min-vh-100" style={{ backgroundColor: 'var(--nh-ivory)' }}>
      <PublicHeader />

      {/* Split Editorial Hero */}
      <section className="py-5 nh-hairline-b">
        <div className="container-xl py-lg-4">
          <div className="row g-4 g-lg-5 align-items-stretch">
            <div className="col-lg-6 d-flex flex-column justify-content-center">
              <div className="nh-meta mb-3">
                <span>Job Readiness &amp; Skill Gap Analyzer</span>
                <span className="nh-meta-sep">·</span>
                <span>Java 25 &amp; Oracle 26ai</span>
              </div>
              <h1 className="display-4 fw-semibold mb-3" style={{ lineHeight: 1.08 }}>
                Discover Your Skills, Overcome Your Gaps, and Build a Better Future.
              </h1>
              <p className="text-muted mb-4 nh-measure" style={{ fontSize: '1.05rem', lineHeight: 1.65 }}>
                Next Horizon gives students and job seekers a transparent, database-backed workspace to benchmark technical proficiency, verify skills with real evidence, and prepare systematically for engineering roles.
              </p>
              <div className="d-flex flex-wrap gap-3 align-items-center">
                <Link to="/register" className="btn btn-primary px-4 py-2 d-inline-flex align-items-center gap-2">
                  Create Free Account <ArrowRight size={16} />
                </Link>
                <Link to="/roles" className="btn btn-outline-dark px-4 py-2">
                  Explore Job Roles
                </Link>
              </div>
            </div>

            <div className="col-lg-6">
              <div className="nh-media-frame h-100" style={{ minHeight: 340 }}>
                <img
                  src={`${import.meta.env.BASE_URL}src/assets/images/hero_editorial_study_1798289268952.jpg`}
                  alt="Sunlit architectural study desk with analytical notebook and laptop charts"
                  referrerPolicy="no-referrer"
                />
              </div>
            </div>
          </div>

          {/* 4-column Architectural Specification Row */}
          <div className="row g-3 mt-4 pt-4 nh-hairline-t">
            <div className="col-6 col-lg-3">
              <div className="nh-num h3 mb-0">18</div>
              <div className="small text-muted">Integrated Modules</div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="nh-num h3 mb-0">5</div>
              <div className="small text-muted">Versioned Role Tracks</div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="nh-num h3 mb-0">32+</div>
              <div className="small text-muted">MCQ Assessment Questions</div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="nh-num h3 mb-0">80</div>
              <div className="small text-muted">Interview Bank Questions</div>
            </div>
          </div>
        </div>
      </section>

      {/* How It Works */}
      <section className="py-5 nh-hairline-b" style={{ backgroundColor: 'var(--nh-paper)' }}>
        <div className="container-xl py-lg-3">
          <div className="row g-4 align-items-center mb-4">
            <div className="col-lg-7">
              <h2 className="h2 mb-2">Built on explicit math, not guesswork.</h2>
              <p className="text-muted mb-0 nh-measure">
                Every readiness score, skill priority ranking, prerequisite chain, and application chart runs on deterministic Java service rules backed by Oracle AI Database 26ai Free.
              </p>
            </div>
            <div className="col-lg-5 text-lg-end">
              <span className="nh-mono small px-3 py-2 d-inline-block nh-surface-muted">
                G = max(0, R − U) &nbsp;·&nbsp; R &gt; 0
              </span>
            </div>
          </div>

          <div className="row g-4">
            {WORKFLOW_PILLARS.map(({ icon: Icon, title, text }) => (
              <div className="col-md-6 col-lg-3" key={title}>
                <div className="nh-surface p-4 h-100" style={{ backgroundColor: 'var(--nh-ivory)' }}>
                  <Icon size={20} color="var(--nh-accent)" className="mb-3" strokeWidth={1.8} />
                  <h3 className="h6 fw-semibold mb-2" style={{ fontFamily: 'var(--nh-font-body)' }}>{title}</h3>
                  <p className="small text-muted mb-0">{text}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Curated Role Tracks */}
      <section className="py-5 nh-hairline-b">
        <div className="container-xl py-lg-3">
          <div className="row g-5 align-items-stretch">
            <div className="col-lg-5 d-flex flex-column justify-content-between">
              <div>
                <h2 className="h2 mb-2">Five structured engineering tracks</h2>
                <p className="text-muted mb-4">
                  Each track includes historical version snapshots, weighted skill mappings, prerequisite DAG dependencies, and curated external documentation.
                </p>
              </div>
              <div className="nh-media-frame" style={{ aspectRatio: '4 / 3' }}>
                <img
                  src={`${import.meta.env.BASE_URL}src/assets/images/editorial_workspace_craft_1798289269613.jpg`}
                  alt="Software engineering roadmap index cards and flow diagrams arranged on warm linen"
                  referrerPolicy="no-referrer"
                />
              </div>
            </div>
            <div className="col-lg-7">
              <div className="d-flex flex-column">
                {TRACKS.map((track) => (
                  <div key={track.index} className="py-3 nh-hairline-b d-flex gap-3 align-items-start">
                    <span className="nh-mono small text-muted pt-1">{track.index}.</span>
                    <div className="flex-grow-1">
                      <div className="d-flex flex-wrap justify-content-between gap-2 mb-1">
                        <h3 className="h5 mb-0">{track.name}</h3>
                        <Link to="/roles" className="small text-decoration-none fw-medium" style={{ color: 'var(--nh-accent)' }}>
                          View track
                        </Link>
                      </div>
                      <div className="nh-meta mb-1">{track.focus}</div>
                      <p className="small text-muted mb-0">{track.summary}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="py-4 mt-auto" style={{ backgroundColor: 'var(--nh-beige)' }}>
        <div className="container-xl d-flex flex-column flex-md-row align-items-center justify-content-between gap-3">
          <div className="d-flex align-items-center gap-3">
            <BrandLogo variant="light" size={24} />
            <span className="small text-muted">Job Readiness &amp; Skill Gap Analyzer</span>
          </div>
          <div className="nh-meta">
            <Link to="/roles" className="text-decoration-none text-muted">Roles</Link>
            <span className="nh-meta-sep">·</span>
            <Link to="/resources" className="text-decoration-none text-muted">Resources</Link>
            <span className="nh-meta-sep">·</span>
            <Link to="/interviews" className="text-decoration-none text-muted">Interviews</Link>
            <span className="nh-meta-sep">·</span>
            <Link to="/login" className="text-decoration-none text-muted">Sign In</Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
