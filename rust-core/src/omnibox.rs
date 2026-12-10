pub fn percent_encode(input: &str) -> String {
    let mut out = String::with_capacity(input.len() * 2);
    for b in input.bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char);
            }
            b' ' => out.push('+'),
            other => {
                out.push('%');
                out.push_str(&format!("{:02X}", other));
            }
        }
    }
    out
}

pub fn search_url_for_engine(engine: &str, query: &str) -> String {
    let encoded = percent_encode(query.trim());
    match engine.trim().to_lowercase().as_str() {
        "bing" => format!("https://www.bing.com/search?q={}", encoded),
        "duckduckgo" | "ddg" => format!("https://duckduckgo.com/?q={}", encoded),
        "brave" => format!("https://search.brave.com/search?q={}", encoded),
        "startpage" => format!("https://www.startpage.com/sp/search?query={}", encoded),
        _ => format!("https://www.google.com/search?q={}", encoded),
    }
}

pub fn resolve_omnibox_input(raw: &str, engine: &str) -> String {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return "https://www.google.com".to_string();
    }

    let lower = trimmed.to_lowercase();
    if lower.starts_with("http://")
        || lower.starts_with("https://")
        || lower.starts_with("file://")
        || lower.starts_with("about:")
    {
        return trimmed.to_string();
    }

    let has_spaces = trimmed.contains(' ');
    let looks_like_host = !has_spaces
        && (trimmed.contains('.')
            || lower.starts_with("localhost")
            || trimmed.contains(':'));

    if looks_like_host {
        if lower.starts_with("localhost") || trimmed.starts_with("127.") || trimmed.starts_with("192.168.") {
            format!("http://{}", trimmed)
        } else {
            format!("https://{}", trimmed)
        }
    } else {
        search_url_for_engine(engine, trimmed)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_to_google_search() {
        let res = resolve_omnibox_input("rust android browser", "google");
        assert_eq!(res, "https://www.google.com/search?q=rust+android+browser");
    }

    #[test]
    fn switches_to_bing_search() {
        let res = resolve_omnibox_input("microsoft rewards", "bing");
        assert_eq!(res, "https://www.bing.com/search?q=microsoft+rewards");
    }

    #[test]
    fn resolves_bare_domain() {
        let res = resolve_omnibox_input("youtube.com/watch?v=123", "google");
        assert_eq!(res, "https://youtube.com/watch?v=123");
    }
}
