import React, { useState, useEffect, useMemo } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Users,
  CheckCircle2,
  Clock,
  FileCheck2,
  AlertCircle,
  BarChart3,
  CircleDashed,
  PenLine,
  ShieldAlert,
  ShieldCheck,
  Lock,
  Unlock,
  Trophy,
  Send,
  AlertTriangle,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { teacherService } from '../services/teacherService';
import AssessmentLeaderboard from '../components/AssessmentLeaderboard';
import {
  PortalShell,
  NotebookCard,
  NotebookTable,
  NotebookTableHead,
  NotebookTableRow,
  NotebookTableHeaderCell,
  NotebookTableCell,
  SearchInput,
  PaginationControls,
  EmptyState,
  Button,
  NotebookButton,
  NotebookBackButton,
} from '../components/NotebookPrimitives';

const STATUS_BADGE_MAP = {
  NOT_STARTED: {
    label: 'Not Started',
    icon: CircleDashed,
    classes:
      'bg-ink/5 text-ink-muted border-ink/20 dark:bg-chalkboard-surface dark:text-chalkboard-muted dark:border-chalkboard-borderSubtle',
  },
  IN_PROGRESS: {
    label: 'In Progress',
    icon: Clock,
    classes:
      'bg-highlighter-yellowSoft text-amber-900 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800',
  },
  NEEDS_GRADING: {
    label: 'Needs Grading',
    icon: PenLine,
    classes:
      'bg-blue-100 text-blue-900 border-blue-300 dark:bg-blue-950/60 dark:text-blue-200 dark:border-blue-800',
  },
  GRADED: {
    label: 'Graded',
    icon: CheckCircle2,
    classes:
      'bg-emerald-100 text-emerald-900 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800',
  },
};

