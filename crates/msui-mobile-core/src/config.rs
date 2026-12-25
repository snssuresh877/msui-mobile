//! Documented JSON configuration schema, validation, and safe merging.

use serde::{Deserialize, Serialize};
use thiserror::Error;

use crate::app::SortMode;
use crate::wellbeing::FocusSchedule;

/// Validation or parsing error returned when reading configuration JSON.
#[derive(Debug, Error, Clone, PartialEq, Eq)]
pub enum ConfigError {
    #[error("Invalid JSON syntax: {0}")]
    InvalidJson(String),
    #[error("Validation failed: {0}")]
    Validation(String),
}

/// Result wrapper serialized across JNI so the UI can show actionable errors.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ConfigValidationResult {
    pub valid: bool,
    pub errors: Vec<String>,
    pub warnings: Vec<String>,
    pub normalized_json: Option<String>,
}

/// Top-level launcher configuration matching the MSUI Mobile specification.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct LauncherConfig {
    pub schema_version: u32,
    pub theme: ThemeConfig,
    pub typography: TypographyConfig,
    pub home: HomeConfig,
    pub apps: AppsConfig,
    pub gestures: GesturesConfig,
    pub focus: FocusConfig,
    pub user_name: String,
    pub reduced_motion: bool,
}

impl Default for LauncherConfig {
    fn default() -> Self {
        Self {
            schema_version: 1,
            theme: ThemeConfig::default(),
            typography: TypographyConfig::default(),
            home: HomeConfig::default(),
            apps: AppsConfig::default(),
            gestures: GesturesConfig::default(),
            focus: FocusConfig::default(),
            user_name: String::new(),
            reduced_motion: false,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum ThemeMode {
    #[default]
    Amoled,
    DarkGrey,
    MinimalLight,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct ThemeConfig {
    pub mode: ThemeMode,
    pub background: String,
    pub text: String,
    pub secondary_text: String,
    pub accent: String,
    pub high_contrast: bool,
}

impl Default for ThemeConfig {
    fn default() -> Self {
        Self {
            mode: ThemeMode::Amoled,
            background: "#000000".to_string(),
            text: "#FFFFFF".to_string(),
            secondary_text: "#8E8E93".to_string(),
            accent: "#A78BFA".to_string(),
            high_contrast: false,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct TypographyConfig {
    pub font_family: String,
    pub base_text_sp: f32,
    pub favourite_text_sp: f32,
    pub line_spacing: f32,
    pub app_spacing_dp: f32,
}

impl Default for TypographyConfig {
    fn default() -> Self {
        Self {
            font_family: "sans".to_string(),
            base_text_sp: 16.0,
            favourite_text_sp: 24.0,
            line_spacing: 1.25,
            app_spacing_dp: 14.0,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum HomeLayout {
    #[default]
    TextOnly,
    Compact,
    Centered,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct HomeConfig {
    pub layout: HomeLayout,
    pub show_clock: bool,
    pub show_date: bool,
    pub show_greeting: bool,
    pub show_search_button: bool,
    pub show_drawer_hint: bool,
    pub use_24_hour_clock: bool,
    pub max_favourites: u32,
    pub thumb_zone_align: bool,
    pub show_notification_previews: bool,
    pub oled_burnin_shift: bool,
}

impl Default for HomeConfig {
    fn default() -> Self {
        Self {
            layout: HomeLayout::TextOnly,
            show_clock: true,
            show_date: true,
            show_greeting: true,
            show_search_button: true,
            show_drawer_hint: true,
            use_24_hour_clock: true,
            max_favourites: 12,
            thumb_zone_align: true,
            show_notification_previews: true,
            oled_burnin_shift: true,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum IconShape {
    #[default]
    Original,
    Circle,
    Rounded,
    Squircle,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AppsConfig {
    pub show_icons: bool,
    pub icon_shape: IconShape,
    pub icon_pack_package: String,
    pub monochrome_icons: bool,
    pub sort: SortMode,
    pub show_recent_apps: bool,
    pub show_recent_searches: bool,
    pub show_alphabet_rail: bool,
    pub show_section_headers: bool,
    pub show_favourite_indicator: bool,
    pub auto_open_keyboard: bool,
    pub auto_launch_single_match: bool,
}

impl Default for AppsConfig {
    fn default() -> Self {
        Self {
            show_icons: false,
            icon_shape: IconShape::Original,
            icon_pack_package: String::new(),
            monochrome_icons: false,
            sort: SortMode::Alphabetical,
            show_recent_apps: true,
            show_recent_searches: true,
            show_alphabet_rail: true,
            show_section_headers: true,
            show_favourite_indicator: true,
            auto_open_keyboard: false,
            auto_launch_single_match: false,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum GestureAction {
    None,
    OpenDrawer,
    OpenSearch,
    ExpandNotifications,
    OpenWellbeing,
    OpenSettings,
    LockScreen,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct GesturesConfig {
    pub swipe_up: GestureAction,
    pub swipe_down: GestureAction,
    pub swipe_left: GestureAction,
    pub swipe_right: GestureAction,
    pub double_tap: GestureAction,
}

impl Default for GesturesConfig {
    fn default() -> Self {
        Self {
            swipe_up: GestureAction::OpenDrawer,
            swipe_down: GestureAction::ExpandNotifications,
            swipe_left: GestureAction::OpenWellbeing,
            swipe_right: GestureAction::OpenSearch,
            double_tap: GestureAction::LockScreen,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct FocusConfig {
    pub enabled: bool,
    pub daily_goal_minutes: u32,
    pub reminder_interval_minutes: u32,
    pub hide_distracting_apps: bool,
    pub distracting_packages: Vec<String>,
    pub schedules: Vec<FocusSchedule>,
}

impl Default for FocusConfig {
    fn default() -> Self {
        Self {
            enabled: false,
            daily_goal_minutes: 120,
            reminder_interval_minutes: 30,
            hide_distracting_apps: true,
            distracting_packages: Vec::new(),
            schedules: Vec::new(),
        }
    }
}

const SUPPORTED_FONTS: &[&str] = &["sans", "mono", "serif", "system"];

/// Returns `true` if `color` is a valid `#RRGGBB` or `#AARRGGBB` hex color.
pub fn is_valid_hex_color(color: &str) -> bool {
    let hex = match color.strip_prefix('#') {
        Some(rest) => rest,
        None => return false,
    };
    (hex.len() == 6 || hex.len() == 8) && hex.bytes().all(|b| b.is_ascii_hexdigit())
}

/// Validates a parsed `LauncherConfig`, collecting both hard errors and warnings.
pub fn validate_config(cfg: &LauncherConfig) -> (Vec<String>, Vec<String>) {
    let mut errors = Vec::new();
    let mut warnings = Vec::new();

    if cfg.schema_version == 0 || cfg.schema_version > 1 {
        errors.push(format!(
            "Unsupported schema_version {} (supported: 1)",
            cfg.schema_version
        ));
    }

    for (name, value) in [
        ("theme.background", &cfg.theme.background),
        ("theme.text", &cfg.theme.text),
        ("theme.secondary_text", &cfg.theme.secondary_text),
        ("theme.accent", &cfg.theme.accent),
    ] {
        if !is_valid_hex_color(value) {
            errors.push(format!("{name} must be #RRGGBB or #AARRGGBB, got '{value}'"));
        }
    }

    if !SUPPORTED_FONTS.contains(&cfg.typography.font_family.as_str()) {
        warnings.push(format!(
            "Unknown typography.font_family '{}' — falling back to 'sans'",
            cfg.typography.font_family
        ));
    }

    if !(11.0..=32.0).contains(&cfg.typography.base_text_sp) {
        errors.push("typography.base_text_sp must be between 11.0 and 32.0".to_string());
    }
    if !(14.0..=48.0).contains(&cfg.typography.favourite_text_sp) {
        errors.push("typography.favourite_text_sp must be between 14.0 and 48.0".to_string());
    }
    if !(1.0..=2.2).contains(&cfg.typography.line_spacing) {
        errors.push("typography.line_spacing must be between 1.0 and 2.2".to_string());
    }
    if !(4.0..=40.0).contains(&cfg.typography.app_spacing_dp) {
        errors.push("typography.app_spacing_dp must be between 4.0 and 40.0".to_string());
    }

    if cfg.home.max_favourites == 0 || cfg.home.max_favourites > 30 {
        errors.push("home.max_favourites must be between 1 and 30".to_string());
    }

    if cfg.focus.daily_goal_minutes > 1440 {
        errors.push("focus.daily_goal_minutes cannot exceed 1440".to_string());
    }
    if cfg.focus.reminder_interval_minutes > 240 {
        errors.push("focus.reminder_interval_minutes cannot exceed 240".to_string());
    }

    for (idx, schedule) in cfg.focus.schedules.iter().enumerate() {
        if schedule.start_minute_of_day >= 1440 || schedule.end_minute_of_day >= 1440 {
            errors.push(format!(
                "focus.schedules[{idx}] times must be in 0..1439"
            ));
        }
        if schedule.days_mask == 0 {
            warnings.push(format!(
                "focus.schedules[{idx}] '{}' has no active days selected",
                schedule.name
            ));
        }
    }

    if cfg.user_name.chars().count() > 40 {
        errors.push("user_name must be 40 characters or fewer".to_string());
    }

    (errors, warnings)
}

/// Parses JSON (allowing partial configs by filling unspecified fields with defaults),
/// validates constraints, and returns a normalized pretty-printed JSON snapshot.
pub fn parse_and_validate_config(raw_json: &str) -> ConfigValidationResult {
    let parsed: LauncherConfig = match serde_json::from_str(raw_json) {
        Ok(cfg) => cfg,
        Err(err) => {
            return ConfigValidationResult {
                valid: false,
                errors: vec![format!("Invalid JSON syntax: {err}")],
                warnings: Vec::new(),
                normalized_json: None,
            };
        }
    };

    let (errors, warnings) = validate_config(&parsed);
    if !errors.is_empty() {
        return ConfigValidationResult {
            valid: false,
            errors,
            warnings,
            normalized_json: None,
        };
    }

    let normalized_json = serde_json::to_string_pretty(&parsed).ok();
    ConfigValidationResult {
        valid: true,
        errors,
        warnings,
        normalized_json,
    }
}

/// Safely merges a partial JSON patch onto an existing valid config and re-validates.
pub fn merge_config_patch(base_json: &str, patch_json: &str) -> ConfigValidationResult {
    let mut base_val: serde_json::Value = match serde_json::from_str(base_json) {
        Ok(v) => v,
        Err(err) => {
            return ConfigValidationResult {
                valid: false,
                errors: vec![format!("Base config JSON invalid: {err}")],
                warnings: Vec::new(),
                normalized_json: None,
            };
        }
    };

    let patch_val: serde_json::Value = match serde_json::from_str(patch_json) {
        Ok(v) => v,
        Err(err) => {
            return ConfigValidationResult {
                valid: false,
                errors: vec![format!("Patch JSON invalid: {err}")],
                warnings: Vec::new(),
                normalized_json: None,
            };
        }
    };

    json_merge(&mut base_val, patch_val);
    match serde_json::to_string(&base_val) {
        Ok(merged) => parse_and_validate_config(&merged),
        Err(err) => ConfigValidationResult {
            valid: false,
            errors: vec![format!("Failed to serialize merged config: {err}")],
            warnings: Vec::new(),
            normalized_json: None,
        },
    }
}

fn json_merge(base: &mut serde_json::Value, patch: serde_json::Value) {
    match (base, patch) {
        (serde_json::Value::Object(base_map), serde_json::Value::Object(patch_map)) => {
            for (k, v) in patch_map {
                json_merge(base_map.entry(k).or_insert(serde_json::Value::Null), v);
            }
        }
        (base_slot, patch_val) => {
            *base_slot = patch_val;
        }
    }
}
