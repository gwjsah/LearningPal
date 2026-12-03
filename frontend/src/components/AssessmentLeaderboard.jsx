import React from 'react';
import { Trophy, Crown, Medal, Clock, Sparkles, AlertCircle, RefreshCw } from 'lucide-react';
import {
  NotebookCard,
  NotebookTable,
  NotebookTableHead,
  NotebookTableRow,
  NotebookTableHeaderCell,
  NotebookTableCell,
  NotebookLoader,
  NotebookButton,
  EmptyState,
} from './NotebookPrimitives';
import PalAvatar from './PalAvatar';
import { getPalProfile } from '../utils/palEngine';

const YOU_BADGE = (
  <span className="inline-flex items-center px-1.5 py-0.5 rounded-md bg-redpen text-white font-mono text-[10px] font-bold uppercase tracking-wider shrink-0">
    You
  </span>
);

function formatDuration(seconds) {
  if (seconds == null || seconds < 0 || !Number.isFinite(seconds)) return '--:--';
  const total = Math.round(seconds);
  const mins = Math.floor(total / 60);
  const secs = total % 60;
  if (mins >= 60) {
    const hrs = Math.floor(mins / 60);
    const remMins = mins % 60;
    return `${hrs}h ${String(remMins).padStart(2, '0')}m`;
  }
  return `${mins}:${String(secs).padStart(2, '0')}`;
}

function getPalPlacementMessage(rank, palName) {
  if (rank === 1) {
    return `Top of the class! ${palName} is celebrating on the #1 podium!`;
  }
  if (rank === 2 || rank === 3) {
    return `Podium finish! You and ${palName} took #${rank} in the class!`;
  }
  if (rank >= 4 && rank <= 10) {
    return `Top 10 finish at #${rank}! A quick review of any missed topics will push you onto the podium.`;
  }
  return `Finished strong! Review your topic feedback below to climb higher next round.`;
}

// Stepped heights & semantic metallic tints aligned to LearningPal's Paper & Chalkboard tokens.
const PODIUM_TIERS = {
  1: {
    label: '1st · Gold',
    heightClass: 'sm:h-[184px]',
    surfaceClass:
      'bg-highlighter-yellow/75 dark:bg-amber-400/25 border-ink dark:border-amber-300/60',
    icon: Crown,
    avatarSize: 80,
  },
  2: {
    label: '2nd · Silver',
    heightClass: 'sm:h-[144px]',
    surfaceClass:
      'bg-slate-200/90 dark:bg-slate-400/20 border-ink dark:border-slate-300/50',
    icon: Medal,
    avatarSize: 68,
  },
  3: {
    label: '3rd · Bronze',
    heightClass: 'sm:h-[108px]',
    surfaceClass:
      'bg-orange-200/85 dark:bg-orange-400/20 border-ink dark:border-orange-300/50',
    icon: Medal,
    avatarSize: 64,
  },
};

/**
 * Class-scoped Assessment Leaderboard built with LearningPal's shared notebook primitives:
 * stepped Gold/Silver/Bronze Study Pal podium, scrollable Top 10 NotebookTable,
 * private #11+ rank card, and Study Pal placement banner.
 */
