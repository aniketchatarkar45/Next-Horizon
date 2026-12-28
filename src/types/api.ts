export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T | null;
  errors: Record<string, string> | string | null;
}

export interface UserProfile {
  userId: number;
  email: string;
  role: 'USER' | 'ADMIN';
  fullName: string;
  phone?: string | null;
  location?: string | null;
  qualification?: string | null;
  collegeUniversity?: string | null;
  graduationYear?: number | null;
  bio?: string | null;
  avatarUrl?: string | null;
  githubUrl?: string | null;
  linkedinUrl?: string | null;
  portfolioUrl?: string | null;
  targetRoleId?: number | null;
  targetRoleName?: string | null;
  createdAt?: string | null;
}

export interface JobRole {
  roleId: number;
  name: string;
  category: string;
  experienceLevel: string;
  description: string;
  status: string;
  currentVersion: number;
  selectedVersion?: number;
  activeSkillCount?: number;
  totalWeight?: number;
  skills?: RoleSkillMapping[];
  versions?: RoleVersion[];
}

export interface RoleSkillMapping {
  mappingId: number;
  skillId: number;
  skillName: string;
  categoryName: string;
  requiredLevel: number;
  weight: number;
  importance: 'CRITICAL' | 'CORE' | 'OPTIONAL';
  roleVersion: number;
}

export interface RoleVersion {
  versionId: number;
  versionNumber: number;
  changeSummary: string;
  snapshotJson: string;
  createdAt?: string;
}

export interface SkillCategory {
  categoryId: number;
  name: string;
  description?: string;
  displayOrder: number;
}

export interface Skill {
  skillId: number;
  categoryId: number;
  categoryName: string;
  name: string;
  description?: string;
  maxProficiency: number;
}

export interface SkillDependency {
  dependencyId: number;
  skillId: number;
  skillName: string;
  prerequisiteId: number;
  prerequisiteName: string;
  strength: string;
  rationale?: string;
}

export interface Assessment {
  assessmentId: number;
  title: string;
  roleId?: number | null;
  roleName?: string | null;
  skillId?: number | null;
  skillName?: string | null;
  topic: string;
  difficulty: string;
  timeLimitMinutes: number;
  passingPercent: number;
  description?: string;
  questionCount: number;
  bestScore?: number | null;
}

export interface McqOption {
  optionId: number;
  optionLabel: string;
  optionText: string;
}

export interface McqQuestion {
  questionId: number;
  skillId: number;
  skillName: string;
  topic: string;
  difficulty: string;
  questionText: string;
  marks: number;
  options: McqOption[];
}

export interface AssessmentAttemptStart {
  attemptId: number;
  assessmentId: number;
  title: string;
  timeLimitMinutes: number;
  passingPercent: number;
  expiresAt: string;
  questions: McqQuestion[];
}

export interface AssessmentReviewItem {
  questionId: number;
  questionText: string;
  selectedOptionId?: number | null;
  correctOptionId: number;
  correctOptionLabel: string;
  correctOptionText: string;
  correct: boolean;
  explanation?: string;
}

export interface AssessmentResult {
  attemptId: number;
  totalQuestions: number;
  correctCount: number;
  scorePercent: number;
  review: AssessmentReviewItem[];
}

export interface AssessmentHistoryItem {
  attemptId: number;
  assessmentId: number;
  title: string;
  status: string;
  totalQuestions: number;
  correctCount: number;
  scorePercent: number;
  startedAt: string;
  submittedAt?: string | null;
}

export interface InterviewQuestion {
  interviewQId: number;
  roleId?: number | null;
  roleName?: string | null;
  skillId: number;
  skillName: string;
  topic: string;
  difficulty: string;
  questionText: string;
  answerGuide?: string;
}

