//! Digital wellbeing usage aggregation, daily goals, and focus session calculations.

use serde::{Deserialize, Serialize};
use std::collections::HashMap;

/// Raw foreground usage record supplied by Android's `UsageStatsManager`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct UsageRecord {
    pub package_name: String,
    #[serde(default)]
    pub label: String,
    pub total_foreground_ms: u64,
    #[serde(default)]
    pub launch_count: u32,
}

/// Aggregated per-app usage row sorted by duration descending.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AppUsageRow {
    pub package_name: String,
    pub label: String,
    pub total_foreground_ms: u64,
    pub launch_count: u32,
    pub share_percent: u8,
}

/// Daily goal evaluation snapshot.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DailyUsageGoal {
    pub goal_minutes: u32,
    pub used_minutes: u32,
    pub remaining_minutes: u32,
    pub exceeded: bool,
    pub progress_percent: u16,
}

/// Aggregated summary for a day or week window.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct UsageSummary {
    pub total_foreground_ms: u64,
    pub total_minutes: u32,
    pub top_apps: Vec<AppUsageRow>,
    pub goal: Option<DailyUsageGoal>,
    pub reminder_due: bool,
}

/// Manual timed focus session stored locally.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FocusSession {
    pub active: bool,
    pub started_at_ms: i64,
    pub ends_at_ms: i64,
    #[serde(default)]
    pub label: String,
}

/// Recurring weekly focus schedule.
/// `days_mask` uses bit 0 = Monday .. bit 6 = Sunday.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FocusSchedule {
    pub name: String,
    pub enabled: bool,
    pub start_minute_of_day: u16,
    pub end_minute_of_day: u16,
    pub days_mask: u8,
}

/// Combined focus evaluation returned to the launcher UI.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FocusEvaluation {
    pub in_focus: bool,
    pub reason: String,
    pub remaining_seconds: u64,
    pub should_hide_distracting: bool,
}

/// Aggregates duplicate package entries, ranks most-used apps, evaluates goal progress,
/// and determines whether a distraction reminder should be shown.
pub fn aggregate_usage(
    records: &[UsageRecord],
    daily_goal_minutes: u32,
    reminder_interval_minutes: u32,
    max_top_apps: usize,
) -> UsageSummary {
    let mut grouped: HashMap<&str, (String, u64, u32)> = HashMap::new();

    for rec in records {
        if rec.total_foreground_ms == 0 && rec.launch_count == 0 {
            continue;
        }
        let entry = grouped
            .entry(rec.package_name.as_str())
            .or_insert_with(|| {
                let initial_label = if rec.label.is_empty() {
                    rec.package_name.clone()
                } else {
                    rec.label.clone()
                };
                (initial_label, 0, 0)
            });
        if entry.0 == rec.package_name && !rec.label.is_empty() {
            entry.0 = rec.label.clone();
        }
        entry.1 = entry.1.saturating_add(rec.total_foreground_ms);
        entry.2 = entry.2.saturating_add(rec.launch_count);
    }

    let total_foreground_ms: u64 = grouped.values().map(|(_, ms, _)| *ms).sum();
    let total_minutes = (total_foreground_ms / 60_000) as u32;

    let mut rows: Vec<AppUsageRow> = grouped
        .into_iter()
        .map(|(pkg, (label, ms, count))| {
            let share = if total_foreground_ms > 0 {
                ((ms as u128 * 100) / total_foreground_ms as u128).min(100) as u8
            } else {
                0
            };
            AppUsageRow {
                package_name: pkg.to_string(),
                label,
                total_foreground_ms: ms,
                launch_count: count,
                share_percent: share,
            }
        })
        .collect();

    rows.sort_by(|a, b| {
        b.total_foreground_ms
            .cmp(&a.total_foreground_ms)
            .then_with(|| a.label.cmp(&b.label))
    });

    if max_top_apps > 0 && rows.len() > max_top_apps {
        rows.truncate(max_top_apps);
    }

    let goal = if daily_goal_minutes > 0 {
        let exceeded = total_minutes > daily_goal_minutes;
        let remaining = daily_goal_minutes.saturating_sub(total_minutes);
        let progress = ((total_minutes as u64 * 100) / daily_goal_minutes as u64).min(999) as u16;
        Some(DailyUsageGoal {
            goal_minutes: daily_goal_minutes,
            used_minutes: total_minutes,
            remaining_minutes: remaining,
            exceeded,
            progress_percent: progress,
        })
    } else {
        None
    };

    let reminder_due = reminder_interval_minutes > 0
        && total_minutes > 0
        && total_minutes % reminder_interval_minutes == 0;

    UsageSummary {
        total_foreground_ms,
        total_minutes,
        top_apps: rows,
        goal,
        reminder_due,
    }
}

