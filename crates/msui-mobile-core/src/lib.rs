//! MSUI Mobile Core — portable, Android-free launcher business logic.
//!
//! Responsibilities:
//! - Search normalization, fuzzy matching, ranking, and recent searches
//! - Application filtering, label overrides, and configurable sorting
//! - Alphabetical edge indexing and section grouping
//! - Favourite ordering logic
//! - JSON configuration parsing, validation, defaults, and safe merging
//! - Digital wellbeing usage aggregation, goals, and focus session evaluation
//! - Time-of-day greeting formatting
//!
//! This crate intentionally has zero Android or JNI dependencies so it can be
//! tested natively on Linux/CI with `cargo test`.

pub mod app;
pub mod config;
pub mod favourites;
pub mod greeting;
pub mod index;
pub mod math;
pub mod search;
pub mod wellbeing;

pub use app::{AppEntry, AppFilterOptions, SortMode, filter_and_sort_apps};
pub use config::{
    AppsConfig, ConfigError, ConfigValidationResult, FocusConfig, GestureAction, GesturesConfig,
    HomeConfig, HomeLayout, IconShape, LauncherConfig, ThemeConfig, ThemeMode, TypographyConfig,
    merge_config_patch, parse_and_validate_config,
};
pub use favourites::{
    add_favourite, move_favourite, remove_favourite, resolve_favourites, sanitize_favourites,
};
pub use greeting::format_greeting;
pub use index::{AppSection, IndexEntry, build_alphabetical_index, group_by_initial};
pub use math::evaluate_math;
pub use search::{
    SearchResult, normalize_text, record_recent_search, search_apps,
};
pub use wellbeing::{
    DailyUsageGoal, FocusEvaluation, FocusSchedule, FocusSession, UsageRecord, UsageSummary,
    aggregate_usage, evaluate_focus_state, is_schedule_active,
};