export default function AssessmentLeaderboard({
  leaderboard,
  viewerUser = null,
  isTeacherPreview = false,
  loading = false,
  error = '',
  onRetry,
}) {
  if (loading) {
    return <NotebookLoader message="Setting up the class leaderboard…" />;
  }

  if (error) {
    return (
      <div
        role="alert"
        className="p-5 rounded-2xl border-2 border-redpen dark:border-red-500/60 bg-redpen-soft dark:bg-red-950/60 text-redpen-dark dark:text-red-300 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4"
      >
        <div className="flex items-start gap-3">
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" aria-hidden="true" />
          <div>
            <p className="text-sm font-bold">Could not load the class leaderboard</p>
            <p className="text-xs mt-0.5">{error}</p>
          </div>
        </div>
        {onRetry && (
          <NotebookButton variant="secondary" size="sm" icon={RefreshCw} onClick={onRetry}>
            Try Again
          </NotebookButton>
        )}
      </div>
    );
  }

  if (!leaderboard) return null;

  const topEntries = leaderboard.topEntries || [];
  const currentUserEntry = leaderboard.currentUserEntry || null;
  const totalRanked = leaderboard.totalRanked ?? topEntries.length;

  const viewerPal = getPalProfile(viewerUser);
  const showPersonalBanner = !isTeacherPreview && currentUserEntry && viewerPal.enabled !== false;

  if (topEntries.length === 0) {
    return (
      <EmptyState
        icon={Trophy}
        title="No ranked submissions yet"
        message={
          isTeacherPreview
            ? 'Students will appear on the class podium once their first attempts are submitted and all essays are graded.'
            : 'Rankings will appear here as soon as graded first attempts are recorded for your class.'
        }
      />
    );
  }

  const first = topEntries.find((e) => e.rank === 1) || null;
  const second = topEntries.find((e) => e.rank === 2) || null;
  const third = topEntries.find((e) => e.rank === 3) || null;
  const restEntries = topEntries.filter((e) => e.rank >= 4);

  // Visual podium order: 2nd (left), 1st (center), 3rd (right).
  const podiumSlots = [
    second ? { entry: second, place: 2 } : null,
    first ? { entry: first, place: 1 } : null,
    third ? { entry: third, place: 3 } : null,
  ].filter(Boolean);

  return (
    <div className="space-y-6">
      {/* Study Pal Placement Message Banner (Student view) */}
      {showPersonalBanner && (
        <NotebookCard lifted>
          <div className="flex flex-col sm:flex-row items-center gap-4">
            <div className="shrink-0">
              <PalAvatar
                style={viewerPal.style}
                color={viewerPal.color}
                accessory={viewerPal.accessory}
                mood={currentUserEntry.rank <= 3 ? 'thriving' : currentUserEntry.rank <= 10 ? 'focused' : 'fresh'}
                size={64}
                label={`${viewerPal.name} celebrating your rank`}
              />
            </div>
            <div className="flex-1 text-center sm:text-left space-y-1">
              <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-md bg-highlighter-yellowSoft dark:bg-chalkboard-surface border border-ink/20 dark:border-chalkboard-borderSubtle text-xs font-mono font-bold text-ink dark:text-chalkboard-chalk">
                <Sparkles className="w-3.5 h-3.5 text-ink-blue dark:text-highlighter-yellow" aria-hidden="true" />
                <span>{viewerPal.name} says</span>
              </div>
              <p className="text-base sm:text-lg font-extrabold text-ink dark:text-chalkboard-chalk tracking-tight leading-snug">
                {getPalPlacementMessage(currentUserEntry.rank, viewerPal.name)}
              </p>
              <p className="text-xs text-ink-muted dark:text-chalkboard-muted font-mono tabular-nums">
                Rank #{currentUserEntry.rank} of {totalRanked} · First attempt: {currentUserEntry.percentage}% ({formatDuration(currentUserEntry.durationSeconds)})
              </p>
            </div>
          </div>
        </NotebookCard>
      )}

      {/* Top 3 Study Pal Stepped Podium */}
      <NotebookCard
        pageLabel={`Class Podium • ${totalRanked} Ranked`}
        ruled
      >
        <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-ink/15 dark:border-chalkboard-borderSubtle pb-3">
            <div>
              <h2 className="text-lg sm:text-xl font-extrabold text-ink dark:text-chalkboard-chalk tracking-tight">
                Class Podium
              </h2>
              <p className="text-xs text-ink-muted dark:text-chalkboard-muted font-mono">
                Top 3 first-attempt finishers · fastest time breaks ties
              </p>
            </div>
            {isTeacherPreview && !leaderboard.resultsReleased && (
              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-mono font-bold uppercase tracking-wider bg-highlighter-yellowSoft dark:bg-amber-950/60 text-ink dark:text-amber-200 border border-ink/20 dark:border-amber-700">
                Preview Only
              </span>
            )}
          </div>

          <ol
            aria-label="Top 3 class podium"
            className="flex flex-col sm:flex-row items-stretch sm:items-end justify-center gap-4 pt-2"
          >
            {podiumSlots.map(({ entry, place }) => {
              const tier = PODIUM_TIERS[place];
              const TierIcon = tier.icon;
              const isFirst = place === 1;
              const entryName = isTeacherPreview ? (entry.fullName || entry.displayName) : entry.displayName;

              return (
                <li
                  key={entry.rank}
                  className={`flex-1 sm:max-w-[248px] flex flex-col items-center ${
                    isFirst ? 'order-first sm:order-none' : ''
                  }`}
                >
                  {/* Study Pal + Student Identity above the plinth (top 3 only) */}
                  <div className="flex flex-col items-center text-center mb-2.5 w-full px-1">
                    {entry.palStyle && (
                      <PalAvatar
                        style={entry.palStyle}
                        color={entry.palColor}
                        accessory={entry.palAccessory}
                        mood={isFirst ? 'thriving' : 'focused'}
                        size={tier.avatarSize}
                        label={`${entryName}'s study pal ${entry.palName || 'Pip'}`}
                      />
                    )}
                    <div className="mt-1 flex flex-wrap items-center justify-center gap-1.5 max-w-full">
                      <p className="text-sm font-bold text-ink dark:text-chalkboard-chalk leading-snug break-words">
                        {entryName}
                      </p>
                      {entry.currentUser && YOU_BADGE}
                    </div>
                    {entry.palName && (
                      <p className="text-[11px] font-mono text-ink-muted dark:text-chalkboard-muted break-words max-w-full">
                        Pal: {entry.palName}
                      </p>
                    )}
                  </div>

                  {/* Stepped Pedestal Plinth */}
                  <div
                    className={`w-full rounded-t-xl rounded-b-lg border-2 p-3.5 flex flex-col justify-between shadow-paper overflow-hidden ${tier.surfaceClass} ${tier.heightClass} ${
                      entry.currentUser
                        ? 'ring-2 ring-redpen ring-offset-2 ring-offset-paper dark:ring-offset-chalkboard'
                        : ''
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2 text-ink dark:text-chalkboard-chalk">
                      <span className="inline-flex items-center gap-1 font-mono text-[11px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-md bg-paper-card/85 dark:bg-chalkboard-card/85 border border-ink/25 dark:border-chalkboard-border">
                        <TierIcon className="w-3 h-3 shrink-0" aria-hidden="true" />
                        <span>{tier.label}</span>
                      </span>
                      <span className="font-mono text-sm font-extrabold tabular-nums">
                        {entry.percentage}%
                      </span>
                    </div>

                    <div className="flex items-end justify-between mt-3">
                      <span className="inline-flex items-center gap-1 font-mono text-xs font-semibold tabular-nums text-ink/80 dark:text-chalkboard-chalk/85">
                        <Clock className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                        <span>{formatDuration(entry.durationSeconds)}</span>
                      </span>
                      <span
                        aria-hidden="true"
                        className="font-mono text-5xl font-black leading-none tracking-tighter text-ink/15 dark:text-chalkboard-chalk/20 select-none"
                      >
                        0{place}
                      </span>
                    </div>
                  </div>
                </li>
              );
            })}
          </ol>
        </div>
      </NotebookCard>

      {/* Ranks 4 - 10 Scrollable Notebook Table */}
      {restEntries.length > 0 && (
        <div className="space-y-3">
          <div className="flex items-center justify-between gap-2 px-1">
            <h3 className="text-base font-extrabold text-ink dark:text-chalkboard-chalk tracking-tight flex items-center gap-2">
              <Medal className="w-4 h-4 text-ink-blue dark:text-highlighter-yellow" aria-hidden="true" />
              <span>Ranks 4–10</span>
            </h3>
            <span className="text-xs font-mono text-ink-muted dark:text-chalkboard-muted">
              First-attempt results
            </span>
          </div>

          <NotebookTable>
            <NotebookTableHead>
              <tr>
                <NotebookTableHeaderCell className="w-20">Rank</NotebookTableHeaderCell>
                <NotebookTableHeaderCell>Student</NotebookTableHeaderCell>
                <NotebookTableHeaderCell align="right">Time</NotebookTableHeaderCell>
                <NotebookTableHeaderCell align="right">Score</NotebookTableHeaderCell>
              </tr>
            </NotebookTableHead>
            <tbody className="divide-y divide-ink/10 dark:divide-chalkboard-borderSubtle">
              {restEntries.map((entry) => {
                const entryName = isTeacherPreview ? (entry.fullName || entry.displayName) : entry.displayName;
                return (
                  <NotebookTableRow
                    key={entry.rank}
                    hover={!entry.currentUser}
                    className={
                      entry.currentUser
                        ? 'bg-highlighter-yellowSoft/75 dark:bg-highlighter-yellow/15'
                        : ''
                    }
                  >
                    <NotebookTableCell className="font-bold text-ink dark:text-chalkboard-chalk tabular-nums whitespace-nowrap">
                      #{entry.rank}
                    </NotebookTableCell>
                    <NotebookTableCell>
                      <div className="flex flex-wrap items-center gap-1.5 font-sans min-w-[140px]">
                        <span className="text-sm font-bold text-ink dark:text-chalkboard-chalk leading-snug break-words">
                          {entryName}
                        </span>
                        {entry.currentUser && YOU_BADGE}
                      </div>
                    </NotebookTableCell>
                    <NotebookTableCell align="right" className="text-ink-muted dark:text-chalkboard-muted tabular-nums whitespace-nowrap">
                      <span className="inline-flex items-center justify-end gap-1">
                        <Clock className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                        <span>{formatDuration(entry.durationSeconds)}</span>
                      </span>
                    </NotebookTableCell>
                    <NotebookTableCell align="right" className="font-bold text-sm text-ink dark:text-chalkboard-chalk tabular-nums whitespace-nowrap">
                      {entry.percentage}%
                    </NotebookTableCell>
                  </NotebookTableRow>
                );
              })}
            </tbody>
          </NotebookTable>
        </div>
      )}

      {/* Private Pinned "Your Rank" Card for #11+ (no Pal outside top 3) */}
      {!isTeacherPreview && currentUserEntry && currentUserEntry.rank > 10 && (
        <NotebookCard
          bodyClassName="bg-highlighter-yellowSoft/60 dark:bg-highlighter-yellow/10"
        >
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3 min-w-0">
              <span className="px-2.5 py-1 rounded-md bg-paper-card dark:bg-chalkboard-card border-2 border-ink dark:border-chalkboard-border font-mono text-sm font-extrabold tabular-nums text-ink dark:text-chalkboard-chalk shrink-0">
                #{currentUserEntry.rank}
              </span>
              <div className="min-w-0">
                <div className="flex flex-wrap items-center gap-1.5">
                  <p className="text-sm font-extrabold text-ink dark:text-chalkboard-chalk">
                    Your Rank
                  </p>
                  {YOU_BADGE}
                </div>
                <p className="text-xs text-ink-muted dark:text-chalkboard-muted font-mono break-words">
                  {currentUserEntry.displayName} · Visible only to you
                </p>
              </div>
            </div>
            <div className="flex items-center gap-4 shrink-0 font-mono text-xs tabular-nums">
              <span className="inline-flex items-center gap-1 text-ink-muted dark:text-chalkboard-muted">
                <Clock className="w-3.5 h-3.5" aria-hidden="true" />
                <span>{formatDuration(currentUserEntry.durationSeconds)}</span>
              </span>
              <span className="font-extrabold text-sm text-ink dark:text-chalkboard-chalk">
                {currentUserEntry.percentage}%
              </span>
            </div>
          </div>
        </NotebookCard>
      )}
    </div>
  );
}
