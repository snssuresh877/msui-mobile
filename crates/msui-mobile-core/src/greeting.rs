//! Time-of-day greeting formatter.

/// Returns a calm, distraction-free greeting for the given hour (0..=23).
pub fn format_greeting(hour: u8, user_name: &str) -> String {
    let base = match hour {
        5..=11 => "Good morning",
        12..=16 => "Good afternoon",
        17..=21 => "Good evening",
        _ => "Quiet hours",
    };

    let trimmed = user_name.trim();
    if trimmed.is_empty() {
        base.to_string()
    } else {
        format!("{base}, {trimmed}")
    }
}
