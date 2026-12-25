//! Thin JNI bridge for `dev.msui.mobile.core.NativeCore`.
//!
//! Boundary rules:
//! - Never call Android framework APIs from Rust.
//! - Exchange compact JSON payloads for structured inputs/outputs.
//! - All panics and errors are caught by `EnvUnowned::with_env` and resolved via
//!   `ThrowRuntimeExAndDefault` so nothing unwinds across the FFI boundary.

use jni::EnvUnowned;
use jni::errors::{Error as JniError, ThrowRuntimeExAndDefault};
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jlong};
use msui_mobile_core::{
    AppEntry, AppFilterOptions, FocusSchedule, FocusSession, LauncherConfig, UsageRecord,
    aggregate_usage, build_alphabetical_index, evaluate_focus_state, evaluate_math,
    filter_and_sort_apps, format_greeting, group_by_initial, merge_config_patch, move_favourite,
    normalize_text, parse_and_validate_config, record_recent_search, resolve_favourites,
    search_apps,
};
use std::collections::{HashMap, HashSet};

fn to_jstring<'local>(
    env: &mut jni::Env<'local>,
    value: impl AsRef<str>,
) -> Result<JString<'local>, JniError> {
    JString::from_str(env, value.as_ref())
}

fn parse_json_or_default<T: serde::de::DeserializeOwned + Default>(raw: &str) -> T {
    if raw.trim().is_empty() {
        T::default()
    } else {
        serde_json::from_str(raw).unwrap_or_default()
    }
}

fn serialize_json<T: serde::Serialize>(value: &T) -> String {
    serde_json::to_string(value).unwrap_or_else(|_| "[]".to_string())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_version<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| to_jstring(env, env!("CARGO_PKG_VERSION")))
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_normalizeText<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    input: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let text = input.to_string();
            to_jstring(env, normalize_text(&text))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_searchApps<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    apps_json: JString<'local>,
    query: JString<'local>,
    favourites_json: JString<'local>,
    hidden_json: JString<'local>,
    overrides_json: JString<'local>,
    include_hidden: jboolean,
    max_results: jint,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let apps: Vec<AppEntry> = parse_json_or_default(&apps_json.to_string());
            let q = query.to_string();
            let favourites: HashSet<String> = parse_json_or_default(&favourites_json.to_string());
            let hidden: HashSet<String> = parse_json_or_default(&hidden_json.to_string());
            let overrides: HashMap<String, String> =
                parse_json_or_default(&overrides_json.to_string());
            let results = search_apps(
                &apps,
                &q,
                &favourites,
                &hidden,
                &overrides,
                include_hidden,
                max_results.max(0) as usize,
            );
            to_jstring(env, serialize_json(&results))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_filterAndSortApps<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    apps_json: JString<'local>,
    options_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let apps: Vec<AppEntry> = parse_json_or_default(&apps_json.to_string());
            let options: AppFilterOptions = parse_json_or_default(&options_json.to_string());
            let filtered = filter_and_sort_apps(&apps, &options);
            to_jstring(env, serialize_json(&filtered))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_buildAlphabeticalIndex<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    apps_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let apps: Vec<AppEntry> = parse_json_or_default(&apps_json.to_string());
            let index = build_alphabetical_index(&apps);
            to_jstring(env, serialize_json(&index))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_resolveFavourites<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    apps_json: JString<'local>,
    favourites_json: JString<'local>,
    hidden_json: JString<'local>,
    overrides_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let apps: Vec<AppEntry> = parse_json_or_default(&apps_json.to_string());
            let favourites: Vec<String> = parse_json_or_default(&favourites_json.to_string());
            let hidden: HashSet<String> = parse_json_or_default(&hidden_json.to_string());
            let overrides: HashMap<String, String> =
                parse_json_or_default(&overrides_json.to_string());
            let resolved = resolve_favourites(&apps, &favourites, &hidden, &overrides);
            to_jstring(env, serialize_json(&resolved))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_moveFavourite<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    favourites_json: JString<'local>,
    from_index: jint,
    to_index: jint,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let favourites: Vec<String> = parse_json_or_default(&favourites_json.to_string());
            let updated = move_favourite(
                &favourites,
                from_index.max(0) as usize,
                to_index.max(0) as usize,
            );
            to_jstring(env, serialize_json(&updated))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_validateConfig<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    config_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let result = parse_and_validate_config(&config_json.to_string());
            to_jstring(env, serialize_json(&result))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_mergeConfigPatch<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    base_json: JString<'local>,
    patch_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let result = merge_config_patch(&base_json.to_string(), &patch_json.to_string());
            to_jstring(env, serialize_json(&result))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_defaultConfigJson<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let json = serde_json::to_string_pretty(&LauncherConfig::default())
                .unwrap_or_else(|_| "{}".to_string());
            to_jstring(env, json)
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_aggregateUsage<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    records_json: JString<'local>,
    daily_goal_minutes: jint,
    reminder_interval_minutes: jint,
    max_top_apps: jint,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let records: Vec<UsageRecord> = parse_json_or_default(&records_json.to_string());
            let summary = aggregate_usage(
                &records,
                daily_goal_minutes.max(0) as u32,
                reminder_interval_minutes.max(0) as u32,
                max_top_apps.max(0) as usize,
            );
            to_jstring(env, serialize_json(&summary))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_evaluateFocusState<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    focus_enabled: jboolean,
    hide_distracting: jboolean,
    manual_session_json: JString<'local>,
    schedules_json: JString<'local>,
    now_ms: jlong,
    day_of_week: jint,
    minute_of_day: jint,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let manual_raw = manual_session_json.to_string();
            let manual: Option<FocusSession> = if manual_raw.trim().is_empty() {
                None
            } else {
                serde_json::from_str(&manual_raw).ok()
            };
            let schedules: Vec<FocusSchedule> = parse_json_or_default(&schedules_json.to_string());
            let eval = evaluate_focus_state(
                focus_enabled,
                hide_distracting,
                manual.as_ref(),
                &schedules,
                now_ms,
                day_of_week.clamp(0, 255) as u8,
                minute_of_day.clamp(0, 1439) as u16,
            );
            to_jstring(env, serialize_json(&eval))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_formatGreeting<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    hour: jint,
    user_name: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let greeting = format_greeting(hour.clamp(0, 23) as u8, &user_name.to_string());
            to_jstring(env, greeting)
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_recordRecentSearch<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    history_json: JString<'local>,
    query: JString<'local>,
    max_items: jint,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let history: Vec<String> = parse_json_or_default(&history_json.to_string());
            let updated = record_recent_search(&history, &query.to_string(), max_items.max(0) as usize);
            to_jstring(env, serialize_json(&updated))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_evaluateMath<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    expression: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let result = evaluate_math(&expression.to_string()).unwrap_or_default();
            to_jstring(env, result)
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_msui_mobile_core_NativeCore_groupByInitial<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    apps_json: JString<'local>,
) -> JString<'local> {
    unowned_env
        .with_env(|env| {
            let apps: Vec<AppEntry> = parse_json_or_default(&apps_json.to_string());
            let sections = group_by_initial(&apps);
            to_jstring(env, serialize_json(&sections))
        })
        .resolve::<ThrowRuntimeExAndDefault>()
}
