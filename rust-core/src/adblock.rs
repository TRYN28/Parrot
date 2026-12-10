const BLOCKED_HOSTS: &[&str] = &[
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "ads.pubmatic.com",
    "adnxs.com",
    "criteo.com",
    "outbrain.com",
    "taboola.com",
    "scorecardresearch.com",
    "quantserve.com",
    "rubiconproject.com",
    "openx.net",
    "moatads.com",
    "amazon-adsystem.com",
    "ads-twitter.com",
    "analytics.tiktok.com",
];

pub fn extract_host(url: &str) -> Option<&str> {
    let after_scheme = url
        .strip_prefix("https://")
        .or_else(|| url.strip_prefix("http://"))?;
    let host_port = after_scheme.split('/').next()?;
    let host = host_port.split(':').next()?;
    Some(host)
}

pub fn should_block_request(url: &str) -> bool {
    let Some(host) = extract_host(url) else {
        return false;
    };
    let lower = host.to_lowercase();
    BLOCKED_HOSTS
        .iter()
        .any(|blocked| lower == *blocked || lower.ends_with(&format!(".{}", blocked)))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blocks_known_ad_hosts_and_allows_youtube_bing_google() {
        assert!(should_block_request("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"));
        assert!(!should_block_request("https://www.youtube.com/watch?v=dQw4w9WgXcQ"));
        assert!(!should_block_request("https://www.bing.com/search?q=test"));
        assert!(!should_block_request("https://rewards.bing.com/"));
    }
}
