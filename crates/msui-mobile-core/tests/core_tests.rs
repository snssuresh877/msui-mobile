use msui_mobile_core::*;
use std::collections::{HashMap, HashSet};

fn sample_apps() -> Vec<AppEntry> {
    vec![
        AppEntry {
            package_name: "com.google.android.apps.maps".into(),
            activity_name: "com.google.android.maps.MapsActivity".into(),
            label: "Google Maps".into(),
            last_used_ms: 1000,
            launch_count: 15,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "org.mozilla.firefox".into(),
            activity_name: ".App".into(),
            label: "Firefox".into(),
            last_used_ms: 5000,
            launch_count: 42,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.samsung.android.dialer".into(),
            activity_name: ".DialtactsActivity".into(),
            label: "Phone".into(),
            last_used_ms: 4000,
            launch_count: 60,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.example.cafe".into(),
            activity_name: ".Main".into(),
            label: "Café Notes".into(),
            last_used_ms: 2000,
            launch_count: 8,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.example.social".into(),
            activity_name: ".Feed".into(),
            label: "SocialApp".into(),
            last_used_ms: 6000,
            launch_count: 90,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.example.disabled".into(),
            activity_name: ".Main".into(),
            label: "Disabled Tool".into(),
            last_used_ms: 0,
            launch_count: 0,
            enabled: false,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.example.num".into(),
            activity_name: ".Main".into(),
            label: "1Password".into(),
            last_used_ms: 3000,
            launch_count: 20,
            enabled: true,
            user_serial: 0,
        },
    ]
}

#[test]
fn normalization_folds_case_accents_and_separators() {
    assert_eq!(normalize_text("  Café-Notes.v2  "), "cafe notes v2");
    assert_eq!(normalize_text("GOOGLE___MAPS"), "google maps");
    assert_eq!(normalize_text("   "), "");
}

#[test]
fn search_handles_exact_prefix_fuzzy_acronym_and_accents() {
    let apps = sample_apps();
    let favs: HashSet<String> = ["org.mozilla.firefox".into()].into_iter().collect();
    let hidden: HashSet<String> = ["com.example.social".into()].into_iter().collect();
    let overrides = HashMap::new();

    // Accent-insensitive prefix match
    let cafe = search_apps(&apps, "cafe", &favs, &hidden, &overrides, false, 10);
    assert_eq!(cafe.len(), 1);
    assert_eq!(cafe[0].app.package_name, "com.example.cafe");

    // Acronym match ("gm" -> "Google Maps")
    let gm = search_apps(&apps, "gm", &favs, &hidden, &overrides, false, 10);
    assert!(!gm.is_empty());
    assert_eq!(gm[0].app.package_name, "com.google.android.apps.maps");

    // Fuzzy subsequence match ("frfx" -> "Firefox")
    let fuzzy = search_apps(&apps, "frfx", &favs, &hidden, &overrides, false, 10);
    assert_eq!(fuzzy.len(), 1);
    assert_eq!(fuzzy[0].app.package_name, "org.mozilla.firefox");
    assert!(fuzzy[0].is_favourite);

    // Hidden and disabled apps excluded by default
    let hidden_search = search_apps(&apps, "social", &favs, &hidden, &overrides, false, 10);
    assert!(hidden_search.is_empty());
    let hidden_included = search_apps(&apps, "social", &favs, &hidden, &overrides, true, 10);
    assert_eq!(hidden_included.len(), 1);

    let disabled = search_apps(&apps, "disabled", &favs, &hidden, &overrides, true, 10);
    assert!(disabled.is_empty());
}

#[test]
fn search_respects_label_overrides() {
    let apps = sample_apps();
    let mut overrides = HashMap::new();
    overrides.insert("org.mozilla.firefox".to_string(), "Browser".to_string());

    let res = search_apps(
        &apps,
        "brows",
        &HashSet::new(),
        &HashSet::new(),
        &overrides,
        false,
        10,
    );
    assert_eq!(res.len(), 1);
    assert_eq!(res[0].app.label, "Browser");
    assert_eq!(res[0].app.package_name, "org.mozilla.firefox");
}

#[test]
fn recent_searches_deduplicates_case_insensitively_and_caps() {
    let history = vec!["Maps".to_string(), "Firefox".to_string(), "Phone".to_string()];
    let updated = record_recent_search(&history, "  firefox ", 3);
    assert_eq!(updated, vec!["firefox", "Maps", "Phone"]);

    let capped = record_recent_search(&updated, "Notes", 3);
    assert_eq!(capped, vec!["Notes", "firefox", "Maps"]);
}

