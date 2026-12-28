import { useEffect, useState } from 'react';
import { WorkspaceLayout } from '../components/AppShell';
import { EmptyState, ErrorBanner, LoadingState, StatusLabel } from '../components/StateViews';
import { useToast } from '../context/ToastContext';
import { apiRequest } from '../services/api';
import type { Assessment, AssessmentAttemptStart, AssessmentHistoryItem, AssessmentResult } from '../types/api';

export function AssessmentsPage() {
  const { notify } = useToast();
  const [assessments, setAssessments] = useState<Assessment[]>([]);
  const [history, setHistory] = useState<AssessmentHistoryItem[]>([]);
  const [active, setActive] = useState<AssessmentAttemptStart | null>(null);
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [qIndex, setQIndex] = useState(0);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [result, setResult] = useState<AssessmentResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const [list, hist] = await Promise.all([
        apiRequest<Assessment[]>('/assessments'),
        apiRequest<AssessmentHistoryItem[]>('/assessments/history'),
      ]);
      setAssessments(list);
      setHistory(hist);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load assessments.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  useEffect(() => {
    if (!active) return;
    const timer = window.setInterval(() => {
      const diff = Math.max(0, Math.floor((new Date(active.expiresAt).getTime() - Date.now()) / 1000));
      setSecondsLeft(diff);
      if (diff === 0) window.clearInterval(timer);
    }, 1000);
    return () => window.clearInterval(timer);
  }, [active]);

  const startQuiz = async (assessmentId: number) => {
    setResult(null); setError(null);
    try {
      const started = await apiRequest<AssessmentAttemptStart>(`/assessments/${assessmentId}/start`, { method: 'POST' });
      setActive(started);
      setAnswers({});
      setQIndex(0);
      setSecondsLeft(started.timeLimitMinutes * 60);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Could not start assessment.', 'error');
    }
  };

  const submitQuiz = async () => {
    if (!active || submitting) return;
    setSubmitting(true);
    try {
      const res = await apiRequest<AssessmentResult>(`/assessments/attempts/${active.attemptId}/submit`, {
        method: 'POST',
        body: { answers },
      });
      setResult(res);
      setActive(null);
      notify(`Graded: ${res.scorePercent}% (${res.correctCount}/${res.totalQuestions}).`, 'success');
      void load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Submission failed.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const fmtTime = (s: number) => `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;

  if (active) {
    const q = active.questions[qIndex];
    return (
      <WorkspaceLayout
        title={active.title}
        breadcrumb="Module 5 · Timed Assessment"
        actions={<span className="nh-mono fw-semibold">{fmtTime(secondsLeft)}</span>}
      >
        <div className="nh-surface p-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3 pb-3 nh-hairline-b">
            <span className="nh-meta">
              <span>Question {qIndex + 1} of {active.questions.length}</span>
              <span className="nh-meta-sep">·</span>
              <span>{q.skillName}</span>
              <span className="nh-meta-sep">·</span>
              <span>{q.difficulty}</span>
            </span>
            <span className="small text-muted">Answer keys stay protected on the server until submission.</span>
          </div>

          <h2 className="h5 mb-4" style={{ fontFamily: 'var(--nh-font-body)' }}>{q.questionText}</h2>
          <div className="d-flex flex-column gap-2 mb-4">
            {q.options.map((opt) => {
              const selected = answers[q.questionId] === opt.optionId;
              return (
                <button
                  key={opt.optionId}
                  type="button"
                  onClick={() => setAnswers({ ...answers, [q.questionId]: opt.optionId })}
                  className={`text-start p-3 rounded border ${selected ? 'border-dark bg-white fw-semibold' : 'bg-transparent'}`}
                  style={{ borderColor: selected ? 'var(--nh-accent)' : 'var(--nh-border)' }}
                >
                  <span className="nh-mono me-2">{opt.optionLabel}.</span>{opt.optionText}
                </button>
              );
            })}
          </div>

          <div className="d-flex flex-wrap gap-2 justify-content-between align-items-center pt-3 nh-hairline-t">
            <div className="d-flex gap-1 flex-wrap">
              {active.questions.map((item, idx) => (
                <button
                  key={item.questionId}
                  type="button"
                  className={`btn btn-sm nh-num ${idx === qIndex ? 'btn-primary' : answers[item.questionId] ? 'btn-dark' : 'btn-outline-dark'}`}
                  onClick={() => setQIndex(idx)}
                >
                  {idx + 1}
                </button>
              ))}
            </div>
            <div className="d-flex gap-2">
              <button type="button" className="btn btn-outline-dark btn-sm" disabled={qIndex === 0} onClick={() => setQIndex(qIndex - 1)}>Previous</button>
              {qIndex < active.questions.length - 1 ? (
                <button type="button" className="btn btn-primary btn-sm" onClick={() => setQIndex(qIndex + 1)}>Next</button>
              ) : (
                <button type="button" className="btn btn-primary btn-sm" onClick={submitQuiz} disabled={submitting}>
                  {submitting ? 'Grading...' : 'Submit Assessment'}
                </button>
              )}
            </div>
          </div>
        </div>
      </WorkspaceLayout>
    );
  }

  return (
    <WorkspaceLayout title="Skill Assessment Engine" breadcrumb="Module 5 · MCQ Assessments">
      {result && (
        <div className="nh-surface p-4 mb-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center mb-3">
            <div>
              <div className="nh-status nh-status-success mb-1">Assessment Graded</div>
              <h2 className="h4 mb-0 nh-num">{result.scorePercent}% — {result.correctCount} / {result.totalQuestions} correct</h2>
            </div>
            <button type="button" className="btn btn-outline-dark btn-sm" onClick={() => setResult(null)}>Dismiss Review</button>
          </div>
          <div className="d-flex flex-column gap-2">
            {result.review.map((r, i) => (
              <div key={r.questionId} className="py-2 nh-hairline-t small">
                <div className="fw-semibold mb-1">{i + 1}. {r.questionText}</div>
                <div className={r.correct ? 'nh-status-success' : 'nh-status-danger'}>
                  {r.correct ? 'Correct' : `Incorrect — Answer: ${r.correctOptionLabel}. ${r.correctOptionText}`}
                </div>
                {r.explanation && <div className="text-muted mt-1">{r.explanation}</div>}
              </div>
            ))}
          </div>
        </div>
      )}

      {loading && <LoadingState rows={5} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && (
        <>
          <div className="row g-3 mb-4">
            {assessments.map((a) => (
              <div className="col-md-6 col-xl-4" key={a.assessmentId}>
                <div className="nh-surface p-4 h-100 d-flex flex-column">
                  <div className="nh-meta mb-2">
                    <span>{a.difficulty}</span>
                    <span className="nh-meta-sep">·</span>
                    <span className="nh-num">{a.questionCount} questions</span>
                    <span className="nh-meta-sep">·</span>
                    <span className="nh-num">{a.timeLimitMinutes} min</span>
                  </div>
                  <h2 className="h5 mb-2">{a.title}</h2>
                  <p className="small text-muted flex-grow-1">{a.description}</p>
                  <div className="d-flex justify-content-between align-items-center pt-3 nh-hairline-t">
                    <span className="nh-mono small text-muted">
                      Best: {a.bestScore != null ? `${a.bestScore}%` : '—'}
                    </span>
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => startQuiz(a.assessmentId)}>
                      {a.bestScore != null ? 'Retake' : 'Start Assessment'}
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>

          <div className="nh-surface p-4">
            <h3 className="h5 mb-3">Attempt History</h3>
            {history.length === 0 ? (
              <EmptyState title="No attempts yet" description="Complete any assessment above to track score progression and unlock gap calculations." />
            ) : (
              <div className="table-responsive">
                <table className="table align-middle">
                  <thead><tr><th>Assessment</th><th>Status</th><th className="text-end">Score</th><th>Date</th></tr></thead>
                  <tbody>
                    {history.map((h) => (
                      <tr key={h.attemptId}>
                        <td className="fw-medium">{h.title}</td>
                        <td><StatusLabel value={h.status} /></td>
                        <td className="text-end nh-num">{h.scorePercent}% ({h.correctCount}/{h.totalQuestions})</td>
                        <td className="small text-muted nh-num">{new Date(h.startedAt).toLocaleDateString()}</td>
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

export function InterviewBankPage() {
  const [questions, setQuestions] = useState<Array<{ interviewQId: number; roleName?: string; skillName: string; topic: string; difficulty: string; questionText: string; answerGuide?: string }>>([]);
  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [expanded, setExpanded] = useState<Record<number, boolean>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const p = new URLSearchParams();
      if (search.trim()) p.set('search', search.trim());
      if (difficulty) p.set('difficulty', difficulty);
      setQuestions(await apiRequest(`/assessments/interviews${p.toString() ? `?${p}` : ''}`));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load interview question bank.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [difficulty]);

  return (
    <WorkspaceLayout title="Interview Question Bank" breadcrumb="Module 5 · 80 Technical Questions">
      <div className="nh-surface p-3 mb-4 d-flex flex-wrap gap-2 align-items-end">
        <div>
          <label className="form-label small mb-1" htmlFor="iq-s">Search</label>
          <input id="iq-s" className="form-control form-control-sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="JDBC, Hooks, Spark, Docker..." />
        </div>
        <div>
          <label className="form-label small mb-1" htmlFor="iq-d">Difficulty</label>
          <select id="iq-d" className="form-select form-select-sm" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
            <option value="">All levels</option>
            <option value="BEGINNER">Beginner</option>
            <option value="INTERMEDIATE">Intermediate</option>
            <option value="ADVANCED">Advanced</option>
          </select>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={load}>Filter</button>
      </div>

      {loading && <LoadingState rows={6} />}
      {!loading && error && <ErrorBanner message={error} onRetry={load} />}
      {!loading && !error && (
        <div className="d-flex flex-column gap-2">
          {questions.map((q) => (
            <div key={q.interviewQId} className="nh-surface p-3">
              <div className="d-flex flex-wrap justify-content-between gap-2 mb-1">
                <span className="nh-meta">
                  <span>{q.roleName || 'General'}</span>
                  <span className="nh-meta-sep">·</span>
                  <span>{q.skillName}</span>
                  <span className="nh-meta-sep">·</span>
                  <span>{q.topic}</span>
                  <span className="nh-meta-sep">·</span>
                  <StatusLabel value={q.difficulty} />
                </span>
                <button type="button" className="btn btn-link btn-sm p-0 text-decoration-none" onClick={() => setExpanded({ ...expanded, [q.interviewQId]: !expanded[q.interviewQId] })}>
                  {expanded[q.interviewQId] ? 'Hide guide' : 'Show guide'}
                </button>
              </div>
              <div className="fw-medium">{q.questionText}</div>
              {expanded[q.interviewQId] && q.answerGuide && (
                <div className="small text-muted mt-2 pt-2 nh-hairline-t">{q.answerGuide}</div>
              )}
            </div>
          ))}
        </div>
      )}
    </WorkspaceLayout>
  );
}
