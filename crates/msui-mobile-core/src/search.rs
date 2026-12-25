//! Fast, allocation-conscious search normalization, fuzzy matching, and ranking.

use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

use crate::app::AppEntry;

/// Ranked search result returned to the UI layer.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SearchResult {
    pub app: AppEntry,
    pub score: i64,
    pub matched_indices: Vec<usize>,
    pub is_favourite: bool,
}

/// Normalizes text for case-insensitive and punctuation-tolerant matching.
///
/// Folds ASCII uppercase to lowercase, collapses repeated whitespace, and trims.
/// For common Latin accented characters, folds them to their ASCII base so
/// searches like "cafe" match "Café".
pub fn normalize_text(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    let mut prev_space = true;

    for ch in input.chars() {
        let mapped = fold_char(ch);
        if mapped.is_whitespace() || mapped == '-' || mapped == '_' || mapped == '.' {
            if !prev_space {
                out.push(' ');
                prev_space = true;
            }
        } else {
            out.push(mapped);
            prev_space = false;
        }
    }

    if out.ends_with(' ') {
        out.pop();
    }
    out
}

fn fold_char(ch: char) -> char {
    let lower = ch.to_ascii_lowercase();
    match lower {
        'à' | 'á' | 'â' | 'ã' | 'ä' | 'å' | 'À' | 'Á' | 'Â' | 'Ã' | 'Ä' | 'Å' => 'a',
        'ç' | 'Ç' => 'c',
        'è' | 'é' | 'ê' | 'ë' | 'È' | 'É' | 'Ê' | 'Ë' => 'e',
        'ì' | 'í' | 'î' | 'ï' | 'Ì' | 'Í' | 'Î' | 'Ï' => 'i',
        'ñ' | 'Ñ' => 'n',
        'ò' | 'ó' | 'ô' | 'õ' | 'ö' | 'ø' | 'Ò' | 'Ó' | 'Ô' | 'Õ' | 'Ö' | 'Ø' => 'o',
        'ù' | 'ú' | 'û' | 'ü' | 'Ù' | 'Ú' | 'Û' | 'Ü' => 'u',
        'ý' | 'ÿ' | 'Ý' => 'y',
        other => {
            if other.is_ascii() {
                other
            } else {
                other.to_lowercase().next().unwrap_or(other)
            }
        }
    }
}

/// Computes a fuzzy subsequence match score and matched character indices
/// against `target`. Returns `None` if `query` is not a subsequence of `target`.
pub fn fuzzy_match(query: &str, target: &str) -> Option<(i64, Vec<usize>)> {
    if query.is_empty() {
        return Some((0, Vec::new()));
    }

    let q_chars: Vec<char> = query.chars().collect();
    let t_chars: Vec<char> = target.chars().collect();

    if q_chars.len() > t_chars.len() {
        return None;
    }

    // Fast path: exact match
    if q_chars == t_chars {
        let indices = (0..t_chars.len()).collect();
        return Some((1000, indices));
    }

    // Fast path: exact prefix match
    if t_chars.starts_with(&q_chars) {
        let indices = (0..q_chars.len()).collect();
        let length_bonus = 200 - (t_chars.len() as i64 - q_chars.len() as i64).min(150);
        return Some((750 + length_bonus, indices));
    }

    // Substring match at word boundary or inside target
    if let Some(pos) = find_subslice(&t_chars, &q_chars) {
        let indices = (pos..pos + q_chars.len()).collect();
        let at_word_start = pos == 0 || t_chars[pos - 1] == ' ';
        let base = if at_word_start { 680 } else { 520 };
        let penalty = (pos as i64).min(60) + (t_chars.len() as i64 - q_chars.len() as i64).min(80);
        return Some((base - penalty, indices));
    }

    // General subsequence match with word-boundary & consecutive bonuses
    let mut indices = Vec::with_capacity(q_chars.len());
    let mut q_idx = 0usize;
    let mut score: i64 = 100;
    let mut last_match: Option<usize> = None;

    for (t_idx, &tc) in t_chars.iter().enumerate() {
        if q_idx < q_chars.len() && tc == q_chars[q_idx] {
            indices.push(t_idx);

            let is_word_start = t_idx == 0 || t_chars[t_idx - 1] == ' ';
            if is_word_start {
                score += 45;
            }
            if let Some(prev) = last_match {
                if t_idx == prev + 1 {
                    score += 35;
                } else {
                    let gap = (t_idx - prev - 1) as i64;
                    score -= gap.min(20) * 3;
                }
            } else {
                // Penalize late first match slightly
                score -= (t_idx as i64).min(30);
            }

            last_match = Some(t_idx);
            q_idx += 1;
        }
    }

    if q_idx == q_chars.len() {
        // Prefer shorter labels when match quality is otherwise equal
        score -= (t_chars.len() as i64 - q_chars.len() as i64).min(60);
        Some((score.max(1), indices))
    } else {
        None
    }
}