export interface GapItem {
  skillId: number;
  skillName: string;
  categoryName: string;
  requiredLevel: number;
  userProficiency: number | null;
  unassessed: boolean;
  confirmedZero: boolean;
  gap: number;
  weight: number;
  importance: string;
  status: 'COMPLETED' | 'MISSING_UNASSESSED' | 'CONFIRMED_ZERO' | 'PARTIAL_GAP';
  verified: boolean;
  priorityScore: number;
  priorityLevel: 'HIGH' | 'MEDIUM' | 'LOW' | 'MET';
  rationale: string;
}

export interface AnalysisSummary {
  roleId: number;
  roleName: string;
  roleVersion: number;
  basis: string;
  noActiveRequirements: boolean;
  message: string;
  totalWeight: number;
  readinessPercent: number;
  coveragePercent: number;
  strongCount: number;
  weakCount: number;
  missingCount: number;
  completedCount: number;
  items: GapItem[];
  snapshotId?: number;
}

export interface RealityCheckRow {
  skillId: number;
  skillName: string;
  categoryName: string;
  claimedLevel: number | null;
  assessedLevel: number | null;
  verified: boolean;
  alignment: string;
}

export interface LearningResource {
  resourceId: number;
  skillId: number;
  skillName: string;
  category: string;
  title: string;
  provider: string;
  resourceUrl: string;
  difficulty: string;
  estimatedHours: number;
  description?: string;
}

export interface RoadmapTask {
  taskId: number;
  skillId: number;
  skillName: string;
  resourceId?: number | null;
  resourceTitle?: string | null;
  resourceUrl?: string | null;
  title: string;
  description?: string;
  priority: 'HIGH' | 'MEDIUM' | 'LOW';
  estimatedHours: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';
  progressPercent: number;
  sortOrder: number;
  dueDate?: string | null;
}

export interface Roadmap {
  roadmapId: number;
  roleId: number;
  roleName: string;
  roleVersion: number;
  title: string;
  objective?: string;
  progressPercent: number;
  createdAt?: string;
  tasks: RoadmapTask[];
}

export interface SkillEvidence {
  evidenceId: number;
  userId?: number;
  userEmail?: string;
  userName?: string;
  skillId: number;
  skillName: string;
  evidenceType: string;
  title: string;
  evidenceUrl: string;
  description: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  reviewNotes?: string | null;
  reviewedAt?: string | null;
  createdAt?: string;
}

export interface JdExtractionResult {
  matchedSkills: Array<{ skillId: number; skillName: string; categoryName: string; matchedTerms: string[] }>;
  unrecognizedKeywords: string[];
  method: string;
}

export interface JdSavedAnalysis {
  analysisId: number;
  jobTitle: string;
  companyName?: string | null;
  matchCount: number;
  matchedSkillsJson: string;
  unrecognizedJson: string;
  createdAt: string;
}

export interface ReadinessSnapshot {
  snapshotId: number;
  roleId: number;
  roleName: string;
  roleVersion: number;
  readinessPercent: number;
  coveragePercent: number;
  strongCount: number;
  weakCount: number;
  missingCount: number;
  totalWeight: number;
  basis: string;
  capturedAt: string;
}

export interface JobApplication {
  applicationId: number;
  companyName: string;
  jobTitle: string;
  jobUrl?: string | null;
  location?: string | null;
  applicationDate: string;
  interviewDate?: string | null;
  status: 'APPLIED' | 'SHORTLISTED' | 'INTERVIEW' | 'SELECTED' | 'REJECTED' | 'WITHDRAWN';
  salaryRange?: string | null;
  notes?: string | null;
}

export interface ApplicationInsights {
  total: number;
  shortlisted: number;
  interviews: number;
  selected: number;
  interviewRatePercent: number;
  selectionRatePercent: number;
  byStatus: Record<string, number>;
  monthlyActivity: Array<{ month: string; applications: number; interviews: number }>;
}

export interface PagedResult<T> {
  items: T[];
  total: number;
  page: number;
  pageSize: number;
}
