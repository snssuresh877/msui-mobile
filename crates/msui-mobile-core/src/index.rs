//! Alphabetical edge indexing and section grouping for fast drawer navigation.

use serde::{Deserialize, Serialize};

use crate::app::AppEntry;
use crate::search::normalize_text;

/// One item on the alphabetical edge navigation rail.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct IndexEntry {
    pub letter: String,
    pub first_index: usize,
    pub count: usize,
}

/// Grouped section of applications sharing an initial bucket.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AppSection {
    pub letter: String,
    pub start_index: usize,
    pub apps: Vec<AppEntry>,
}

/// Returns the section bucket character for an application label.
/// ASCII letters map to `A`-`Z`, digits/punctuation map to `#`.
pub fn section_letter(label: &str) -> String {
    let normalized = normalize_text(label);
    match normalized.chars().next() {
        Some(ch) if ch.is_ascii_alphabetic() => ch.to_ascii_uppercase().to_string(),
        _ => "#".to_string(),
    }
}

/// Builds a compact edge index mapping each present initial letter to its
/// first position in `apps` (assumed sorted alphabetically).
pub fn build_alphabetical_index(apps: &[AppEntry]) -> Vec<IndexEntry> {
    let mut index: Vec<IndexEntry> = Vec::new();

    for (pos, app) in apps.iter().enumerate() {
        let letter = section_letter(&app.label);
        if let Some(last) = index.last_mut()
            && last.letter == letter
        {
            last.count += 1;
            continue;
        }
        index.push(IndexEntry {
            letter,
            first_index: pos,
            count: 1,
        });
    }

    index
}

/// Groups an already-sorted app slice into alphabetical sections.
pub fn group_by_initial(apps: &[AppEntry]) -> Vec<AppSection> {
    let mut sections: Vec<AppSection> = Vec::new();

    for (pos, app) in apps.iter().enumerate() {
        let letter = section_letter(&app.label);
        if let Some(last) = sections.last_mut()
            && last.letter == letter
        {
            last.apps.push(app.clone());
            continue;
        }
        sections.push(AppSection {
            letter,
            start_index: pos,
            apps: vec![app.clone()],
        });
    }

    sections
}