#[test]
fn filter_and_sort_modes_work_deterministically() {
    let apps = sample_apps();
    let mut opts = AppFilterOptions::default();
    opts.hidden_packages.insert("com.example.social".into());
    opts.sort = SortMode::Alphabetical;

    let alpha = filter_and_sort_apps(&apps, &opts);
    assert_eq!(alpha.len(), 5);
    assert_eq!(alpha[0].label, "1Password");
    assert_eq!(alpha[1].label, "Café Notes");
    assert_eq!(alpha[2].label, "Firefox");

    opts.sort = SortMode::MostUsed;
    let used = filter_and_sort_apps(&apps, &opts);
    assert_eq!(used[0].package_name, "com.samsung.android.dialer");
    assert_eq!(used[1].package_name, "org.mozilla.firefox");

    opts.sort = SortMode::Recent;
    let recent = filter_and_sort_apps(&apps, &opts);
    assert_eq!(recent[0].package_name, "org.mozilla.firefox");
}

#[test]
fn alphabetical_index_groups_digits_into_hash_bucket() {
    let apps = sample_apps();
    let opts = AppFilterOptions::default();
    let sorted = filter_and_sort_apps(&apps, &opts);
    let idx = build_alphabetical_index(&sorted);
    let letters: Vec<&str> = idx.iter().map(|e| e.letter.as_str()).collect();
    assert_eq!(letters, vec!["#", "C", "F", "G", "P", "S"]);
    assert_eq!(idx[0].first_index, 0);

    let sections = group_by_initial(&sorted);
    assert_eq!(sections.len(), 6);
    assert_eq!(sections[0].letter, "#");
    assert_eq!(sections[0].apps[0].label, "1Password");
}

#[test]
fn favourites_ordering_and_resolution() {
    let initial = vec![
        "com.a".to_string(),
        "com.b".to_string(),
        "com.a".to_string(), // duplicate removed
        "   ".to_string(),   // blank removed
        "com.c".to_string(),
    ];
    let clean = sanitize_favourites(&initial);
    assert_eq!(clean, vec!["com.a", "com.b", "com.c"]);

    let added = add_favourite(&clean, "com.d");
    assert_eq!(added, vec!["com.a", "com.b", "com.c", "com.d"]);

    let moved = move_favourite(&added, 3, 1);
    assert_eq!(moved, vec!["com.a", "com.d", "com.b", "com.c"]);

    let removed = remove_favourite(&moved, "com.b");
    assert_eq!(removed, vec!["com.a", "com.d", "com.c"]);

    let apps = sample_apps();
    let fav_pkgs = vec![
        "com.samsung.android.dialer".to_string(),
        "com.example.social".to_string(), // hidden -> excluded
        "org.mozilla.firefox".to_string(),
    ];
    let hidden: HashSet<String> = ["com.example.social".into()].into_iter().collect();
    let resolved = resolve_favourites(&apps, &fav_pkgs, &hidden, &HashMap::new());
    assert_eq!(resolved.len(), 2);
    assert_eq!(resolved[0].package_name, "com.samsung.android.dialer");
    assert_eq!(resolved[1].package_name, "org.mozilla.firefox");
}

#[test]
fn config_validation_accepts_partial_spec_example_and_rejects_bad_values() {
    let spec_example = r##"{
      "theme": {
        "mode": "amoled",
        "background": "#000000",
        "text": "#FFFFFF",
        "accent": "#A78BFA"
      },
      "home": {
        "layout": "text_only",
        "show_clock": true,
        "show_date": true,
        "show_greeting": true
      },
      "apps": {
        "show_icons": false,
        "sort": "alphabetical"
      },
      "focus": {
        "enabled": false
      }
    }"##;

    let res = parse_and_validate_config(spec_example);
    assert!(res.valid, "errors: {:?}", res.errors);
    assert!(res.normalized_json.is_some());

    let bad = r##"{ "theme": { "background": "black" }, "home": { "max_favourites": 99 } }"##;
    let bad_res = parse_and_validate_config(bad);
    assert!(!bad_res.valid);
    assert_eq!(bad_res.errors.len(), 2);

    let patched = merge_config_patch(spec_example, r##"{ "theme": { "accent": "#22D3EE" }, "focus": { "enabled": true } }"##);
    assert!(patched.valid);
    let parsed: LauncherConfig = serde_json::from_str(patched.normalized_json.as_deref().unwrap()).unwrap();
    assert_eq!(parsed.theme.accent, "#22D3EE");
    assert!(parsed.focus.enabled);
    assert_eq!(parsed.theme.background, "#000000");
}

