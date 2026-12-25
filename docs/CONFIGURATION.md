# Configuration Reference (`schema_version: 1`)

MSUI Mobile validates all imported JSON configuration payloads through `msui-mobile-core` before displaying a confirmation prompt. Invalid files are rejected with actionable error messages and never overwrite existing settings.

Partial configs are supported: omitted fields inherit their defaults.

See [default-config.json](../config/default-config.json) for the full canonical example.

## Sections

| Section | Key | Default | Constraints |
|---|---|---|---|
| root | `schema_version` | `1` | Must be `1` |
| root | `user_name` | `""` | Max 40 characters |
| root | `reduced_motion` | `false` | Boolean |
| `theme` | `mode` | `"amoled"` | `"amoled"`, `"dark_grey"`, `"minimal_light"` |
| `theme` | `background`, `text`, `secondary_text`, `accent` | `#000000`, `#FFFFFF`, `#8E8E93`, `#A78BFA` | `#RRGGBB` or `#AARRGGBB` |
| `theme` | `high_contrast` | `false` | Boolean |
| `typography` | `font_family` | `"sans"` | `"sans"`, `"mono"`, `"serif"`, `"system"` (unknown warns & falls back to `"sans"`) |
| `typography` | `base_text_sp` | `16.0` | `11.0..=32.0` |
| `typography` | `favourite_text_sp` | `24.0` | `14.0..=48.0` |
| `typography` | `line_spacing` | `1.25` | `1.0..=2.2` |
| `typography` | `app_spacing_dp` | `14.0` | `4.0..=40.0` |
| `home` | `layout` | `"text_only"` | `"text_only"`, `"compact"`, `"centered"` |
| `home` | `show_clock`, `show_date`, `show_greeting`, `show_search_button`, `show_drawer_hint`, `use_24_hour_clock` | `true` | Boolean |
| `home` | `max_favourites` | `12` | `1..=30` |
| `apps` | `show_icons` | `false` | Boolean (text-only default) |
| `apps` | `sort` | `"alphabetical"` | `"alphabetical"`, `"recent"`, `"most_used"` |
| `apps` | `show_recent_apps`, `show_recent_searches`, `show_alphabet_rail`, `show_favourite_indicator` | `true` | Boolean |
| `apps` | `auto_open_keyboard` | `false` | Boolean |
| `gestures` | `swipe_up`, `swipe_down`, `swipe_left`, `swipe_right`, `double_tap` | `open_drawer`, `expand_notifications`, `open_wellbeing`, `open_search`, `lock_screen` | `"none"`, `"open_drawer"`, `"open_search"`, `"expand_notifications"`, `"open_wellbeing"`, `"open_settings"`, `"lock_screen"` |
| `focus` | `enabled` | `false` | Boolean |
| `focus` | `daily_goal_minutes` | `120` | `0..=1440` |
| `focus` | `reminder_interval_minutes` | `30` | `0..=240` |
| `focus` | `hide_distracting_apps` | `true` | Boolean |
| `focus` | `distracting_packages` | `[]` | Array of Android package names |
| `focus` | `schedules` | `[]` | Array of `{ name, enabled, start_minute_of_day, end_minute_of_day, days_mask }` (`0..1439`, bit 0 = Mon..bit 6 = Sun; supports overnight ranges) |
