//! Application model, filtering, renaming, and sorting.

use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

use crate::search::normalize_text;

/// Stable application representation exchanged with the Android host.
///
/// `package_name` is the stable identifier across label edits and localization.
/// When a package exposes multiple launcher activities, `activity_name`
/// distinguishes them while keeping package-level identity intact.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AppEntry {
    pub package_name: String,
    #[serde(default)]
    pub activity_name: String,
    pub label: String,
    #[serde(default)]
    pub last_used_ms: i64,
    #[serde(default)]
    pub launch_count: u32,
    #[serde(default = "default_true")]
    pub enabled: bool,
    /// Android user profile serial number (0 = primary user; non-zero = work / Dual Messenger).
    #[serde(default)]
    pub user_serial: i64,
}

fn default_true() -> bool {
    true
}

impl AppEntry {
    /// Returns the effective display label, applying any non-empty custom rename.
    pub fn effective_label<'a>(&'a self, overrides: &'a HashMap<String, String>) -> &'a str {
        overrides
            .get(&self.package_name)
            .map(|s| s.trim())
            .filter(|s| !s.is_empty())
            .unwrap_or(&self.label)
    }

    /// Unique key distinguishing multiple launcher activities and work/clone profiles.
    pub fn instance_key(&self) -> String {
        let base = if self.activity_name.is_empty() {
            self.package_name.clone()
        } else {
            format!("{}/{}", self.package_name, self.activity_name)
        };
        if self.user_serial == 0 {
            base
        } else {
            format!("{}@{}", base, self.user_serial)
        }
    }
}

/// Configurable sorting order for the application drawer.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum SortMode {
    #[default]
    Alphabetical,
    Recent,
    MostUsed,
}

/// Filtering and display options applied when building the drawer list.
#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct AppFilterOptions {
    #[serde(default)]
    pub hidden_packages: HashSet<String>,
    #[serde(default)]
    pub focus_hidden_packages: HashSet<String>,
    #[serde(default)]
    pub label_overrides: HashMap<String, String>,
    #[serde(default)]
    pub include_hidden: bool,
    #[serde(default)]
    pub include_disabled: bool,
    #[serde(default)]
    pub sort: SortMode,
}

/// Filters disabled/hidden/focus-hidden apps, applies custom label overrides,
/// and sorts according to `options.sort`.
pub fn filter_and_sort_apps(apps: &[AppEntry], options: &AppFilterOptions) -> Vec<AppEntry> {
    let mut result: Vec<AppEntry> = apps
        .iter()
        .filter(|app| options.include_disabled || app.enabled)
        .filter(|app| {
            if options.include_hidden {
                return true;
            }
            !options.hidden_packages.contains(&app.package_name)
                && !options.focus_hidden_packages.contains(&app.package_name)
        })
        .cloned()
        .map(|mut app| {
            if let Some(custom) = options.label_overrides.get(&app.package_name) {
                let trimmed = custom.trim();
                if !trimmed.is_empty() {
                    app.label = trimmed.to_string();
                }
            }
            app
        })
        .collect();

    sort_apps(&mut result, options.sort);
    result
}

/// Sorts an app slice in place with deterministic tie-breaking.
pub fn sort_apps(apps: &mut [AppEntry], mode: SortMode) {
    apps.sort_by(|a, b| {
        let cmp = match mode {
            SortMode::Alphabetical => std::cmp::Ordering::Equal,
            SortMode::Recent => b.last_used_ms.cmp(&a.last_used_ms),
            SortMode::MostUsed => b
                .launch_count
                .cmp(&a.launch_count)
                .then_with(|| b.last_used_ms.cmp(&a.last_used_ms)),
        };
        cmp.then_with(|| {
            normalize_text(&a.label).cmp(&normalize_text(&b.label))
        })
        .then_with(|| a.package_name.cmp(&b.package_name))
        .then_with(|| a.activity_name.cmp(&b.activity_name))
        .then_with(|| a.user_serial.cmp(&b.user_serial))
    });
}
