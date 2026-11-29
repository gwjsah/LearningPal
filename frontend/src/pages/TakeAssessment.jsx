import React, { useState, useEffect, useRef, useCallback } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  AlertTriangle,
  RefreshCw,
  Send,
  Clock,
  ShieldAlert,
  ShieldCheck,
  Maximize2,
  Lock,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { studentService } from '../services/studentService';
import { Button, NotebookBackButton, NotebookCard, NotebookLoader, NotebookModal } from '../components/NotebookPrimitives';

function formatCountdown(totalSeconds) {
  if (totalSeconds == null || totalSeconds < 0) return '00:00';
  const hrs = Math.floor(totalSeconds / 3600);
  const mins = Math.floor((totalSeconds % 3600) / 60);
  const secs = totalSeconds % 60;
  const mm = String(mins).padStart(2, '0');
  const ss = String(secs).padStart(2, '0');
  return hrs > 0 ? `${hrs}:${mm}:${ss}` : `${mm}:${ss}`;
}

export default function TakeAssessment() {
  const { id, classId, subjectId } = useParams();
  const { logout } = useAuth();
  const navigate = useNavigate();

  const validClassId =
    classId && classId !== 'undefined' && !isNaN(classId)
      ? classId
      : null;

  const validSubjectId =
    subjectId && subjectId !== 'undefined' && !isNaN(subjectId)
      ? subjectId
      : null;

  const backToWorkspaceUrl = validClassId
    ? `/student/classes/${validClassId}`
    : validSubjectId
    ? `/student/subjects/${validSubjectId}`
    : '/student';

  const [attemptData, setAttemptData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Current question index in questions array (0-based)
  const [currentIndex, setCurrentIndex] = useState(0);

  // Selected answers: map of questionId -> { selectedChoiceId?, textAnswer? }
  const [answers, setAnswers] = useState({});
  const answersRef = useRef({});
  useEffect(() => {
    answersRef.current = answers;
  }, [answers]);

  // Submit modal / confirmation state
  const [showConfirmModal, setShowConfirmModal] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const [submitError, setSubmitError] = useState('');

  // Strict Mode & Integrity state
  const [strictEntered, setStrictEntered] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(() => Boolean(document.fullscreenElement));
  const [integrity, setIntegrity] = useState({
    tabSwitchCount: 0,
    fullscreenExitCount: 0,
    pasteAttemptCount: 0,
    flagged: false,
  });
  const [violationModal, setViolationModal] = useState(null); // { title, message, flagged }
  const [showExitWarningModal, setShowExitWarningModal] = useState(false);
  const [pasteNotice, setPasteNotice] = useState('');

  // Timer state (seconds remaining)
  const [remainingSeconds, setRemainingSeconds] = useState(null);
  const autoSubmittedRef = useRef(false);
  const lastFocusViolationAtRef = useRef(0);
  const lastFullscreenViolationAtRef = useRef(0);
  const suppressFullscreenLogRef = useRef(false);

  useEffect(() => {
    async function start() {
      setLoading(true);
      setError('');
      try {
        const data = await studentService.startAttempt(id);
        setAttemptData(data);
        setIntegrity({
          tabSwitchCount: data.tabSwitchCount || 0,
          fullscreenExitCount: data.fullscreenExitCount || 0,
          pasteAttemptCount: data.pasteAttemptCount || 0,
          flagged: Boolean(data.flagged),
        });
        if (!data.strictMode) {
          setStrictEntered(true);
        }
        try {
          const savedDraft = localStorage.getItem(`lp_attempt_draft_${data.attemptId}`);
          if (savedDraft) {
            const parsed = JSON.parse(savedDraft);
            setAnswers(parsed);
            answersRef.current = parsed;
          }
        } catch {
          // Ignore malformed local draft
        }
      } catch (err) {
        if (err.status === 401 || err.message?.includes('authentication is required')) {
          logout();
          navigate('/login', { replace: true });
          return;
        }
        setError(err.message || 'Failed to start or resume assessment.');
      } finally {
        setLoading(false);
      }
    }
    start();
  }, [id]);

  const strictMode = Boolean(attemptData?.strictMode);
  const timeLimitMinutes = attemptData?.timeLimitMinutes ?? null;
  const questions = attemptData?.questions || [];
  const currentQuestion = questions[currentIndex];
  const totalQuestions = questions.length;
  const totalFocusViolations = integrity.tabSwitchCount + integrity.fullscreenExitCount;

  const logViolation = useCallback(
    async (type, { showModal = false } = {}) => {
      if (!attemptData?.attemptId || submittingRef.current) return;
      try {
        const summary = await studentService.recordViolation(attemptData.attemptId, type);
        setIntegrity({
          tabSwitchCount: summary.tabSwitchCount,
          fullscreenExitCount: summary.fullscreenExitCount,
          pasteAttemptCount: summary.pasteAttemptCount,
          flagged: Boolean(summary.flagged),
        });
        if (showModal) {
          const total = summary.totalFocusViolations;
          setViolationModal({
            title: summary.flagged
              ? 'Attempt Flagged for Teacher Review'
              : `Focus Warning (${total} of 3)`,
            message: summary.flagged
              ? `You have recorded ${total} focus/fullscreen violations. This attempt has been flagged for your teacher, but you may still finish and submit your answers.`
              : `Leaving the assessment tab or window has been recorded (${total} of 3). Reaching 3 violations will flag this attempt for teacher review.`,
            flagged: Boolean(summary.flagged),
          });
        }
      } catch {
        // Non-blocking: never trap the student if violation logging fails transiently
      }
    },
    [attemptData?.attemptId]
  );

  const handleSubmit = useCallback(
    async (isAutoTimeout = false) => {
      if (submittingRef.current || !attemptData?.attemptId) return;
      submittingRef.current = true;
      setSubmitting(true);
      setSubmitError('');
      suppressFullscreenLogRef.current = true;

      try {
        const latestAnswers = answersRef.current || {};
        const payload = Object.entries(latestAnswers).map(([qId, entry]) => ({
          questionId: Number(qId),
          selectedChoiceId: entry.selectedChoiceId ?? null,
          textAnswer: entry.textAnswer ?? null,
        }));

        const response = await studentService.submitAttempt(attemptData.attemptId, payload);
        try {
          localStorage.removeItem(`lp_attempt_draft_${attemptData.attemptId}`);
        } catch {
          // Ignore storage errors
        }
        if (document.fullscreenElement && document.exitFullscreen) {
          document.exitFullscreen().catch(() => {});
        }
        const target = validClassId
          ? `/student/classes/${validClassId}/attempts/${response.attemptId}/result`
          : validSubjectId
          ? `/student/subjects/${validSubjectId}/attempts/${response.attemptId}/result`
          : `/student/attempts/${response.attemptId}/result`;
        navigate(target, { replace: true });
      } catch (err) {
        suppressFullscreenLogRef.current = false;
        if (err.status === 401 || err.message?.includes('authentication is required')) {
          logout();
          navigate('/login', { replace: true });
          return;
        }
        setSubmitError(
          isAutoTimeout
            ? 'Time expired, but auto-submission failed. Please click Confirm & Submit to retry.'
            : err.message || 'Submission failed. Please try again.'
        );
        if (isAutoTimeout) {
          setShowConfirmModal(true);
        }
        submittingRef.current = false;
        setSubmitting(false);
      }
    },
    [attemptData?.attemptId, logout, navigate, validClassId, validSubjectId]
  );

  // Server-anchored countdown timer
  useEffect(() => {
    if (!attemptData?.startedAt || !timeLimitMinutes || timeLimitMinutes <= 0) {
      setRemainingSeconds(null);
      return;
    }

    const deadlineMs = new Date(attemptData.startedAt).getTime() + timeLimitMinutes * 60 * 1000;
    const tick = () => {
      const diffSec = Math.max(0, Math.ceil((deadlineMs - Date.now()) / 1000));
      setRemainingSeconds(diffSec);
      if (diffSec <= 0 && !autoSubmittedRef.current && !submittingRef.current) {
        autoSubmittedRef.current = true;
        handleSubmit(true);
      }
    };

    tick();
    const timer = setInterval(tick, 1000);
    return () => clearInterval(timer);
  }, [attemptData?.startedAt, timeLimitMinutes, handleSubmit]);

  // Strict Mode: visibilitychange, window.blur, fullscreenchange, beforeunload
  useEffect(() => {
    if (!strictMode || !strictEntered || !attemptData?.attemptId) return;

    const handleFocusLeave = () => {
      if (submittingRef.current || suppressFullscreenLogRef.current) return;
      const now = Date.now();
      if (now - lastFocusViolationAtRef.current < 1500) return;
      lastFocusViolationAtRef.current = now;
      logViolation('TAB_SWITCH', { showModal: true });
    };

    const handleVisibilityChange = () => {
      if (document.hidden) {
        handleFocusLeave();
      }
    };

    const handleFullscreenChange = () => {
      const active = Boolean(document.fullscreenElement);
      setIsFullscreen(active);
      if (!active && !submittingRef.current && !suppressFullscreenLogRef.current) {
        const now = Date.now();
        if (now - lastFullscreenViolationAtRef.current >= 1500) {
          lastFullscreenViolationAtRef.current = now;
          logViolation('FULLSCREEN_EXIT', { showModal: false });
        }
      }
    };

    const handleBeforeUnload = (e) => {
      if (submittingRef.current) return;
      e.preventDefault();
      e.returnValue = '';
    };

    document.addEventListener('visibilitychange', handleVisibilityChange);
    window.addEventListener('blur', handleFocusLeave);
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    window.addEventListener('beforeunload', handleBeforeUnload);

    return () => {
      document.removeEventListener('visibilitychange', handleVisibilityChange);
      window.removeEventListener('blur', handleFocusLeave);
      document.removeEventListener('fullscreenchange', handleFullscreenChange);
      window.removeEventListener('beforeunload', handleBeforeUnload);
    };
  }, [strictMode, strictEntered, attemptData?.attemptId, logViolation]);

  const requestFullscreenSafe = async () => {
    try {
      if (!document.fullscreenElement && document.documentElement.requestFullscreen) {
        await document.documentElement.requestFullscreen();
      }
      setIsFullscreen(Boolean(document.fullscreenElement));
    } catch {
      // Only bypass fullscreen gate when browser lacks fullscreen capability; keep prompt up if user declined
      setIsFullscreen(!document.fullscreenEnabled);
    }
  };

  const handleEnterStrictAssessment = async () => {
    await requestFullscreenSafe();
    setStrictEntered(true);
  };

  const handleRestrictedCopy = (e) => {
    if (!strictMode) return;
    e.preventDefault();
  };

  const handleRestrictedPaste = (e) => {
    if (!strictMode) return;
    e.preventDefault();
    setPasteNotice('Pasting is disabled in strict mode. Please type your own answer.');
    logViolation('PASTE_ATTEMPT', { showModal: false });
    clearTimeout(window._lpPasteNoticeTimer);
    window._lpPasteNoticeTimer = setTimeout(() => setPasteNotice(''), 3500);
  };

  const handleConfirmLeaveStrict = () => {
    suppressFullscreenLogRef.current = true;
    if (document.fullscreenElement && document.exitFullscreen) {
      document.exitFullscreen().catch(() => {});
    }
    navigate(backToWorkspaceUrl);
  };

  const updateAnswerState = (questionId, patch) => {
    setAnswers((prev) => {
      const next = {
        ...prev,
        [questionId]: { ...(prev[questionId] || {}), ...patch },
      };
      if (attemptData?.attemptId) {
        try {
          localStorage.setItem(`lp_attempt_draft_${attemptData.attemptId}`, JSON.stringify(next));
        } catch {
          // Ignore storage quota errors
        }
      }
      return next;
    });
  };

  const handleSelectChoice = (questionId, choiceId) => {
    updateAnswerState(questionId, { selectedChoiceId: choiceId });
  };

  const handleTextAnswerChange = (questionId, textAnswer) => {
    updateAnswerState(questionId, { textAnswer });
  };

  const isQuestionAnswered = (qId) => {
    const entry = answers[qId];
    if (!entry) return false;
    return entry.selectedChoiceId != null || (entry.textAnswer != null && entry.textAnswer.trim().length > 0);
  };

  const answeredCount = questions.filter((q) => isQuestionAnswered(q.id)).length;
  const unansweredCount = totalQuestions - answeredCount;
  const progressPercent = totalQuestions > 0 ? Math.round(((currentIndex + 1) / totalQuestions) * 100) : 0;

  // Helper to detect if question text contains code block snippet
  const renderFormattedQuestion = (text) => {
    if (!text) return null;
    const parts = text.split('\n\n');

    return (
      <div
        className={`space-y-4 ${strictMode ? 'select-none' : ''}`}
        onCopy={handleRestrictedCopy}
        onCut={handleRestrictedCopy}
        onContextMenu={handleRestrictedCopy}
      >
        {parts.map((part, idx) => {
          const isCode =
            part.includes('#include') ||
            part.includes('int main') ||
            part.includes('printf(') ||
            part.includes('scanf(') ||
            part.includes('for (') ||
            part.includes('while (');

          if (isCode) {
            return (
              <pre
                key={idx}
                className="p-4 rounded-xl font-mono text-sm sm:text-base bg-paper-warm dark:bg-chalkboard-surface border border-ink/20 dark:border-chalkboard-borderSubtle whitespace-pre-wrap overflow-x-auto text-ink dark:text-chalkboard-chalk shadow-inner"
              >
                <code>{part}</code>
              </pre>
            );
          }

          return (
            <p
              key={idx}
              className="text-lg sm:text-xl font-medium text-ink dark:text-chalkboard-chalk leading-relaxed"
            >
              {part}
            </p>
          );
        })}
      </div>
    );
  };

  if (loading) {
    return (
      <div className="min-h-screen bg-paper dark:bg-chalkboard flex flex-col items-center justify-center p-4">
        <NotebookLoader message="Setting up your test booklet..." />
      </div>
    );
  }

  if (error || !currentQuestion) {
    return (
      <div className="min-h-screen bg-paper dark:bg-chalkboard flex flex-col items-center justify-center p-4">
        <NotebookCard className="max-w-md p-6 text-center space-y-4">
          <AlertTriangle className="w-10 h-10 text-redpen mx-auto" />
          <h2 className="text-xl font-bold text-ink dark:text-chalkboard-chalk">Assessment Notice</h2>
          <p className="text-sm text-ink-muted dark:text-chalkboard-muted">{error || 'No questions available.'}</p>
          <Button variant="primary" onClick={() => navigate('/student')}>
            Return to Dashboard
          </Button>
        </NotebookCard>
      </div>
    );
  }

  // Strict Mode Pre-Start Briefing Screen (before revealing questions)
  if (strictMode && !strictEntered) {
    return (
      <div className="min-h-screen bg-paper dark:bg-chalkboard text-ink dark:text-chalkboard-chalk flex items-center justify-center p-4 font-sans">
        <NotebookCard pattern="ruled" borderStyle="margin" className="max-w-2xl w-full">
          <div className="flex flex-col gap-6 p-1.5">
            <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-ink/15 dark:border-chalkboard-borderSubtle">
              <div className="flex items-center gap-3.5">
                <div className="w-11 h-11 rounded-xl bg-highlighter-yellow border-2 border-ink flex items-center justify-center shrink-0">
                  <Lock className="w-5 h-5 text-ink" aria-hidden="true" />
                </div>
                <div>
                  <h1 className="text-2xl font-extrabold leading-tight text-ink dark:text-chalkboard-chalk">
                    {attemptData.assessmentTitle}
                  </h1>
                  <p className="text-xs text-ink-muted dark:text-chalkboard-muted mt-1">
                    Proctored assessment rules enabled by your teacher
                  </p>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-2 font-mono text-[11px] font-bold">
                <span className="px-2.5 py-1 rounded-lg bg-redpen-soft text-redpen-dark border border-redpen/35 uppercase">
                  Strict Mode
                </span>
                <span className="px-2.5 py-1 rounded-lg bg-paper-warm dark:bg-chalkboard-surface border border-ink/20 text-ink dark:text-chalkboard-chalk">
                  {totalQuestions} Qs{timeLimitMinutes ? ` · ${timeLimitMinutes}m` : ''}
                </span>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm text-ink dark:text-chalkboard-chalk">
              <div className="flex flex-col gap-2.5 p-4 rounded-xl bg-paper-warm dark:bg-chalkboard-surface border-[1.5px] border-ink/15 dark:border-chalkboard-borderSubtle">
                <div className="flex items-center gap-2 font-bold text-xs font-mono uppercase tracking-wide text-ink dark:text-chalkboard-chalk">
                  <Maximize2 className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Fullscreen Lock</span>
                </div>
                <p className="text-xs text-ink-muted dark:text-chalkboard-muted leading-relaxed">
                  Opens in Fullscreen Mode. Exiting pauses the quiz and logs a violation.
                </p>
              </div>
              <div className="flex flex-col gap-2.5 p-4 rounded-xl bg-paper-warm dark:bg-chalkboard-surface border-[1.5px] border-ink/15 dark:border-chalkboard-borderSubtle">
                <div className="flex items-center gap-2 font-bold text-xs font-mono uppercase tracking-wide text-redpen-dark dark:text-red-300">
                  <ShieldAlert className="w-4 h-4 shrink-0 text-redpen" aria-hidden="true" />
                  <span>Focus Monitoring</span>
                </div>
                <p className="text-xs text-ink-muted dark:text-chalkboard-muted leading-relaxed">
                  Tab switches and window exits are logged. 3+ violations flag your attempt.
                </p>
              </div>
              <div className="flex flex-col gap-2.5 p-4 rounded-xl bg-paper-warm dark:bg-chalkboard-surface border-[1.5px] border-ink/15 dark:border-chalkboard-borderSubtle">
                <div className="flex items-center gap-2 font-bold text-xs font-mono uppercase tracking-wide text-ink dark:text-chalkboard-chalk">
                  <Lock className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Copy &amp; Paste Off</span>
                </div>
                <p className="text-xs text-ink-muted dark:text-chalkboard-muted leading-relaxed">
                  Copying question text and pasting answers into inputs are disabled.
                </p>
              </div>
              {timeLimitMinutes && (
                <div className="flex flex-col gap-2.5 p-4 rounded-xl bg-paper-warm dark:bg-chalkboard-surface border-[1.5px] border-ink/15 dark:border-chalkboard-borderSubtle">
                  <div className="flex items-center gap-2 font-bold text-xs font-mono uppercase tracking-wide text-ink dark:text-chalkboard-chalk">
                    <Clock className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>{timeLimitMinutes}-Min Timer</span>
                  </div>
                  <p className="text-xs text-ink-muted dark:text-chalkboard-muted leading-relaxed">
                    Runs continuously once started and auto-submits when time expires.
                  </p>
                </div>
              )}
            </div>

            {totalFocusViolations > 0 && (
              <div className="p-3.5 rounded-xl bg-highlighter-yellowSoft dark:bg-amber-950/50 border border-amber-400 text-xs text-amber-950 dark:text-amber-200 font-mono">
                Resuming attempt #{attemptData.attemptNumber} · {totalFocusViolations} prior focus violation
                {totalFocusViolations === 1 ? '' : 's'} recorded.
              </div>
            )}

            <div className="flex flex-wrap gap-3.5 pt-3 border-t border-ink/10 dark:border-chalkboard-borderSubtle">
              <Button
                variant="secondary"
                size="md"
                className="sm:flex-1"
                onClick={() => navigate(backToWorkspaceUrl)}
              >
                Back to Class
              </Button>
              <Button
                variant="primary"
                size="md"
                className="sm:flex-1"
                onClick={handleEnterStrictAssessment}
              >
                <Maximize2 className="w-4 h-4 mr-1.5" aria-hidden="true" />
                Enter Fullscreen &amp; Begin
              </Button>
            </div>
          </div>
        </NotebookCard>
      </div>
    );
  }

  const isLowTime = remainingSeconds != null && remainingSeconds <= 300 && remainingSeconds > 60;
  const isCriticalTime = remainingSeconds != null && remainingSeconds <= 60;
  const needsFullscreenResume = strictMode && strictEntered && !isFullscreen && !submitting;

  return (
    <div className="min-h-screen bg-paper dark:bg-chalkboard text-ink dark:text-chalkboard-chalk flex flex-col justify-between font-sans">
      {/* Header bar */}
      <header className="sticky top-0 z-30 bg-paper/95 dark:bg-chalkboard/95 backdrop-blur-md border-b-2 border-ink/15 dark:border-chalkboard-borderSubtle shadow-sm transition-colors">
        <div className="w-full px-4 sm:px-8 lg:px-12 xl:px-16 min-h-16 py-2 flex flex-wrap items-center justify-between gap-2 sm:gap-4">
          <div className="flex items-center gap-2 sm:gap-3 min-w-0 flex-1">
            {strictMode ? (
              <button
                type="button"
                onClick={() => setShowExitWarningModal(true)}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-mono font-bold border-2 border-ink/25 dark:border-chalkboard-borderSubtle bg-paper-card dark:bg-chalkboard-card text-ink dark:text-chalkboard-chalk hover:bg-paper-warm dark:hover:bg-chalkboard-surface cursor-pointer"
                aria-label="Leave strict assessment"
              >
                <ArrowLeft className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Leave</span>
              </button>
            ) : (
              <NotebookBackButton
                to={backToWorkspaceUrl}
                label="Exit"
                aria-label="Exit test and return to dashboard"
                title="Exit test and return to dashboard"
              />
            )}
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h1 className="font-bold text-sm sm:text-base leading-tight truncate">
                  {attemptData.assessmentTitle}
                </h1>
                {strictMode && (
                  <span className="hidden sm:inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-highlighter-yellow/50 text-ink border border-ink/30 shrink-0">
                    <Lock className="w-2.5 h-2.5" aria-hidden="true" />
                    Strict
                  </span>
                )}
              </div>
              <span className="text-[11px] font-mono text-ink-muted dark:text-chalkboard-muted">
                Question {currentIndex + 1} of {totalQuestions}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2 flex-wrap justify-end">
            {/* Integrity Status Pill in Strict Mode */}
            {strictMode && (
              <span
                className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-mono font-bold border ${
                  integrity.flagged
                    ? 'bg-redpen-soft text-redpen-dark border-redpen dark:bg-red-950/60 dark:text-red-300 dark:border-red-600'
                    : totalFocusViolations > 0
                    ? 'bg-highlighter-yellowSoft text-amber-900 border-amber-400 dark:bg-amber-950/50 dark:text-amber-200 dark:border-amber-700'
                    : 'bg-emerald-50 text-emerald-800 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800'
                }`}
                title="Focus and fullscreen violations recorded for this attempt"
              >
                {integrity.flagged ? (
                  <>
                    <ShieldAlert className="w-3.5 h-3.5" aria-hidden="true" />
                    <span>Flagged ({totalFocusViolations})</span>
                  </>
                ) : totalFocusViolations > 0 ? (
                  <>
                    <ShieldAlert className="w-3.5 h-3.5" aria-hidden="true" />
                    <span>Warnings: {totalFocusViolations}/3</span>
                  </>
                ) : (
                  <>
                    <ShieldCheck className="w-3.5 h-3.5" aria-hidden="true" />
                    <span className="hidden sm:inline">Proctored</span>
                  </>
                )}
              </span>
            )}

            {/* Server-Synced Countdown Timer */}
            {remainingSeconds != null && (
              <span
                role="timer"
                aria-live="off"
                className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-mono font-extrabold tabular-nums border-2 ${
                  isCriticalTime
                    ? 'bg-redpen text-white border-redpen-dark animate-pulse'
                    : isLowTime
                    ? 'bg-highlighter-yellowSoft text-amber-950 border-amber-500 dark:bg-amber-950/60 dark:text-amber-200'
                    : 'bg-paper-card dark:bg-chalkboard-card text-ink dark:text-chalkboard-chalk border-ink/30 dark:border-chalkboard-borderSubtle'
                }`}
                title="Remaining time"
              >
                <Clock className="w-3.5 h-3.5" aria-hidden="true" />
                <span>{formatCountdown(remainingSeconds)}</span>
              </span>
            )}

            <Button
              variant="mint"
              size="sm"
              onClick={() => setShowConfirmModal(true)}
              className="text-xs font-bold"
            >
              <Send className="w-3.5 h-3.5 mr-1" />
              Finish &amp; Submit
            </Button>
          </div>
        </div>

        {/* Progress bar */}
        <div className="w-full bg-paper-warm dark:bg-chalkboard-surface h-1.5 mt-2 rounded-full overflow-hidden">
          <div
            className="bg-redpen h-full transition-all duration-300"
            style={{ width: `${progressPercent}%` }}
          />
        </div>
      </header>

      {/* Main question workspace */}
      <main
        className={`max-w-7xl mx-auto w-full px-4 sm:px-6 lg:px-8 py-6 sm:py-8 flex-1 space-y-6 transition-all ${
          needsFullscreenResume ? 'blur-md pointer-events-none select-none' : ''
        }`}
      >
        {/* Question Navigator Pills */}
        <div className="p-3 bg-paper-card dark:bg-chalkboard-card rounded-xl border border-ink/15 dark:border-chalkboard-borderSubtle">
          <div className="flex items-center justify-between mb-2 text-xs font-mono">
            <span className="font-bold text-ink-muted dark:text-chalkboard-muted uppercase">
              Question Navigator
            </span>
            <span className="text-ink-muted dark:text-chalkboard-muted">
              {answeredCount} of {totalQuestions} answered
            </span>
          </div>
          <div className="flex flex-wrap gap-2">
            {questions.map((q, idx) => {
              const isAnswered = isQuestionAnswered(q.id);
              const isCurrent = idx === currentIndex;

              let pillStyle =
                'border border-ink/20 text-ink-muted dark:text-chalkboard-muted bg-paper-warm dark:bg-chalkboard-surface';
              if (isAnswered) {
                pillStyle =
                  'border-2 border-ink bg-highlighter-mint text-ink font-bold shadow-notebook-sm';
              }
              if (isCurrent) {
                pillStyle =
                  'border-2 border-redpen bg-redpen text-white font-extrabold shadow-notebook-sm ring-2 ring-redpen/30';
              }

              return (
                <button
                  key={q.id}
                  type="button"
                  onClick={() => setCurrentIndex(idx)}
                  aria-current={isCurrent ? 'step' : undefined}
                  className={`w-9 h-9 rounded-lg text-xs font-mono transition-transform hover:scale-105 focus:outline-none focus-visible:ring-2 focus-visible:ring-redpen cursor-pointer ${pillStyle}`}
                  aria-label={`Jump to question ${idx + 1}${isAnswered ? ', answered' : ', unanswered'}`}
                >
                  {idx + 1}
                </button>
              );
            })}
          </div>
        </div>

        {/* Question Card */}
        <NotebookCard pattern="ruled" borderStyle="margin" className="p-6 sm:p-8 space-y-6">
          {/* Topic header */}
          <div className="flex items-center justify-between text-xs font-mono border-b border-ink/10 dark:border-chalkboard-borderSubtle pb-3">
            <span className="px-2.5 py-1 rounded-md bg-highlighter-yellow/30 text-ink font-bold border border-ink/20">
              Topic: {currentQuestion.topicName}
            </span>
            <span className="text-ink-muted dark:text-chalkboard-muted">
              Worth {currentQuestion.points || 1.0} pt
            </span>
          </div>

          {/* Formatted Question Text */}
          {renderFormattedQuestion(currentQuestion.text)}

          {/* Answer Input Area (by question type) */}
          <div className="space-y-3 pt-4 border-t border-ink/10 dark:border-chalkboard-borderSubtle">
            {pasteNotice && (
              <div
                role="status"
                className="p-2.5 rounded-lg bg-highlighter-yellowSoft dark:bg-amber-950/50 border border-amber-400 text-xs font-mono text-amber-950 dark:text-amber-200 flex items-center gap-2"
              >
                <AlertTriangle className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>{pasteNotice}</span>
              </div>
            )}

            {currentQuestion.type === 'ENUMERATION' ? (
              <div className="space-y-2">
                <label
                  htmlFor={`enum-input-${currentQuestion.id}`}
                  className="text-xs font-mono font-bold text-ink-muted dark:text-chalkboard-muted uppercase block"
                >
                  Your Short Answer (max 200 characters):
                </label>
                <input
                  id={`enum-input-${currentQuestion.id}`}
                  type="text"
                  maxLength={200}
                  value={answers[currentQuestion.id]?.textAnswer || ''}
                  onChange={(e) => handleTextAnswerChange(currentQuestion.id, e.target.value)}
                  onPaste={handleRestrictedPaste}
                  onDrop={handleRestrictedPaste}
                  placeholder="Type your answer…"
                  className="w-full px-4 py-3 rounded-xl border-2 border-ink/30 dark:border-chalkboard-borderSubtle bg-paper-card dark:bg-chalkboard-card text-ink dark:text-chalkboard-chalk text-sm sm:text-base focus:outline-none focus:border-redpen"
                />
                <div className="text-right text-[11px] font-mono text-ink-muted dark:text-chalkboard-muted">
                  {(answers[currentQuestion.id]?.textAnswer || '').length} / 200
                </div>
              </div>
            ) : currentQuestion.type === 'ESSAY' ? (
              <div className="space-y-2">
                <label
                  htmlFor={`essay-input-${currentQuestion.id}`}
                  className="text-xs font-mono font-bold text-ink-muted dark:text-chalkboard-muted uppercase block"
                >
                  Your Essay Response (plain text, max 5000 characters):
                </label>
                <textarea
                  id={`essay-input-${currentQuestion.id}`}
                  rows={7}
                  maxLength={5000}
                  value={answers[currentQuestion.id]?.textAnswer || ''}
                  onChange={(e) => handleTextAnswerChange(currentQuestion.id, e.target.value)}
                  onPaste={handleRestrictedPaste}
                  onDrop={handleRestrictedPaste}
                  placeholder="Write your response clearly…"
                  className="w-full px-4 py-3 rounded-xl border-2 border-ink/30 dark:border-chalkboard-borderSubtle bg-paper-card dark:bg-chalkboard-card text-ink dark:text-chalkboard-chalk text-sm sm:text-base leading-relaxed focus:outline-none focus:border-redpen"
                />
                <div className="flex items-center justify-between text-[11px] font-mono text-ink-muted dark:text-chalkboard-muted">
                  <span>Essays are graded by your teacher after submission.</span>
                  <span>{(answers[currentQuestion.id]?.textAnswer || '').length} / 5000</span>
                </div>
              </div>
            ) : (
              <>
                <span className="text-xs font-mono font-bold text-ink-muted dark:text-chalkboard-muted uppercase block">
                  Choose the best answer:
                </span>

                <div
                  role="radiogroup"
                  aria-label="Multiple choice options"
                  className="space-y-2.5"
                  onCopy={handleRestrictedCopy}
                  onCut={handleRestrictedCopy}
                  onContextMenu={handleRestrictedCopy}
                >
                  {currentQuestion.choices.map((choice) => {
                    const isSelected = answers[currentQuestion.id]?.selectedChoiceId === choice.id;

                    return (
                      <label
                        key={choice.id}
                        className={`flex items-start gap-3.5 p-4 rounded-xl border-2 transition-all cursor-pointer select-none ${
                          isSelected
                            ? 'border-ink dark:border-chalkboard-borderStrong bg-highlighter-yellow/40 dark:bg-chalkboard-surface shadow-notebook-sm font-semibold'
                            : 'border-ink/20 dark:border-chalkboard-borderSubtle bg-paper-card dark:bg-chalkboard-card hover:bg-paper-warm dark:hover:bg-chalkboard-surface'
                        }`}
                      >
                        <input
                          type="radio"
                          name={`question-${currentQuestion.id}`}
                          value={choice.id}
                          checked={isSelected}
                          onChange={() => handleSelectChoice(currentQuestion.id, choice.id)}
                          className="mt-1 w-4 h-4 text-redpen focus:ring-redpen"
                        />
                        <div className="flex-1 text-sm sm:text-base leading-relaxed">
                          <span className="font-mono font-bold text-redpen mr-2">
                            {choice.label})
                          </span>
                          <span>{choice.text}</span>
                        </div>
                      </label>
                    );
                  })}
                </div>
              </>
            )}
          </div>
        </NotebookCard>
      </main>

      {/* Footer Navigation Bar */}
      <footer className="sticky bottom-0 z-30 bg-paper-card dark:bg-chalkboard-card border-t-2 border-ink dark:border-chalkboard-borderSubtle px-4 sm:px-6 lg:px-8 py-3">
        <div className="max-w-7xl mx-auto flex items-center justify-between">
          <Button
            variant="secondary"
            size="md"
            disabled={currentIndex === 0}
            onClick={() => setCurrentIndex((prev) => Math.max(0, prev - 1))}
          >
            <ArrowLeft className="w-4 h-4 mr-1.5" />
            Previous
          </Button>

          <span className="text-xs font-mono text-ink-muted dark:text-chalkboard-muted hidden sm:inline">
            Use Previous / Next or the Navigator pills above
          </span>

          {currentIndex < totalQuestions - 1 ? (
            <Button
              variant="primary"
              size="md"
              onClick={() => setCurrentIndex((prev) => Math.min(totalQuestions - 1, prev + 1))}
            >
              Next
              <ArrowRight className="w-4 h-4 ml-1.5" />
            </Button>
          ) : (
            <Button
              variant="mint"
              size="md"
              onClick={() => setShowConfirmModal(true)}
            >
              Review &amp; Submit
              <Send className="w-4 h-4 ml-1.5" />
            </Button>
          )}
        </div>
      </footer>

      {/* Fullscreen Exit Pause Overlay (Strict Mode) */}
      {needsFullscreenResume && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Return to fullscreen required"
          className="fixed inset-0 z-50 bg-ink/70 backdrop-blur-sm flex items-center justify-center p-4"
        >
          <NotebookCard className="max-w-md w-full p-6 text-center space-y-4">
            <div className="w-12 h-12 rounded-xl bg-redpen-soft border-2 border-redpen flex items-center justify-center mx-auto">
              <Maximize2 className="w-6 h-6 text-redpen" aria-hidden="true" />
            </div>
            <h2 className="text-lg font-extrabold text-ink dark:text-chalkboard-chalk">
              Fullscreen Mode Exited
            </h2>
            <p className="text-sm text-ink-muted dark:text-chalkboard-muted">
              This exit has been logged ({totalFocusViolations} focus/fullscreen violation
              {totalFocusViolations === 1 ? '' : 's'}
              {integrity.flagged ? ' — attempt flagged for teacher review' : ' · flagged at 3'}).
              Return to fullscreen to continue answering.
            </p>
            <div className="flex flex-col sm:flex-row gap-2.5 pt-1">
              <Button
                variant="secondary"
                size="md"
                className="sm:flex-1"
                onClick={() => setShowConfirmModal(true)}
              >
                Submit Now
              </Button>
              <Button
                variant="primary"
                size="md"
                className="sm:flex-1"
                onClick={requestFullscreenSafe}
              >
                <Maximize2 className="w-4 h-4 mr-1.5" aria-hidden="true" />
                Return to Fullscreen
              </Button>
            </div>
          </NotebookCard>
        </div>
      )}

      {/* Focus Violation Warning Modal */}
      <NotebookModal
        open={Boolean(violationModal) && !needsFullscreenResume}
        onClose={() => setViolationModal(null)}
        title={violationModal?.title || 'Focus Warning'}
        subtitle="Assessment integrity monitoring"
        maxWidth="max-w-md"
      >
        <div className="space-y-4">
          <div
            role="alert"
            className={`p-4 rounded-xl border-2 flex items-start gap-3 text-sm ${
              violationModal?.flagged
                ? 'bg-redpen-soft dark:bg-red-950/60 border-redpen text-redpen-dark dark:text-red-200'
                : 'bg-highlighter-yellowSoft dark:bg-amber-950/50 border-amber-400 text-amber-950 dark:text-amber-200'
            }`}
          >
            <ShieldAlert className="w-5 h-5 shrink-0 mt-0.5" aria-hidden="true" />
            <p>{violationModal?.message}</p>
          </div>
          <Button variant="primary" size="md" className="w-full" onClick={() => setViolationModal(null)}>
            I Understand — Continue Quiz
          </Button>
        </div>
      </NotebookModal>

      {/* Guarded Exit Modal (Strict Mode) */}
      <NotebookModal
        open={showExitWarningModal}
        onClose={() => setShowExitWarningModal(false)}
        title="Leave Strict Assessment?"
        subtitle="Your timer will keep running while you are away."
        maxWidth="max-w-md"
      >
        <div className="space-y-4">
          <p className="text-sm text-ink-muted dark:text-chalkboard-muted">
            Your draft answers are saved locally, but leaving this page does <strong>not</strong> pause the
            countdown timer. Are you sure you want to leave before submitting?
          </p>
          <div className="flex items-center gap-3">
            <Button
              variant="primary"
              size="md"
              className="flex-1"
              onClick={() => setShowExitWarningModal(false)}
            >
              Stay in Quiz
            </Button>
            <Button
              variant="secondary"
              size="md"
              className="flex-1"
              onClick={handleConfirmLeaveStrict}
            >
              Leave Anyway
            </Button>
          </div>
        </div>
      </NotebookModal>

      {/* Submit Confirmation Modal */}
      <NotebookModal
        open={showConfirmModal}
        onClose={() => !submitting && setShowConfirmModal(false)}
        title="Ready to submit?"
        subtitle="Your answers will be finalized and auto-graded immediately."
        maxWidth="max-w-md"
      >
        <div className="space-y-5">
          {/* Answer tally stats */}
          <div className="grid grid-cols-2 gap-3 text-center">
            <div className="p-3 rounded-xl bg-highlighter-mint/40 border border-ink/20">
              <span className="block text-2xl font-mono font-bold text-ink dark:text-chalkboard-chalk">{answeredCount}</span>
              <span className="text-xs text-ink-muted dark:text-chalkboard-muted">Answered</span>
            </div>
            <div className={`p-3 rounded-xl border ${
              unansweredCount > 0
                ? 'bg-redpen-soft dark:bg-red-950/60 border-redpen dark:border-red-500/60 text-redpen-dark dark:text-red-300'
                : 'bg-paper-warm dark:bg-chalkboard-surface border-ink/20 dark:border-chalkboard-borderSubtle text-ink dark:text-chalkboard-chalk'
            }`}>
              <span className="block text-2xl font-mono font-bold">{unansweredCount}</span>
              <span className="text-xs">Unanswered</span>
            </div>
          </div>

          {/* Unanswered warning banner */}
          {unansweredCount > 0 && (
            <div
              role="alert"
              className="p-3.5 rounded-xl border-2 border-highlighter-yellow bg-highlighter-yellowSoft dark:bg-amber-950/40 text-ink dark:text-amber-200 flex items-start gap-2.5 text-xs sm:text-sm"
            >
              <AlertTriangle className="w-5 h-5 flex-shrink-0 text-ink dark:text-amber-400 mt-0.5" aria-hidden="true" />
              <p>
                You have <strong className="font-bold">{unansweredCount} unanswered questions</strong>.
                Unanswered questions receive zero points.
              </p>
            </div>
          )}

          {submitError && (
            <div role="alert" className="p-3 rounded-lg bg-redpen-soft dark:bg-red-950/60 border border-redpen dark:border-red-500/60 text-redpen-dark dark:text-red-300 text-xs">
              {submitError}
            </div>
          )}

          {/* Modal Actions */}
          <div className="flex items-center gap-3 pt-2">
            <Button
              variant="secondary"
              size="md"
              className="flex-1"
              disabled={submitting}
              onClick={() => setShowConfirmModal(false)}
            >
              Return to Quiz
            </Button>
            <Button
              variant="primary"
              size="md"
              className="flex-1"
              disabled={submitting}
              onClick={() => handleSubmit(false)}
            >
              {submitting ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin mr-1.5" aria-hidden="true" />
                  Grading...
                </>
              ) : (
                'Confirm & Submit'
              )}
            </Button>
          </div>
        </div>
      </NotebookModal>
    </div>
  );
}