#[test]
fn wellbeing_aggregation_and_overnight_focus_schedules() {
    let records = vec![
        UsageRecord {
            package_name: "org.mozilla.firefox".into(),
            label: "Firefox".into(),
            total_foreground_ms: 40 * 60_000,
            launch_count: 10,
        },
        UsageRecord {
            package_name: "org.mozilla.firefox".into(),
            label: "".into(),
            total_foreground_ms: 20 * 60_000,
            launch_count: 5,
        },
        UsageRecord {
            package_name: "com.example.social".into(),
            label: "Social".into(),
            total_foreground_ms: 30 * 60_000,
            launch_count: 12,
        },
    ];

    let summary = aggregate_usage(&records, 60, 30, 5);
    assert_eq!(summary.total_minutes, 90);
    assert_eq!(summary.top_apps.len(), 2);
    assert_eq!(summary.top_apps[0].package_name, "org.mozilla.firefox");
    assert_eq!(summary.top_apps[0].launch_count, 15);
    assert_eq!(summary.top_apps[0].share_percent, 66);
    assert!(summary.reminder_due);
    let goal = summary.goal.unwrap();
    assert!(goal.exceeded);
    assert_eq!(goal.remaining_minutes, 0);

    // Overnight schedule: Monday (bit 0) 22:00 -> 07:00 Tuesday
    let overnight = FocusSchedule {
        name: "Wind down".into(),
        enabled: true,
        start_minute_of_day: 22 * 60,
        end_minute_of_day: 7 * 60,
        days_mask: 0b000_0001,
    };
    assert!(is_schedule_active(&overnight, 0, 23 * 60));
    assert!(is_schedule_active(&overnight, 1, 6 * 60));
    assert!(!is_schedule_active(&overnight, 1, 8 * 60));
    assert!(!is_schedule_active(&overnight, 2, 1 * 60));

    let eval = evaluate_focus_state(true, true, None, &[overnight], 0, 0, 23 * 60);
    assert!(eval.in_focus);
    assert!(eval.should_hide_distracting);
    assert_eq!(eval.reason, "Wind down");
    assert_eq!(eval.remaining_seconds, 8 * 60 * 60);

    let disabled_eval = evaluate_focus_state(false, true, None, &[], 0, 0, 23 * 60);
    assert!(!disabled_eval.in_focus);
}

#[test]
fn greeting_formats_calmly_by_hour() {
    assert_eq!(format_greeting(7, ""), "Good morning");
    assert_eq!(format_greeting(14, "Suresh"), "Good afternoon, Suresh");
    assert_eq!(format_greeting(19, "  "), "Good evening");
    assert_eq!(format_greeting(23, "Alex"), "Quiet hours, Alex");
}

#[test]
fn math_evaluator_handles_arithmetic_and_rejects_noise() {
    assert_eq!(evaluate_math("12 + 30"), Some("42".into()));
    assert_eq!(evaluate_math("(10 + 5) * 2 - 4"), Some("26".into()));
    assert_eq!(evaluate_math("7 / 2"), Some("3.5".into()));
    assert_eq!(evaluate_math("9 × 9"), Some("81".into()));
    assert_eq!(evaluate_math("10 ÷ 0"), None);
    assert_eq!(evaluate_math("2026"), None);
    assert_eq!(evaluate_math("firefox"), None);
    assert_eq!(evaluate_math("2 +"), None);
}

#[test]
fn icon_shape_and_pack_config_roundtrip() {
    let raw = r##"{
      "apps": {
        "show_icons": true,
        "icon_shape": "squircle",
        "icon_pack_package": "com.example.iconpack"
      }
    }"##;
    let res = parse_and_validate_config(raw);
    assert!(res.valid, "errors: {:?}", res.errors);
    let parsed: LauncherConfig = serde_json::from_str(res.normalized_json.as_deref().unwrap()).unwrap();
    assert!(parsed.apps.show_icons);
    assert_eq!(parsed.apps.icon_shape, IconShape::Squircle);
    assert_eq!(parsed.apps.icon_pack_package, "com.example.iconpack");
}

#[test]
fn label_matches_always_outrank_package_name_hits() {
    let apps = vec![
        AppEntry {
            package_name: "com.kunzisoft.keepass.free".into(),
            activity_name: ".Main".into(),
            label: "KeePassDX".into(),
            last_used_ms: 9999,
            launch_count: 50,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "com.grofers.customerapp".into(),
            activity_name: ".Main".into(),
            label: "Blinkit".into(),
            last_used_ms: 9999,
            launch_count: 50,
            enabled: true,
            user_serial: 0,
        },
        AppEntry {
            package_name: "org.mozilla.firefox".into(),
            activity_name: ".App".into(),
            label: "Firefox".into(),
            last_used_ms: 1000,
            launch_count: 5,
            enabled: true,
            user_serial: 0,
        },
    ];

    let fr = search_apps(&apps, "fr", &HashSet::new(), &HashSet::new(), &HashMap::new(), false, 10);
    assert_eq!(fr.len(), 1);
    assert_eq!(fr[0].app.package_name, "org.mozilla.firefox");

    // 3+ char exact package substring still finds KeePassDX when user searches "keepass"
    let free = search_apps(&apps, "free", &HashSet::new(), &HashSet::new(), &HashMap::new(), false, 10);
    assert_eq!(free.len(), 1);
    assert_eq!(free[0].app.package_name, "com.kunzisoft.keepass.free");
}