/// Checks whether a recurring `FocusSchedule` is active at `(day_of_week, minute_of_day)`.
///
/// `day_of_week`: 0 = Monday .. 6 = Sunday.
/// Handles overnight schedules (e.g. 22:00 -> 07:00) cleanly by checking the
/// previous day's bit when before midnight wrap-around.
pub fn is_schedule_active(
    schedule: &FocusSchedule,
    day_of_week: u8,
    minute_of_day: u16,
) -> bool {
    if !schedule.enabled || schedule.days_mask == 0 || day_of_week > 6 {
        return false;
    }

    let today_bit = 1u8 << day_of_week;
    let prev_day = (day_of_week + 6) % 7;
    let prev_bit = 1u8 << prev_day;

    if schedule.start_minute_of_day == schedule.end_minute_of_day {
        // Equal start/end means all-day for selected days.
        return (schedule.days_mask & today_bit) != 0;
    }

    if schedule.start_minute_of_day < schedule.end_minute_of_day {
        (schedule.days_mask & today_bit) != 0
            && minute_of_day >= schedule.start_minute_of_day
            && minute_of_day < schedule.end_minute_of_day
    } else {
        // Overnight range: active from start..1440 on start day OR 0..end on next day.
        ((schedule.days_mask & today_bit) != 0 && minute_of_day >= schedule.start_minute_of_day)
            || ((schedule.days_mask & prev_bit) != 0 && minute_of_day < schedule.end_minute_of_day)
    }
}

/// Evaluates whether the launcher is currently inside a manual or scheduled focus session.
pub fn evaluate_focus_state(
    focus_enabled: bool,
    hide_distracting: bool,
    manual_session: Option<&FocusSession>,
    schedules: &[FocusSchedule],
    now_ms: i64,
    day_of_week: u8,
    minute_of_day: u16,
) -> FocusEvaluation {
    if !focus_enabled {
        return FocusEvaluation {
            in_focus: false,
            reason: String::new(),
            remaining_seconds: 0,
            should_hide_distracting: false,
        };
    }

    if let Some(session) = manual_session
        && session.active
        && session.ends_at_ms > now_ms
    {
        let remaining_seconds = ((session.ends_at_ms - now_ms) / 1000) as u64;
        let reason = if session.label.trim().is_empty() {
            "Focus session".to_string()
        } else {
            session.label.clone()
        };
        return FocusEvaluation {
            in_focus: true,
            reason,
            remaining_seconds,
            should_hide_distracting: hide_distracting,
        };
    }

    if let Some(schedule) = schedules
        .iter()
        .find(|s| is_schedule_active(s, day_of_week, minute_of_day))
    {
        let remaining_minutes = if schedule.end_minute_of_day > minute_of_day {
            schedule.end_minute_of_day - minute_of_day
        } else {
            (1440 - minute_of_day) + schedule.end_minute_of_day
        };
        return FocusEvaluation {
            in_focus: true,
            reason: schedule.name.clone(),
            remaining_seconds: remaining_minutes as u64 * 60,
            should_hide_distracting: hide_distracting,
        };
    }

    FocusEvaluation {
        in_focus: false,
        reason: String::new(),
        remaining_seconds: 0,
        should_hide_distracting: false,
    }
}