fn find_subslice(haystack: &[char], needle: &[char]) -> Option<usize> {
    haystack.windows(needle.len()).position(|w| w == needle)
}

/// Computes acronym initials from normalized words, e.g. "google maps" -> "gm".
fn acronym(normalized: &str) -> String {
    normalized
        .split_whitespace()
        .filter_map(|word| word.chars().next())
        .collect()
}

/// Searches and ranks installed apps.
///
/// Ranking priority:
/// 1. Label exact / prefix / word-boundary / substring / fuzzy match
/// 2. Acronym match (e.g., "gm" -> "Google Maps")
/// 3. Package name match (lower weight fallback)
/// 4. Small tie-breaking boosts for favourites, launch count, and recency
pub fn search_apps(
    apps: &[AppEntry],
    query: &str,
    favourites: &HashSet<String>,
    hidden: &HashSet<String>,
    label_overrides: &HashMap<String, String>,
    include_hidden: bool,
    max_results: usize,
) -> Vec<SearchResult> {
    let norm_query = normalize_text(query);
    let compact_query: String = norm_query.chars().filter(|c| !c.is_whitespace()).collect();

    let mut results = Vec::new();

    for app in apps {
        if !app.enabled {
            continue;
        }
        if !include_hidden && hidden.contains(&app.package_name) {
            continue;
        }

        let effective = app.effective_label(label_overrides);
        let norm_label = normalize_text(effective);
        let norm_pkg = normalize_text(&app.package_name);
        let is_fav = favourites.contains(&app.package_name);

        let (base_score, matched_indices) = if norm_query.is_empty() {
            (0, Vec::new())
        } else {
            let label_match = fuzzy_match(&norm_query, &norm_label)
                .or_else(|| fuzzy_match(&compact_query, &norm_label))
                .map(|(s, idx)| (s + 200, idx));

            let acr = acronym(&norm_label);
            let acr_match = if compact_query.len() >= 2 && acr.starts_with(&compact_query) {
                Some((560 - (acr.len() as i64 - compact_query.len() as i64).min(40), Vec::new()))
            } else {
                None
            };

            // Package-name fallback requires 3+ chars and an exact substring match,
            // and is capped strictly below every visible label match (<= 90).
            let pkg_match = if compact_query.len() >= 3 && norm_pkg.contains(&compact_query) {
                fuzzy_match(&compact_query, &norm_pkg)
                    .map(|(s, _)| ((s / 12).clamp(1, 90), Vec::new()))
            } else {
                None
            };

            match best_match(label_match, acr_match, pkg_match) {
                Some(m) => m,
                None => continue,
            }
        };

        let mut score = base_score;
        if is_fav {
            score += if norm_query.is_empty() { 500 } else { 40 };
        }
        score += (app.launch_count as i64).min(100);
        if app.last_used_ms > 0 {
            score += 5;
        }

        let mut out_app = app.clone();
        out_app.label = effective.to_string();

        results.push(SearchResult {
            app: out_app,
            score,
            matched_indices,
            is_favourite: is_fav,
        });
    }

    results.sort_by(|a, b| {
        b.score
            .cmp(&a.score)
            .then_with(|| b.app.last_used_ms.cmp(&a.app.last_used_ms))
            .then_with(|| normalize_text(&a.app.label).cmp(&normalize_text(&b.app.label)))
            .then_with(|| a.app.package_name.cmp(&b.app.package_name))
    });

    if max_results > 0 && results.len() > max_results {
        results.truncate(max_results);
    }

    results
}

fn best_match(
    a: Option<(i64, Vec<usize>)>,
    b: Option<(i64, Vec<usize>)>,
    c: Option<(i64, Vec<usize>)>,
) -> Option<(i64, Vec<usize>)> {
    [a, b, c]
        .into_iter()
        .flatten()
        .max_by_key(|(score, _)| *score)
}

/// Inserts `query` at the front of `history` (deduplicated, case-insensitive)
/// and caps length at `max_items`.
pub fn record_recent_search(history: &[String], query: &str, max_items: usize) -> Vec<String> {
    let trimmed = query.trim();
    if trimmed.is_empty() || max_items == 0 {
        return history.iter().take(max_items).cloned().collect();
    }

    let norm = normalize_text(trimmed);
    let mut updated = Vec::with_capacity(max_items.min(history.len() + 1));
    updated.push(trimmed.to_string());

    for item in history {
        if updated.len() >= max_items {
            break;
        }
        if normalize_text(item) != norm {
            updated.push(item.clone());
        }
    }

    updated
}
