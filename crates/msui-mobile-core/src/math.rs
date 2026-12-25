//! Safe, zero-allocation-friendly inline math evaluator for quick launcher search.
//!
//! Supports `+`, `-`, `*`, `/`, `%`, parentheses `( )`, unary `+`/`-`, and decimals.
//! Returns `None` for plain text queries, single numbers without operators, or
//! invalid/overflowing expressions (e.g., division by zero).

/// Evaluates an arithmetic expression string and returns a cleanly formatted result.
///
/// Requires at least one binary operator so typing a bare number like `"2026"` does
/// not show a redundant calculator result.
pub fn evaluate_math(input: &str) -> Option<String> {
    let trimmed = input.trim();
    if trimmed.is_empty() || trimmed.len() > 128 {
        return None;
    }

    // Reject anything outside arithmetic characters right away.
    if !trimmed.chars().all(|c| {
        c.is_ascii_digit()
            || matches!(c, '+' | '-' | '*' | '/' | '%' | '(' | ')' | '.' | ' ' | '\t' | '×' | '÷')
    }) {
        return None;
    }

    let normalized = trimmed.replace('×', "*").replace('÷', "/");
    let has_operator = normalized
        .chars()
        .skip_while(|c| c.is_whitespace() || *c == '(' || *c == '+' || *c == '-')
        .any(|c| matches!(c, '+' | '-' | '*' | '/' | '%'));
    if !has_operator {
        return None;
    }

    let mut parser = Parser {
        bytes: normalized.as_bytes(),
        pos: 0,
    };

    let value = parser.parse_expr()?;
    parser.skip_ws();
    if parser.pos != parser.bytes.len() || !value.is_finite() {
        return None;
    }

    Some(format_number(value))
}

struct Parser<'a> {
    bytes: &'a [u8],
    pos: usize,
}

impl<'a> Parser<'a> {
    fn skip_ws(&mut self) {
        while self.pos < self.bytes.len() && self.bytes[self.pos].is_ascii_whitespace() {
            self.pos += 1;
        }
    }

    fn peek(&mut self) -> Option<u8> {
        self.skip_ws();
        self.bytes.get(self.pos).copied()
    }

    fn parse_expr(&mut self) -> Option<f64> {
        let mut left = self.parse_term()?;
        while let Some(op) = self.peek() {
            match op {
                b'+' => {
                    self.pos += 1;
                    left += self.parse_term()?;
                }
                b'-' => {
                    self.pos += 1;
                    left -= self.parse_term()?;
                }
                _ => break,
            }
        }
        Some(left)
    }

    fn parse_term(&mut self) -> Option<f64> {
        let mut left = self.parse_unary()?;
        while let Some(op) = self.peek() {
            match op {
                b'*' => {
                    self.pos += 1;
                    left *= self.parse_unary()?;
                }
                b'/' => {
                    self.pos += 1;
                    let right = self.parse_unary()?;
                    if right == 0.0 {
                        return None;
                    }
                    left /= right;
                }
                b'%' => {
                    self.pos += 1;
                    let right = self.parse_unary()?;
                    if right == 0.0 {
                        return None;
                    }
                    left %= right;
                }
                _ => break,
            }
        }
        Some(left)
    }

    fn parse_unary(&mut self) -> Option<f64> {
        match self.peek()? {
            b'+' => {
                self.pos += 1;
                self.parse_unary()
            }
            b'-' => {
                self.pos += 1;
                Some(-self.parse_unary()?)
            }
            _ => self.parse_primary(),
        }
    }

    fn parse_primary(&mut self) -> Option<f64> {
        match self.peek()? {
            b'(' => {
                self.pos += 1;
                let inner = self.parse_expr()?;
                if self.peek()? != b')' {
                    return None;
                }
                self.pos += 1;
                Some(inner)
            }
            b'0'..=b'9' | b'.' => self.parse_number(),
            _ => None,
        }
    }

    fn parse_number(&mut self) -> Option<f64> {
        let start = self.pos;
        let mut seen_dot = false;
        while self.pos < self.bytes.len() {
            let b = self.bytes[self.pos];
            if b.is_ascii_digit() {
                self.pos += 1;
            } else if b == b'.' && !seen_dot {
                seen_dot = true;
                self.pos += 1;
            } else {
                break;
            }
        }
        let slice = std::str::from_utf8(&self.bytes[start..self.pos]).ok()?;
        if slice == "." {
            return None;
        }
        slice.parse::<f64>().ok()
    }
}

fn format_number(value: f64) -> String {
    let cleaned = if value.abs() < 1e-12 { 0.0 } else { value };
    if (cleaned.fract()).abs() < 1e-10 && cleaned.abs() < 1e15 {
        format!("{:.0}", cleaned)
    } else {
        let formatted = format!("{:.8}", cleaned);
        formatted
            .trim_end_matches('0')
            .trim_end_matches('.')
            .to_string()
    }
}