export default function TeacherAssessmentSubmissions() {
  const { classId, assessmentId } = useParams();
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);

  const [releasing, setReleasing] = useState(false);
  const [releaseError, setReleaseError] = useState('');
  const [releaseSuccess, setReleaseSuccess] = useState('');
  const [showUngradedGuardModal, setShowUngradedGuardModal] = useState(false);

  const [showLeaderboardPreview, setShowLeaderboardPreview] = useState(false);
  const [leaderboardData, setLeaderboardData] = useState(null);
  const [leaderboardLoading, setLeaderboardLoading] = useState(false);
  const [leaderboardError, setLeaderboardError] = useState('');

  const backToAssessmentsUrl = `/teacher/classes/${classId}?tab=assessments`;
  const selfUrl = `/teacher/classes/${classId}/assessments/${assessmentId}/submissions`;

  const reloadSubmissions = async () => {
    const res = await teacherService.getAssessmentSubmissions(classId, assessmentId);
    setData(res);
    return res;
  };

  const loadLeaderboardPreview = async () => {
    setLeaderboardLoading(true);
    setLeaderboardError('');
    try {
      const lb = await teacherService.getClassAssessmentLeaderboard(classId, assessmentId);
      setLeaderboardData(lb);
    } catch (err) {
      setLeaderboardData(null);
      setLeaderboardError(err.message || 'Could not load leaderboard preview.');
    } finally {
      setLeaderboardLoading(false);
    }
  };

  const handleToggleLeaderboardPreview = async () => {
    const next = !showLeaderboardPreview;
    setShowLeaderboardPreview(next);
    if (next) {
      loadLeaderboardPreview();
    }
  };

  const handleReleaseResultsClick = async () => {
    if (!data) return;
    setReleaseError('');
    setReleaseSuccess('');

    // Hard guard: block release if any submitted essays remain ungraded
    if (data.needsGradingCount > 0) {
      setShowUngradedGuardModal(true);
      return;
    }

    setReleasing(true);
    try {
      await teacherService.releaseAssessmentResults(classId, assessmentId);
      await reloadSubmissions();
      if (showLeaderboardPreview) {
        const lb = await teacherService.getClassAssessmentLeaderboard(classId, assessmentId);
        setLeaderboardData(lb);
      }
      setReleaseSuccess('Results released! Students can now view their scores, feedback, and class leaderboard.');
      setTimeout(() => setReleaseSuccess(''), 5000);
    } catch (err) {
      setReleaseError(err.message || 'Failed to release results.');
    } finally {
      setReleasing(false);
    }
  };

  useEffect(() => {
    let active = true;
    const load = async () => {
      setLoading(true);
      setError('');
      try {
        const res = await teacherService.getAssessmentSubmissions(classId, assessmentId);
        if (active) {
          setData(res);
        }
      } catch (err) {
        if (!active) return;
        if (err.status === 401) {
          logout();
          navigate('/login', { replace: true });
          return;
        }
        if (err.status === 404) {
          setError('Assessment submissions not found for this class.');
          return;
        }
        setError(err.message || 'Failed to load assessment submissions.');
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };
    load();
    return () => {
      active = false;
    };
  }, [classId, assessmentId, logout, navigate]);

  const submissions = data?.submissions || [];

  const filteredSubmissions = useMemo(() => {
    let list = submissions;
    if (statusFilter === 'FLAGGED') {
      list = list.filter((row) => row.flagged);
    } else if (statusFilter !== 'ALL') {
      list = list.filter((row) => row.status === statusFilter);
    }
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase().trim();
      list = list.filter(
        (row) =>
          (row.studentName && row.studentName.toLowerCase().includes(q)) ||
          (row.studentEmail && row.studentEmail.toLowerCase().includes(q))
      );
    }
    return list;
  }, [submissions, statusFilter, searchQuery]);

  const paginatedSubmissions = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return filteredSubmissions.slice(start, start + pageSize);
  }, [filteredSubmissions, currentPage, pageSize]);

  const formatDateTime = (isoString) => {
    if (!isoString) return '—';
    try {
      return new Date(isoString).toLocaleString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: 'numeric',
        minute: '2-digit',
      });
    } catch {
      return isoString;
    }
  };

  const openAttemptReview = (row) => {
    if (!row.attemptId) return;
    navigate(`/teacher/classes/${classId}/students/${row.studentId}/attempts/${row.attemptId}`, {
      state: {
        returnTo: selfUrl,
        returnLabel: 'Back to Assessment Submissions',
      },
    });
  };

  const renderBody = () => (
    <>

      {/* Loading State */}
      {loading && (
        <div className="space-y-4">
          <div className="h-24 rounded-2xl bg-paper-card dark:bg-chalkboard-card border-2 border-ink/20 animate-pulse" />
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {[0, 1, 2, 3].map((i) => (
              <div
                key={i}
                className="h-24 rounded-2xl bg-paper-card dark:bg-chalkboard-card border-2 border-ink/20 animate-pulse"
              />
            ))}
          </div>
          <div className="h-72 rounded-2xl bg-paper-card dark:bg-chalkboard-card border-2 border-ink/20 animate-pulse" />
        </div>
      )}

      {/* Error State */}
      {!loading && error && (
        <NotebookCard pattern="ruled" borderStyle="sketch" className="p-6 text-center space-y-4">
          <AlertCircle className="w-10 h-10 text-redpen mx-auto" aria-hidden="true" />
          <div className="space-y-1">
            <h2 className="text-lg font-bold text-ink dark:text-chalkboard-chalk">
              Unable to Load Submissions
            </h2>
            <p className="text-sm text-ink-muted dark:text-chalkboard-muted">{error}</p>
          </div>
          <NotebookBackButton to={backToAssessmentsUrl} label="Return to Class Assessments" />
        </NotebookCard>
      )}

      {/* Main Content */}
      {!loading && !error && data && (
        <>
          {/* Result Release & Leaderboard Controls Banner */}
          {(data.resultReleaseMode !== 'IMMEDIATE' || data.showLeaderboard || !data.resultsReleased) && (
            <div className="rounded-2xl border-2 border-ink dark:border-chalkboard-border bg-paper-card dark:bg-chalkboard-card p-4 shadow-notebook-sm flex flex-col md:flex-row md:items-center justify-between gap-3">
              <div className="flex items-start gap-3">
                <div
                  className={`w-10 h-10 rounded-xl border flex items-center justify-center shrink-0 ${
                    data.resultsReleased
                      ? 'bg-highlighter-mint/40 border-ink/20 text-ink'
                      : 'bg-highlighter-yellow/50 border-ink/20 text-ink'
                  }`}
                >
                  {data.resultsReleased ? (
                    <Unlock className="w-5 h-5" aria-hidden="true" />
                  ) : (
                    <Lock className="w-5 h-5" aria-hidden="true" />
                  )}
                </div>
                <div className="space-y-0.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-bold text-sm text-ink dark:text-chalkboard-chalk">
                      {data.resultsReleased ? 'Results Released to Students' : 'Results Currently Sealed'}
                    </span>
                    <span className="px-2 py-0.5 rounded-full text-[11px] font-mono font-bold border border-ink/20 bg-paper-warm dark:bg-chalkboard-surface text-ink-muted dark:text-chalkboard-muted">
                      {data.resultReleaseMode === 'SCHEDULED'
                        ? 'Scheduled Release'
                        : data.resultReleaseMode === 'MANUAL_HOLD'
                        ? 'Manual Hold'
                        : 'Immediate'}
                    </span>
                  </div>
                  <p className="text-xs text-ink-muted dark:text-chalkboard-muted">
                    {data.resultsReleased
                      ? 'Students can view their scores, question reviews, and updated topic mastery.'
                      : data.resultReleaseMode === 'SCHEDULED' && data.resultsReleaseAt
                      ? data.needsGradingCount > 0 && new Date(data.resultsReleaseAt).getTime() <= Date.now()
                        ? `Scheduled release time (${formatDateTime(data.resultsReleaseAt)}) has passed, but release is held until all ${data.needsGradingCount} ungraded essay submission(s) are graded.`
                        : `Scheduled to release on ${formatDateTime(data.resultsReleaseAt)} (provided all essays are graded).`
                      : 'Scores, reviews, leaderboard, and topic mastery updates are hidden until you release results.'}
                  </p>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2 shrink-0">
                {data.showLeaderboard && (
                  <Button
                    type="button"
                    variant={showLeaderboardPreview ? 'yellow' : 'secondary'}
                    size="sm"
                    onClick={handleToggleLeaderboardPreview}
                  >
                    <Trophy className="w-4 h-4 mr-1.5" />
                    <span>{showLeaderboardPreview ? 'Hide Leaderboard' : 'Leaderboard Preview'}</span>
                  </Button>
                )}

                {!data.resultsReleased && (
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    disabled={releasing}
                    onClick={handleReleaseResultsClick}
                  >
                    <Send className="w-4 h-4 mr-1.5" />
                    <span>{releasing ? 'Releasing…' : 'Release Results'}</span>
                  </Button>
                )}
              </div>
            </div>
          )}

          {releaseError && (
            <div
              role="alert"
              className="p-3.5 rounded-xl bg-redpen-soft dark:bg-red-950/60 border-2 border-redpen/40 text-redpen-dark dark:text-red-300 text-xs font-mono flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{releaseError}</span>
            </div>
          )}

          {releaseSuccess && (
            <div
              role="status"
              className="p-3.5 rounded-xl bg-highlighter-mintSoft dark:bg-emerald-950/50 border-2 border-emerald-600/40 text-emerald-900 dark:text-emerald-200 text-xs font-mono flex items-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{releaseSuccess}</span>
            </div>
          )}

          {/* Teacher Live Leaderboard Preview Panel */}
          {showLeaderboardPreview && data.showLeaderboard && (
            <AssessmentLeaderboard
              leaderboard={leaderboardData}
              loading={leaderboardLoading}
              error={leaderboardError}
              onRetry={loadLeaderboardPreview}
              isTeacherPreview
            />
          )}

          {/* Ungraded Essays Hard-Guard Modal */}
          {showUngradedGuardModal && (
            <div
              role="dialog"
              aria-modal="true"
              aria-labelledby="ungraded-guard-title"
              className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-ink/60 backdrop-blur-xs"
            >
              <div className="w-full max-w-md bg-paper-card dark:bg-chalkboard-card border-2 border-ink dark:border-chalkboard-border rounded-2xl p-6 shadow-notebook space-y-4">
                <div className="flex items-start gap-3">
                  <div className="w-10 h-10 rounded-xl bg-highlighter-yellow/60 border border-ink/20 flex items-center justify-center shrink-0">
                    <AlertTriangle className="w-5 h-5 text-ink" />
                  </div>
                  <div className="space-y-1">
                    <h3
                      id="ungraded-guard-title"
                      className="text-lg font-extrabold text-ink dark:text-chalkboard-chalk tracking-tight"
                    >
                      Ungraded Essays Remaining
                    </h3>
                    <p className="text-sm text-ink-muted dark:text-chalkboard-muted leading-relaxed">
                      There {data.needsGradingCount === 1 ? 'is' : 'are'}{' '}
                      <strong className="text-ink dark:text-chalkboard-chalk">
                        {data.needsGradingCount} student submission{data.needsGradingCount === 1 ? '' : 's'}
                      </strong>{' '}
                      with ungraded essay responses. To keep results and leaderboard rankings fair for every student, please finish grading all essays before releasing results.
                    </p>
                  </div>
                </div>

                <div className="flex items-center justify-end gap-2 pt-2">
                  <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    onClick={() => setShowUngradedGuardModal(false)}
                  >
                    Close
                  </Button>
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={() => {
                      setShowUngradedGuardModal(false);
                      setStatusFilter('NEEDS_GRADING');
                      setCurrentPage(1);
                    }}
                  >
                    <PenLine className="w-4 h-4 mr-1.5" />
                    <span>Review Ungraded Essays</span>
                  </Button>
                </div>
              </div>
            </div>
          )}

          {/* Quick Summary Metrics Strip */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {[
              { label: 'Total Enrolled', value: data.totalEnrolled, Icon: Users },
              { label: 'Submitted', value: `${data.submittedCount} / ${data.totalEnrolled}`, Icon: FileCheck2 },
              { label: 'Needs Grading', value: data.needsGradingCount, Icon: PenLine },
              { label: 'Class Average', value: data.classAverage != null ? `${data.classAverage}%` : '—', Icon: BarChart3 },
            ].map(({ label, value, Icon }) => (
              <div
                key={label}
                className="bg-paper-card dark:bg-chalkboard-card border-2 border-ink dark:border-chalkboard-border shadow-paper rounded-2xl p-4 flex items-center gap-3.5"
              >
                <div className="w-10 h-10 rounded-xl bg-paper-warm dark:bg-chalkboard-surface border border-ink/15 dark:border-chalkboard-borderSubtle flex items-center justify-center shrink-0 text-ink dark:text-chalkboard-chalk">
                  <Icon className="w-5 h-5" aria-hidden="true" />
                </div>
                <div className="min-w-0">
                  <p className="text-[11px] font-mono font-bold uppercase tracking-wider text-ink-muted dark:text-chalkboard-muted truncate">
                    {label}
                  </p>
                  <p className="text-2xl font-extrabold tabular-nums text-ink dark:text-chalkboard-chalk leading-tight mt-0.5">
                    {value}
                  </p>
                </div>
              </div>
            ))}
          </div>

          {/* Filter Pills & Search Bar */}
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3 p-4 rounded-2xl bg-paper-card dark:bg-chalkboard-card border-2 border-ink dark:border-chalkboard-border shadow-notebook-sm">
            <div className="flex flex-wrap items-center gap-1.5">
              {[
                { id: 'ALL', label: `All Students (${data.totalEnrolled})` },
                { id: 'NEEDS_GRADING', label: `Needs Grading (${data.needsGradingCount})` },
                { id: 'GRADED', label: `Graded (${data.gradedCount})` },
                { id: 'IN_PROGRESS', label: `In Progress (${data.inProgressCount})` },
                { id: 'NOT_STARTED', label: `Not Started (${data.notStartedCount})` },
                ...(data.flaggedCount > 0 ? [{ id: 'FLAGGED', label: `Flagged (${data.flaggedCount})` }] : []),
              ].map((pill) => (
                <button
                  key={pill.id}
                  type="button"
                  onClick={() => {
                    setStatusFilter(pill.id);
                    setCurrentPage(1);
                  }}
                  className={`px-3 py-1.5 rounded-xl text-xs font-mono font-bold transition-all cursor-pointer border ${
                    statusFilter === pill.id
                      ? 'bg-ink text-white dark:bg-highlighter-mint dark:text-ink border-ink dark:border-chalkboard-border shadow-xs'
                      : 'bg-paper-warm dark:bg-chalkboard-surface text-ink-muted dark:text-chalkboard-muted border-ink/20 dark:border-chalkboard-borderSubtle hover:text-ink'
                  }`}
                >
                  {pill.label}
                </button>
              ))}
            </div>

            <SearchInput
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setCurrentPage(1);
              }}
              placeholder="Search student name or email…"
              ariaLabel="Search students by name or email"
              className="w-full lg:w-72"
            />
          </div>

          {/* Submissions Table */}
          {filteredSubmissions.length === 0 ? (
            <EmptyState
              icon={Users}
              title="No Students Match"
              message={
                searchQuery || statusFilter !== 'ALL'
                  ? 'No enrolled students match your current filter or search query.'
                  : 'No students are currently enrolled in this class section.'
              }
              action={
                (searchQuery || statusFilter !== 'ALL') && (
                  <button
                    type="button"
                    onClick={() => {
                      setSearchQuery('');
                      setStatusFilter('ALL');
                      setCurrentPage(1);
                    }}
                    className="px-3 py-1.5 rounded-xl text-xs font-bold border-2 border-ink dark:border-chalkboard-border bg-paper-card dark:bg-chalkboard-card text-ink dark:text-chalkboard-chalk hover:bg-paper-warm dark:hover:bg-chalkboard-surface cursor-pointer"
                  >
                    Reset Filters
                  </button>
                )
              }
            />
          ) : (
            <div className="space-y-0">
              <NotebookTable>
                <NotebookTableHead>
                  <NotebookTableRow hover={false}>
                    <NotebookTableHeaderCell>Student</NotebookTableHeaderCell>
                    <NotebookTableHeaderCell align="center">Submission Status</NotebookTableHeaderCell>
                    <NotebookTableHeaderCell align="center">Submitted At</NotebookTableHeaderCell>
                    <NotebookTableHeaderCell align="center">Score</NotebookTableHeaderCell>
                    <NotebookTableHeaderCell align="right">Action</NotebookTableHeaderCell>
                  </NotebookTableRow>
                </NotebookTableHead>
                <tbody className="divide-y divide-ink/10 dark:divide-chalkboard-borderSubtle">
                  {paginatedSubmissions.map((row) => {
                    const badge = STATUS_BADGE_MAP[row.status] || STATUS_BADGE_MAP.NOT_STARTED;
                    const StatusIcon = badge.icon;
                    const isNeedsGrading = row.status === 'NEEDS_GRADING';
                    const isGraded = row.status === 'GRADED';

                    return (
                      <NotebookTableRow key={row.studentId}>
                        {/* Student Name & Email */}
                        <NotebookTableCell>
                          <div className="min-w-0">
                            <p className="font-bold text-sm text-ink dark:text-chalkboard-chalk truncate">
                              {row.studentName}
                            </p>
                            <p className="text-xs font-mono text-ink-muted dark:text-chalkboard-muted truncate">
                              {row.studentEmail}
                            </p>
                          </div>
                        </NotebookTableCell>

                        {/* Submission Status */}
                        <NotebookTableCell align="center">
                          <div className="inline-flex flex-col items-center gap-1">
                            <span
                              className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-mono font-bold border ${badge.classes}`}
                            >
                              <StatusIcon className="w-3 h-3" aria-hidden="true" />
                              <span>{badge.label}</span>
                            </span>
                            {isNeedsGrading && row.ungradedEssayCount > 0 && (
                              <span className="text-[10px] font-mono text-blue-700 dark:text-blue-300">
                                {row.ungradedEssayCount} essay{row.ungradedEssayCount === 1 ? '' : 's'} pending
                              </span>
                            )}
                            {row.attemptId && (row.flagged || (row.tabSwitchCount || 0) + (row.fullscreenExitCount || 0) > 0 || row.timedOut || data.strictMode) && (
                              <div className="flex flex-wrap items-center justify-center gap-1">
                                {row.flagged ? (
                                  <span
                                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-redpen-soft text-redpen-dark border border-redpen/50 dark:bg-red-950/60 dark:text-red-300 dark:border-red-700"
                                    title={`Tab switches: ${row.tabSwitchCount || 0}, Fullscreen exits: ${row.fullscreenExitCount || 0}, Paste attempts: ${row.pasteAttemptCount || 0}`}
                                  >
                                    <ShieldAlert className="w-2.5 h-2.5" aria-hidden="true" />
                                    Flagged ({(row.tabSwitchCount || 0) + (row.fullscreenExitCount || 0)})
                                  </span>
                                ) : (row.tabSwitchCount || 0) + (row.fullscreenExitCount || 0) > 0 ? (
                                  <span
                                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-highlighter-yellowSoft text-amber-900 border border-amber-400 dark:bg-amber-950/50 dark:text-amber-200 dark:border-amber-700"
                                    title={`Tab switches: ${row.tabSwitchCount || 0}, Fullscreen exits: ${row.fullscreenExitCount || 0}, Paste attempts: ${row.pasteAttemptCount || 0}`}
                                  >
                                    <ShieldAlert className="w-2.5 h-2.5" aria-hidden="true" />
                                    {(row.tabSwitchCount || 0) + (row.fullscreenExitCount || 0)} warning{(row.tabSwitchCount || 0) + (row.fullscreenExitCount || 0) === 1 ? '' : 's'}
                                  </span>
                                ) : data.strictMode ? (
                                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-emerald-50 text-emerald-800 border border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800">
                                    <ShieldCheck className="w-2.5 h-2.5" aria-hidden="true" />
                                    Clean
                                  </span>
                                ) : null}
                                {row.timedOut && (
                                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-ink/10 text-ink border border-ink/25 dark:bg-chalkboard-surface dark:text-chalkboard-chalk dark:border-chalkboard-borderSubtle">
                                    <Clock className="w-2.5 h-2.5" aria-hidden="true" />
                                    Timed Out
                                  </span>
                                )}
                              </div>
                            )}
                          </div>
                        </NotebookTableCell>

                        {/* Submitted Date/Time */}
                        <NotebookTableCell align="center">
                          <span className="font-mono text-xs text-ink-muted dark:text-chalkboard-muted">
                            {formatDateTime(row.submittedAt)}
                          </span>
                        </NotebookTableCell>

                        {/* Score */}
                        <NotebookTableCell align="center">
                          {isGraded && row.finalScore != null ? (
                            <span className="font-mono text-xs font-bold text-ink dark:text-chalkboard-chalk">
                              {row.finalScore} / {row.maxScore}{' '}
                              <span className="text-ink-muted dark:text-chalkboard-muted font-normal">
                                ({row.percentage}%)
                              </span>
                            </span>
                          ) : isNeedsGrading ? (
                            <span className="font-mono text-xs font-bold text-blue-700 dark:text-blue-300">
                              Awaiting Grading
                            </span>
                          ) : (
                            <span className="font-mono text-xs text-ink-muted dark:text-chalkboard-muted">
                              —
                            </span>
                          )}
                        </NotebookTableCell>

                        {/* Action */}
                        <NotebookTableCell align="right">
                          {isNeedsGrading ? (
                            <NotebookButton
                              variant="primary"
                              size="sm"
                              onClick={() => openAttemptReview(row)}
                              iconRight={ArrowRight}
                            >
                              Grade Attempt
                            </NotebookButton>
                          ) : isGraded ? (
                            <NotebookButton
                              variant="secondary"
                              size="sm"
                              onClick={() => openAttemptReview(row)}
                              iconRight={ArrowRight}
                            >
                              Review / Override
                            </NotebookButton>
                          ) : (
                            <span className="inline-flex items-center px-3 py-1.5 rounded-xl text-xs font-mono text-ink-muted dark:text-chalkboard-muted bg-ink/5 dark:bg-chalkboard-surface border border-ink/10 dark:border-chalkboard-borderSubtle">
                              Not Submitted
                            </span>
                          )}
                        </NotebookTableCell>
                      </NotebookTableRow>
                    );
                  })}
                </tbody>
              </NotebookTable>

              <PaginationControls
                currentPage={currentPage}
                pageSize={pageSize}
                totalItems={filteredSubmissions.length}
                onPageChange={setCurrentPage}
                onPageSizeChange={(newSize) => {
                  setPageSize(newSize);
                  setCurrentPage(1);
                }}
                pageSizeOptions={[10, 25, 50]}
              />
            </div>
          )}
        </>
      )}
    </>
  );

  const assessmentMetaText = data
    ? `${data.className} • ${data.questionCount} question${data.questionCount === 1 ? '' : 's'} (${data.totalPoints} pts)${
        data.essayCount > 0 ? ` • ${data.essayCount} essay${data.essayCount === 1 ? '' : 's'}` : ''
      }`
    : '';

  const renderBackLink = () => (
    <NotebookBackButton to={backToAssessmentsUrl} label="Back to Class Assessments" />
  );

  return (
    <PortalShell
      portalSubtitle="Teacher Gradebook"
      user={user}
      onLogout={logout}
      badgeIcon={FileCheck2}
      badgeLabel={data ? `Assessment Submissions Roster • ${data.className}` : 'Assessment Submissions Roster'}
      badgeColorClass="bg-highlighter-mint text-ink"
      title={data ? data.title : 'Assessment Submissions'}
      subtitle={
        data
          ? `${assessmentMetaText}${data.description ? ` — ${data.description}` : ''}`
          : undefined
      }
      headerRight={
        <div className="flex flex-col items-end gap-2 shrink-0">
          {renderBackLink()}
          {data && (
            <div className="flex items-center gap-1.5">
              <span className="px-2.5 py-0.5 rounded-full text-[11px] font-mono font-bold border border-ink/20 dark:border-chalkboard-borderSubtle bg-paper-warm dark:bg-chalkboard-surface text-ink dark:text-chalkboard-chalk">
                {data.status}
              </span>
              {data.timeLimitMinutes && (
                <span className="px-2.5 py-0.5 rounded-full text-[11px] font-mono border border-ink/20 dark:border-chalkboard-borderSubtle bg-paper-card dark:bg-chalkboard-card text-ink-muted dark:text-chalkboard-muted">
                  {data.timeLimitMinutes} min limit
                </span>
              )}
              {data.strictMode && (
                <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-mono font-bold border border-amber-400 bg-highlighter-yellowSoft text-amber-950 dark:bg-amber-950/60 dark:text-amber-200 dark:border-amber-700">
                  <Lock className="w-3 h-3" aria-hidden="true" />
                  Strict Mode
                </span>
              )}
            </div>
          )}
        </div>
      }
    >
      <div className="w-full space-y-6">
        {renderBody()}
      </div>
    </PortalShell>
  );
}
