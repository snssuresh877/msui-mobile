//! Favourite application ordering and sanitization.

use std::collections::{HashMap, HashSet};

use crate::app::AppEntry;

/// Removes empty entries and duplicates while preserving the user's chosen order.
pub fn sanitize_favourites(favourites: &[String]) -> Vec<String> {
    let mut seen = HashSet::new();
    let mut out = Vec::with_capacity(favourites.len());

    for pkg in favourites {
        let trimmed = pkg.trim();
        if !trimmed.is_empty() && seen.insert(trimmed.to_string()) {
            out.push(trimmed.to_string());
        }
    }

    out
}

/// Appends `package_name` to favourites if not already present.
pub fn add_favourite(favourites: &[String], package_name: &str) -> Vec<String> {
    let mut out = sanitize_favourites(favourites);
    let trimmed = package_name.trim();
    if !trimmed.is_empty() && !out.iter().any(|p| p == trimmed) {
        out.push(trimmed.to_string());
    }
    out
}

/// Removes `package_name` from favourites while preserving remaining order.
pub fn remove_favourite(favourites: &[String], package_name: &str) -> Vec<String> {
    sanitize_favourites(favourites)
        .into_iter()
        .filter(|p| p != package_name)
        .collect()
}

/// Moves an item from `from_index` to `to_index`, clamping cleanly to bounds.
pub fn move_favourite(favourites: &[String], from_index: usize, to_index: usize) -> Vec<String> {
    let mut out = sanitize_favourites(favourites);
    if from_index >= out.len() || to_index >= out.len() || from_index == to_index {
        return out;
    }

    let item = out.remove(from_index);
    out.insert(to_index, item);
    out
}

/// Resolves ordered favourite package identifiers against installed apps,
/// applying optional custom label overrides and filtering disabled/hidden apps.
pub fn resolve_favourites(
    apps: &[AppEntry],
    favourite_packages: &[String],
    hidden_packages: &HashSet<String>,
    label_overrides: &HashMap<String, String>,
) -> Vec<AppEntry> {
    let mut by_pkg: HashMap<&str, &AppEntry> = HashMap::new();
    for app in apps {
        if app.enabled && !hidden_packages.contains(&app.package_name) {
            by_pkg.entry(app.package_name.as_str()).or_insert(app);
        }
    }

    sanitize_favourites(favourite_packages)
        .into_iter()
        .filter_map(|pkg| {
            by_pkg.get(pkg.as_str()).map(|app| {
                let mut cloned = (*app).clone();
                cloned.label = app.effective_label(label_overrides).to_string();
                cloned
            })
        })
        .collect()
}
