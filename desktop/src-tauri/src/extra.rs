// Windows 1.4: Bilder aus Beiträgen, privater Tresor, intelligentes Aufräumen.
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::collections::HashMap;
use std::io::{Read, Seek, SeekFrom};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::time::{Duration, SystemTime};

// ---------------------------------------------------------------- Bilder (og:image)

fn agent() -> ureq::Agent {
    let tls = native_tls::TlsConnector::new().expect("tls");
    ureq::AgentBuilder::new().tls_connector(Arc::new(tls)).timeout(Duration::from_secs(25)).redirects(8).build()
}

pub fn image_urls(html: &str) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    for tag in html.split('<').filter(|t| t.starts_with("meta") || t.starts_with("META")) {
        let lower = tag.to_lowercase();
        if !(lower.contains("og:image") || lower.contains("twitter:image")) || lower.contains("og:image:width") || lower.contains("og:image:height") || lower.contains("og:image:alt") || lower.contains("og:image:type") {
            continue;
        }
        if let Some(i) = lower.find("content=") {
            let rest = &tag[i + 8..];
            let q = rest.chars().next().unwrap_or('"');
            if q == '"' || q == '\'' {
                if let Some(end) = rest[1..].find(q) {
                    let u = rest[1..1 + end].replace("&amp;", "&");
                    if u.starts_with("http") && !out.contains(&u) {
                        out.push(u);
                    }
                }
            }
        }
    }
    out
}

pub fn looks_like_post(url: &str) -> bool {
    ["instagram.com", "facebook.com", "fb.watch", "fb.com", "threads.net", "x.com", "twitter.com", "pinterest.", "pin.it"].iter().any(|h| url.contains(h))
}

/// Lädt die Bilder eines öffentlichen Beitrags nach `dir`. Gibt die gespeicherten Pfade zurück.
pub fn download_images(url: &str, dir: &Path) -> Result<Vec<String>, String> {
    let a = agent();
    let mut cands: Vec<String> = Vec::new();
    for ua in ["facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)", "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)", "WhatsApp/2.23"] {
        if let Ok(r) = a.get(url).set("User-Agent", ua).call() {
            if let Ok(html) = r.into_string() {
                cands.extend(image_urls(&html));
            }
        }
        if !cands.is_empty() {
            break;
        }
    }
    if let Some(i) = url.find("instagram.com/p/").or(url.find("instagram.com/reel/")) {
        let code: String = url[i..].split('/').nth(2).unwrap_or("").chars().take_while(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-').collect();
        if !code.is_empty() {
            cands.push(format!("https://www.instagram.com/p/{code}/media/?size=l"));
        }
    }
    std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    let mut saved = Vec::new();
    let mut seen = std::collections::HashSet::new();
    for (i, u) in cands.iter().take(10).enumerate() {
        let Ok(r) = a.get(u).set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124 Safari/537.36").call() else { continue };
        if !r.content_type().starts_with("image") {
            continue;
        }
        let mut bytes = Vec::new();
        if r.into_reader().take(40 * 1024 * 1024).read_to_end(&mut bytes).is_err() || bytes.len() < 8000 {
            continue;
        }
        if !seen.insert(Sha256::digest(&bytes).to_vec()) {
            continue;
        }
        let ext = if bytes.starts_with(&[0x89, b'P']) { "png" } else if bytes.len() > 12 && &bytes[8..12] == b"WEBP" { "webp" } else { "jpg" };
        let ts = SystemTime::now().duration_since(SystemTime::UNIX_EPOCH).map(|d| d.as_millis()).unwrap_or(0);
        let p = dir.join(format!("NJ {ts}-{i}.{ext}"));
        if std::fs::write(&p, &bytes).is_ok() {
            saved.push(p.to_string_lossy().to_string());
        }
    }
    Ok(saved)
}

// ---------------------------------------------------------------- Tresor

#[derive(Serialize, Deserialize, Clone)]
pub struct VaultEntry {
    pub id: String,
    pub name: String,
    pub orig: String,
    pub size: u64,
    pub added: u64,
}

pub fn hash_pw(pw: &str) -> String {
    let d = Sha256::digest(format!("NJ-Video-Tresor|{pw}").as_bytes());
    d.iter().map(|b| format!("{b:02x}")).collect()
}

pub struct Vault {
    pub dir: PathBuf,
}

impl Vault {
    fn index(&self) -> PathBuf {
        self.dir.join("index.json")
    }
    fn pw_file(&self) -> PathBuf {
        self.dir.join("key")
    }
    pub fn has_password(&self) -> bool {
        self.pw_file().exists()
    }
    pub fn set_password(&self, pw: &str) -> Result<(), String> {
        if self.has_password() {
            return Err("exists".into());
        }
        if pw.chars().count() < 4 {
            return Err("short".into());
        }
        std::fs::create_dir_all(&self.dir).map_err(|e| e.to_string())?;
        hide(&self.dir);
        std::fs::write(self.pw_file(), hash_pw(pw)).map_err(|e| e.to_string())
    }
    pub fn check(&self, pw: &str) -> Result<(), String> {
        let saved = std::fs::read_to_string(self.pw_file()).map_err(|_| "nopw".to_string())?;
        if saved.trim() == hash_pw(pw) { Ok(()) } else { Err("wrong".into()) }
    }
    pub fn list(&self) -> Vec<VaultEntry> {
        let v: Vec<VaultEntry> = std::fs::read_to_string(self.index()).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
        v.into_iter().filter(|e| self.dir.join(&e.id).exists()).collect()
    }
    fn save(&self, list: &[VaultEntry]) -> Result<(), String> {
        std::fs::write(self.index(), serde_json::to_string(list).unwrap()).map_err(|e| e.to_string())
    }
    pub fn path_of(&self, id: &str) -> PathBuf {
        self.dir.join(id)
    }
    pub fn add(&self, src: &Path) -> Result<VaultEntry, String> {
        std::fs::create_dir_all(&self.dir).map_err(|e| e.to_string())?;
        let ts = SystemTime::now().duration_since(SystemTime::UNIX_EPOCH).map(|d| d.as_millis()).unwrap_or(0) as u64;
        let id = format!("{ts}");
        let dst = self.dir.join(&id);
        if std::fs::rename(src, &dst).is_err() {
            std::fs::copy(src, &dst).map_err(|e| e.to_string())?;
            std::fs::remove_file(src).map_err(|e| e.to_string())?;
        }
        let e = VaultEntry {
            id,
            name: src.file_name().map(|s| s.to_string_lossy().to_string()).unwrap_or_default(),
            orig: src.to_string_lossy().to_string(),
            size: std::fs::metadata(&dst).map(|m| m.len()).unwrap_or(0),
            added: ts,
        };
        let mut l = self.list();
        l.push(e.clone());
        self.save(&l)?;
        Ok(e)
    }
    pub fn restore(&self, id: &str, fallback_dir: &Path) -> Result<String, String> {
        let mut l = self.list();
        let pos = l.iter().position(|e| e.id == id).ok_or("missing")?;
        let e = l.remove(pos);
        let mut target = PathBuf::from(&e.orig);
        if target.exists() || target.parent().map(|p| !p.exists()).unwrap_or(true) {
            target = fallback_dir.join(&e.name);
        }
        let mut i = 2;
        let stem = Path::new(&e.name).file_stem().map(|s| s.to_string_lossy().to_string()).unwrap_or_default();
        let ext = Path::new(&e.name).extension().map(|s| format!(".{}", s.to_string_lossy())).unwrap_or_default();
        while target.exists() {
            target = target.with_file_name(format!("{stem} ({i}){ext}"));
            i += 1;
        }
        if let Some(p) = target.parent() {
            let _ = std::fs::create_dir_all(p);
        }
        let src = self.dir.join(&e.id);
        if std::fs::rename(&src, &target).is_err() {
            std::fs::copy(&src, &target).map_err(|e| e.to_string())?;
            let _ = std::fs::remove_file(&src);
        }
        self.save(&l)?;
        Ok(target.to_string_lossy().to_string())
    }
    pub fn delete(&self, id: &str) -> Result<(), String> {
        let l: Vec<VaultEntry> = self.list().into_iter().filter(|e| e.id != id).collect();
        let _ = std::fs::remove_file(self.dir.join(id));
        self.save(&l)
    }
}

/// Ordner unter Windows verstecken (Attribut „versteckt“).
pub fn hide(p: &Path) {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        let _ = std::process::Command::new("attrib").arg("+h").arg(p).creation_flags(0x0800_0000).status();
    }
    #[cfg(not(windows))]
    let _ = p;
}

// ---------------------------------------------------------------- Aufräumen

#[derive(Serialize, Clone, Debug)]
pub struct CleanItem {
    pub path: String,
    pub size: u64,
    pub keep: bool,
}

#[derive(Serialize, Default, Debug)]
pub struct CleanResult {
    pub duplicates: Vec<CleanItem>,
    pub temp: Vec<CleanItem>,
    pub large: Vec<CleanItem>,
    pub old: Vec<CleanItem>,
    pub missing: Vec<String>,
}

const TEMP_EXT: [&str; 6] = ["part", "ytdl", "temp", "tmp", "nj-part", "aria2"];

fn walk(dir: &Path, depth: u32, out: &mut Vec<PathBuf>) {
    let Ok(rd) = std::fs::read_dir(dir) else { return };
    for e in rd.flatten() {
        let p = e.path();
        if p.is_dir() {
            if depth > 0 {
                walk(&p, depth - 1, out);
            }
        } else {
            out.push(p);
        }
    }
}

fn fingerprint(p: &Path) -> Option<String> {
    let mut f = std::fs::File::open(p).ok()?;
    let len = f.metadata().ok()?.len();
    let mut h = Sha256::new();
    let mut buf = vec![0u8; 64 * 1024];
    let n = f.read(&mut buf).ok()?;
    h.update(&buf[..n]);
    if len > (buf.len() * 2) as u64 {
        f.seek(SeekFrom::End(-(buf.len() as i64))).ok()?;
        let n2 = f.read(&mut buf).ok()?;
        h.update(&buf[..n2]);
    }
    h.update(len.to_le_bytes());
    Some(h.finalize().iter().map(|b| format!("{b:02x}")).collect())
}

pub fn scan(dirs: &[PathBuf], history: &[String]) -> CleanResult {
    let mut files = Vec::new();
    for d in dirs {
        walk(d, 4, &mut files);
    }
    files.sort();
    files.dedup();
    let ext = |p: &Path| p.extension().map(|e| e.to_string_lossy().to_lowercase()).unwrap_or_default();
    let mut r = CleanResult::default();
    let is_temp = |p: &Path| TEMP_EXT.contains(&ext(p).as_str()) || p.to_string_lossy().contains(".nj-temp") || p.to_string_lossy().contains(".part-Frag");
    let media: Vec<&PathBuf> = files.iter().filter(|p| !is_temp(p)).collect();
    for p in files.iter().filter(|p| is_temp(p)) {
        r.temp.push(CleanItem { path: p.to_string_lossy().into(), size: std::fs::metadata(p).map(|m| m.len()).unwrap_or(0), keep: false });
    }
    // Duplikate
    let mut by_size: HashMap<u64, Vec<&PathBuf>> = HashMap::new();
    for p in &media {
        if let Ok(m) = std::fs::metadata(p) {
            if m.len() > 50_000 {
                by_size.entry(m.len()).or_default().push(p);
            }
        }
    }
    let mut dup_set = std::collections::HashSet::new();
    for (size, group) in by_size.into_iter().filter(|(_, g)| g.len() > 1) {
        let mut by_fp: HashMap<String, Vec<&PathBuf>> = HashMap::new();
        for p in group {
            if let Some(fp) = fingerprint(p) {
                by_fp.entry(fp).or_default().push(p);
            }
        }
        for (_, mut g) in by_fp.into_iter().filter(|(_, g)| g.len() > 1) {
            g.sort_by_key(|p| std::cmp::Reverse(std::fs::metadata(p).and_then(|m| m.modified()).ok()));
            for (i, p) in g.iter().enumerate() {
                dup_set.insert((*p).clone());
                r.duplicates.push(CleanItem { path: p.to_string_lossy().into(), size, keep: i == 0 });
            }
        }
    }
    let now = SystemTime::now();
    for p in &media {
        if dup_set.contains(*p) {
            continue;
        }
        let Ok(m) = std::fs::metadata(p) else { continue };
        if m.len() >= 300 * 1024 * 1024 {
            r.large.push(CleanItem { path: p.to_string_lossy().into(), size: m.len(), keep: false });
        } else if m.modified().ok().and_then(|t| now.duration_since(t).ok()).map(|d| d.as_secs() > 90 * 24 * 3600).unwrap_or(false) {
            r.old.push(CleanItem { path: p.to_string_lossy().into(), size: m.len(), keep: false });
        }
    }
    r.large.sort_by_key(|i| std::cmp::Reverse(i.size));
    r.missing = history.iter().filter(|h| !h.is_empty() && !Path::new(h).exists()).cloned().collect();
    r
}

/// Löschen – standardmäßig in den Papierkorb.
pub fn remove(paths: &[String], recycle: bool) -> (u64, usize) {
    let mut freed = 0;
    let mut n = 0;
    for p in paths {
        let size = std::fs::metadata(p).map(|m| m.len()).unwrap_or(0);
        let ok = if recycle { trash::delete(p).is_ok() } else { std::fs::remove_file(p).is_ok() };
        if ok {
            freed += size;
            n += 1;
        }
    }
    (freed, n)
}

// ---------------------------------------------------------------- 1.6 Untertitel

/// 1.6 „In deiner Sprache hören“: Untertiteldatei neben dem Video suchen (z. B. „Titel.ar.vtt“).
pub fn find_sidecar_subs(video: &Path, lang: &str) -> Option<PathBuf> {
    let dir = video.parent()?;
    let stem = video.file_stem()?.to_string_lossy().to_string();
    let mut found: Vec<PathBuf> = std::fs::read_dir(dir).ok()?.flatten().map(|e| e.path()).filter(|p| {
        let n = p.file_name().map(|n| n.to_string_lossy().to_string()).unwrap_or_default();
        let ext = p.extension().map(|e| e.to_string_lossy().to_lowercase()).unwrap_or_default();
        (ext == "vtt" || ext == "srt") && n.starts_with(&stem) && n.len() > stem.len() + ext.len() && {
            let mid = &n[stem.len()..n.len() - ext.len() - 1];
            let mid = mid.trim_start_matches('.');
            mid == lang || mid.starts_with(&format!("{lang}-")) || mid.starts_with(&format!("{lang}."))
        }
    }).collect();
    found.sort_by_key(|p| p.to_string_lossy().contains("-orig"));
    found.into_iter().next()
}


// ---------------------------------------------------------------- Windows 1.9: Abgleichen & Liedtexte

pub fn is_music_link(url: &str) -> Option<&'static str> {
    let u = url.to_lowercase();
    if u.contains("open.spotify.com/") || u.contains("spotify.link/") {
        Some("Spotify")
    } else if u.contains("deezer.com/") || u.contains("deezer.page.link") || u.contains("dzr.page.link") {
        Some("Deezer")
    } else if u.contains("anghami.com/") {
        Some("Anghami")
    } else if u.contains("music.apple.com/") {
        Some("Apple Music")
    } else {
        None
    }
}

fn meta(html: &str, key: &str) -> Option<String> {
    for tag in html.split('<').filter(|t| t.len() > 4 && t[..4].eq_ignore_ascii_case("meta")) {
        let lower = tag.to_lowercase();
        if !(lower.contains(&format!("property=\"{key}\"")) || lower.contains(&format!("name=\"{key}\"")) || lower.contains(&format!("property='{key}'"))) {
            continue;
        }
        let i = lower.find("content=")?;
        let rest = &tag[i + 8..];
        let q = rest.chars().next()?;
        if q == '"' || q == '\'' {
            let end = rest[1..].find(q)?;
            let v = rest[1..1 + end].replace("&amp;", "&").replace("&#039;", "'").replace("&#39;", "'").replace("&quot;", "\"");
            let v = v.trim().to_string();
            if !v.is_empty() {
                return Some(v);
            }
        }
    }
    None
}

fn clean_title(t: &str) -> String {
    let mut s = t.to_string();
    for tail in [" | Spotify", " - song and lyrics by", " | Anghami", " on Apple Music", " - Single", " - EP", " | Deezer"] {
        if let Some(i) = s.find(tail) {
            s.truncate(i);
        }
    }
    s.trim().trim_matches('"').trim().to_string()
}

/// (Titel, Künstler) aus der HTML-Vorschau eines Musikdienstes.
pub fn parse_song(html: &str, service: &str) -> Option<(String, String)> {
    let og = meta(html, "og:title")?;
    let desc = meta(html, "og:description").unwrap_or_default();
    let artist_meta = meta(html, "music:musician_description").or_else(|| meta(html, "twitter:audio:artist_name"));
    // Apple: „Lied von Künstler“ / „Song by Artist on Apple Music“
    if let Some(i) = og.find(" by ") {
        let (a, b) = (og[..i].to_string(), og[i + 4..].to_string());
        return Some((clean_title(&a), clean_title(&b)));
    }
    if service == "Spotify" {
        // og:description: „Artist · Song · 2021“ bzw. „Listen to … on Spotify. Song · Artist · 2021“
        let tail = desc.rsplit(". ").next().unwrap_or(&desc).to_string();
        let parts: Vec<&str> = tail.split(" · ").map(|x| x.trim()).collect();
        let artist = artist_meta.clone().or_else(|| {
            if parts.len() >= 2 {
                Some(if parts[0].eq_ignore_ascii_case(og.trim()) || parts[0] == "Song" { parts[1].to_string() } else { parts[0].to_string() })
            } else {
                None
            }
        });
        return Some((clean_title(&og), artist.unwrap_or_default()));
    }
    if let Some(a) = artist_meta {
        return Some((clean_title(&og), a));
    }
    // Anghami/Deezer: „Song - Artist“
    for sep in [" - ", " – "] {
        if let Some(i) = og.find(sep) {
            return Some((clean_title(&og[..i]), clean_title(&og[i + sep.len()..])));
        }
    }
    Some((clean_title(&og), String::new()))
}

fn deezer_track_id(url: &str) -> Option<String> {
    let i = url.find("/track/")?;
    let id: String = url[i + 7..].chars().take_while(|c| c.is_ascii_digit()).collect();
    (!id.is_empty()).then_some(id)
}

/// Titel und Künstler eines Musik-Links lesen (Spotify, Deezer, Anghami, Apple Music).
pub fn match_song(url: &str) -> Result<serde_json::Value, String> {
    let service = is_music_link(url).ok_or("no music link")?;
    let a = agent();
    if let Some(id) = deezer_track_id(url) {
        if let Ok(r) = a.get(&format!("https://api.deezer.com/track/{id}")).call() {
            if let Ok(v) = serde_json::from_str::<serde_json::Value>(&r.into_string().unwrap_or_default()) {
                if let Some(t) = v["title"].as_str() {
                    return Ok(serde_json::json!({ "service": service, "title": t, "artist": v["artist"]["name"].as_str().unwrap_or(""), "duration": v["duration"].as_u64().unwrap_or(0) }));
                }
            }
        }
    }
    let mut last = String::from("no data");
    for ua in ["facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"] {
        match a.get(url).set("User-Agent", ua).set("Accept-Language", "en").call() {
            Ok(r) => {
                let html = r.into_string().unwrap_or_default();
                if let Some((title, artist)) = parse_song(&html, service) {
                    if !title.is_empty() {
                        return Ok(serde_json::json!({ "service": service, "title": title, "artist": artist, "duration": 0 }));
                    }
                }
            }
            Err(e) => last = e.to_string(),
        }
    }
    Err(last)
}

/// Liedtext von LRCLIB (synchron bevorzugt). Leer, wenn nichts gefunden.
pub fn lyrics(title: &str, artist: &str, duration: u64) -> Result<String, String> {
    let a = agent();
    let enc = |s: &str| -> String {
        s.bytes()
            .map(|b| match b {
                b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => (b as char).to_string(),
                _ => format!("%{b:02X}"),
            })
            .collect()
    };
    let pick = |v: &serde_json::Value| -> Option<String> {
        v["syncedLyrics"].as_str().filter(|s| !s.is_empty()).or(v["plainLyrics"].as_str().filter(|s| !s.is_empty())).map(|s| s.to_string())
    };
    if !artist.is_empty() {
        let mut u = format!("https://lrclib.net/api/get?track_name={}&artist_name={}", enc(title), enc(artist));
        if duration > 0 {
            u += &format!("&duration={duration}");
        }
        if let Ok(r) = a.get(&u).set("User-Agent", "NJ Video (https://github.com/NawrasJessri/NJ-Video)").call() {
            if let Ok(v) = serde_json::from_str::<serde_json::Value>(&r.into_string().unwrap_or_default()) {
                if let Some(l) = pick(&v) {
                    return Ok(l);
                }
            }
        }
    }
    let q = format!("{artist} {title}");
    let r = a
        .get(&format!("https://lrclib.net/api/search?q={}", enc(q.trim())))
        .set("User-Agent", "NJ Video (https://github.com/NawrasJessri/NJ-Video)")
        .call()
        .map_err(|e| e.to_string())?;
    let v: serde_json::Value = serde_json::from_str(&r.into_string().unwrap_or_default()).map_err(|e| e.to_string())?;
    let list = v.as_array().cloned().unwrap_or_default();
    let best = list
        .iter()
        .filter(|x| duration == 0 || (x["duration"].as_f64().unwrap_or(0.0) - duration as f64).abs() < 8.0)
        .find(|x| x["syncedLyrics"].as_str().map_or(false, |s| !s.is_empty()))
        .or_else(|| list.first());
    Ok(best.and_then(pick).unwrap_or_default())
}

/// Liedtext neben der Datei (gleicher Name, .lrc)
pub fn sidecar_lrc(audio: &Path) -> Option<String> {
    std::fs::read_to_string(audio.with_extension("lrc")).ok().filter(|s| !s.trim().is_empty())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn sidecar_subs() {
        let d = std::env::temp_dir().join("nj_sidecar_test");
        let _ = std::fs::remove_dir_all(&d);
        std::fs::create_dir_all(&d).unwrap();
        let v = d.join("درس A2.mp4");
        for n in ["درس A2.mp4", "درس A2.en.vtt", "درس A2.ar-orig.vtt", "درس A2.ar.vtt", "آخر.ar.vtt"] {
            std::fs::write(d.join(n), "WEBVTT").unwrap();
        }
        assert_eq!(find_sidecar_subs(&v, "ar").unwrap().file_name().unwrap().to_string_lossy(), "درس A2.ar.vtt");
        assert!(find_sidecar_subs(&v, "de").is_none());
        let _ = std::fs::remove_dir_all(&d);
    }

    #[test]
    fn song_parsing() {
        assert_eq!(is_music_link("https://open.spotify.com/track/abc"), Some("Spotify"));
        assert_eq!(is_music_link("https://www.youtube.com/watch?v=1"), None);
        let sp = r#"<meta property="og:title" content="Kifak Inta"/><meta property="og:description" content="Fairuz · Song · 1991"/>"#;
        assert_eq!(parse_song(sp, "Spotify"), Some(("Kifak Inta".into(), "Fairuz".into())));
        let ap = r#"<meta property="og:title" content="Habibi by Amr Diab on Apple Music">"#;
        assert_eq!(parse_song(ap, "Apple Music"), Some(("Habibi".into(), "Amr Diab".into())));
        let an = r#"<meta property="og:title" content="3 Daqat - Abu &amp; Yousra | Anghami">"#;
        assert_eq!(parse_song(an, "Anghami"), Some(("3 Daqat".into(), "Abu & Yousra".into())));
        assert_eq!(deezer_track_id("https://www.deezer.com/de/track/3135556?x=1").as_deref(), Some("3135556"));
    }

    #[test]
    fn size_and_pinterest() {
        // 3 Min. 1080p → 25 MB: 480p
        let (bps, h, ok, already) = size_plan(180.0, 120 << 20, 1080, 25 << 20);
        assert!(ok && !already);
        assert_eq!(h, 480);
        assert!((bps as f64 + 128_000.0) * 180.0 / 8.0 < (25u64 << 20) as f64);
        assert!(size_plan(60.0, 10 << 20, 720, 16 << 20).3);
        assert!(!size_plan(3600.0, 900 << 20, 1080, 5 << 20).2);
        assert_eq!(board_path("https://de.pinterest.com/nawras/wohnen%20ideen/?x=1"), Some(("nawras".into(), "wohnen ideen".into())));
        assert_eq!(board_path("https://www.pinterest.com/pin/123/"), None);
        assert_eq!(board_path("https://www.pinterest.com/nawras/"), None);
        assert_eq!(board_path("https://www.youtube.com/a/b/"), None);
        let v: serde_json::Value = serde_json::from_str(r#"{"resource_response":{"bookmark":"Y2","data":[
            {"type":"pin","id":"1","images":{"236x":{"url":"https://i.pinimg.com/236x/a.jpg"},"orig":{"url":"https://i.pinimg.com/originals/a.jpg"}}},
            {"type":"pin","id":"2","videos":{"video_list":{"V_HLSV4":{"url":"https://v/b.m3u8"},"V_720P":{"url":"https://v/b720.mp4","width":720},"V_EXP3":{"url":"https://v/b3.mp4","width":360}}}},
            {"type":"pin","id":"3","story_pin_data":{"pages":[{"blocks":[{"video":{"video_list":{"V_HLSV3_MOBILE":{"url":"https://v/c.m3u8"}}}}]}]}},
            {"type":"story","id":"9"},{"type":"pin","id":"4"}]}}"#).unwrap();
        let (pins, next) = parse_feed(&v);
        assert_eq!(next.as_deref(), Some("Y2"));
        assert_eq!(pins.iter().map(|p| p.id.as_str()).collect::<Vec<_>>(), ["1", "2", "3"]);
        assert_eq!(pins[0].image.as_deref(), Some("https://i.pinimg.com/originals/a.jpg"));
        assert_eq!(pins[1].video.as_deref(), Some("https://v/b720.mp4"));
        assert!(pins[2].ytdlp && pins[2].video.is_none());
        assert_eq!(safe_name("a/b?"), "a b");
        assert_eq!(url_enc("a b/ü"), "a%20b%2F%C3%BC");
    }

    #[test]
    fn og_parsing() {
        let html = r#"<meta property="og:image" content="https://a.example/x.jpg?x=1&amp;y=2"><meta property="og:image:width" content="10"><META name="twitter:image" content='https://b.example/y.png'>"#;
        assert_eq!(image_urls(html), vec!["https://a.example/x.jpg?x=1&y=2", "https://b.example/y.png"]);
    }
    #[test]
    fn vault_and_clean() {
        let base = std::env::temp_dir().join(format!("nj-x-{}", SystemTime::now().duration_since(SystemTime::UNIX_EPOCH).unwrap().as_nanos()));
        let v = Vault { dir: base.join("vault") };
        assert!(!v.has_password());
        v.set_password("1234").unwrap();
        assert!(v.check("1234").is_ok() && v.check("9999").is_err());
        let media = base.join("Videos");
        std::fs::create_dir_all(&media).unwrap();
        let f = media.join("سري.mp4");
        std::fs::write(&f, vec![1u8; 120_000]).unwrap();
        let e = v.add(&f).unwrap();
        assert!(!f.exists() && v.list().len() == 1);
        let back = v.restore(&e.id, &media).unwrap();
        assert!(Path::new(&back).exists() && v.list().is_empty());
        // Aufräumen: Duplikate, Reste, fehlende Verlaufseinträge
        std::fs::write(media.join("a.mp4"), vec![5u8; 200_000]).unwrap();
        std::thread::sleep(Duration::from_millis(20));
        std::fs::write(media.join("a (2).mp4"), vec![5u8; 200_000]).unwrap();
        std::fs::write(media.join("x.mp4.part"), b"xx").unwrap();
        let r = scan(&[media.clone()], &[media.join("gone.mp4").to_string_lossy().into()]);
        assert_eq!(r.duplicates.len(), 2);
        assert_eq!(r.duplicates.iter().filter(|d| d.keep).count(), 1);
        assert!(r.duplicates.iter().any(|d| d.keep && d.path.ends_with("a (2).mp4")));
        assert_eq!(r.temp.len(), 1);
        assert_eq!(r.missing.len(), 1);
        let (_, n) = remove(&[media.join("x.mp4.part").to_string_lossy().into()], false);
        assert_eq!(n, 1);
    }
}

// ---------------------------------------------------------------- 1.13: Größe nach Ziel

/// Plan für „auf X MB verkleinern“: (Video-Bitrate bit/s, Höhe, machbar, schon kleiner).
pub fn size_plan(dur_s: f64, src_bytes: u64, src_h: u32, target_bytes: u64) -> (u32, u32, bool, bool) {
    let already = src_bytes > 0 && src_bytes <= target_bytes;
    let sec = dur_s.max(1.0);
    let total = target_bytes as f64 * 8.0 * 0.94 / sec;
    let video = total - 128_000.0;
    let h = if video >= 2_600_000.0 { 1080 } else if video >= 1_300_000.0 { 720 } else if video >= 650_000.0 { 480 } else if video >= 320_000.0 { 360 } else { 240 };
    let height = if src_h > 0 && src_h < h { src_h } else { h };
    (video.max(100_000.0) as u32, height, video >= 120_000.0, already)
}

// ---------------------------------------------------------------- 1.13: Pinterest-Pinnwand

fn url_enc(s: &str) -> String {
    s.bytes()
        .map(|b| if b.is_ascii_alphanumeric() || b"-_.~".contains(&b) { (b as char).to_string() } else { format!("%{b:02X}") })
        .collect()
}

fn url_dec(s: &str) -> String {
    let b = s.as_bytes();
    let mut out = Vec::new();
    let mut i = 0;
    while i < b.len() {
        if b[i] == b'%' && i + 2 < b.len() {
            if let Ok(v) = u8::from_str_radix(&s[i + 1..i + 3], 16) {
                out.push(v);
                i += 3;
                continue;
            }
        }
        out.push(b[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).to_string()
}

/// (Benutzer, Pinnwand) aus einer Pinnwand-Adresse – nicht für Pins, Suche, Profile.
pub fn board_path(url: &str) -> Option<(String, String)> {
    let u = url.trim();
    let rest = u.strip_prefix("https://").or(u.strip_prefix("http://"))?;
    let (host, path) = rest.split_once('/')?;
    let host = host.to_lowercase();
    if !(host.starts_with("pinterest.") || host.contains(".pinterest.")) {
        return None;
    }
    let path = path.split(['?', '#']).next().unwrap_or("");
    let seg: Vec<&str> = path.split('/').filter(|s| !s.is_empty()).collect();
    if !(2..=3).contains(&seg.len()) {
        return None;
    }
    const RESERVED: [&str; 17] = ["pin", "search", "ideas", "today", "_", "explore", "business", "settings", "categories", "topics", "pin-builder", "resource", "news_hub", "login", "signup", "videos", "_tools"];
    if RESERVED.contains(&seg[0].to_lowercase().as_str()) || ["_saved", "_created", "pins", "boards"].contains(&seg[1].to_lowercase().as_str()) {
        return None;
    }
    Some((seg[0].to_string(), url_dec(seg[1])))
}

/// Ein Pin für die Galerie. `video` = direkte MP4; `ytdlp` = nur HLS/Einbettung → normaler Download.
#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
pub struct Pin {
    pub id: String,
    pub thumb: Option<String>,
    pub image: Option<String>,
    pub video: Option<String>,
    pub ytdlp: bool,
}

fn s_of(v: &serde_json::Value) -> Option<String> {
    v.as_str().filter(|s| !s.is_empty()).map(|s| s.to_string())
}

fn best_video(list: &serde_json::Value) -> (Option<String>, bool) {
    let Some(m) = list.as_object() else { return (None, false) };
    let mut best: Option<(i64, String)> = None;
    let mut hls = false;
    for (k, v) in m {
        let Some(u) = s_of(&v["url"]) else { continue };
        if k.to_uppercase().contains("HLS") || u.contains(".m3u8") {
            hls = true;
            continue;
        }
        let w = v["width"].as_i64().unwrap_or(0);
        if best.as_ref().map_or(true, |(bw, _)| w > *bw) {
            best = Some((w, u));
        }
    }
    let mp4 = best.map(|b| b.1);
    let only_hls = mp4.is_none() && hls;
    (mp4, only_hls)
}

pub fn parse_pin(o: &serde_json::Value) -> Option<Pin> {
    if o["type"].as_str() != Some("pin") {
        return None;
    }
    let id = s_of(&o["id"])?;
    let img = |keys: &[&str]| keys.iter().find_map(|k| s_of(&o["images"][*k]["url"]));
    let mut list = o["videos"]["video_list"].clone();
    let mut story_img = None;
    if !list.is_object() {
        if let Some(pages) = o["story_pin_data"]["pages"].as_array() {
            'outer: for p in pages {
                for b in p["blocks"].as_array().into_iter().flatten() {
                    if b["video"]["video_list"].is_object() {
                        list = b["video"]["video_list"].clone();
                        break 'outer;
                    }
                    if story_img.is_none() {
                        story_img = ["originals", "orig", "736x"].iter().find_map(|k| s_of(&b["image"]["images"][*k]["url"]));
                    }
                }
            }
        }
    }
    let (mp4, hls) = best_video(&list);
    let embedded = o["domain"].as_str().map(|d| d.to_lowercase()) != Some("uploaded by user".into()) && s_of(&o["embed"]["src"]).is_some();
    let image = img(&["orig", "originals", "736x", "474x"]).or(story_img);
    let thumb = img(&["236x", "474x", "orig"]).or(image.clone());
    if image.is_none() && mp4.is_none() && !hls && !embedded {
        return None;
    }
    let ytdlp = mp4.is_none() && (hls || embedded);
    Some(Pin { id, thumb, image, video: mp4, ytdlp })
}

/// Eine Seite von BoardFeedResource → Pins + nächstes Lesezeichen.
pub fn parse_feed(v: &serde_json::Value) -> (Vec<Pin>, Option<String>) {
    let rr = if v["resource_response"].is_object() { &v["resource_response"] } else { v };
    let pins = rr["data"].as_array().map(|a| a.iter().filter_map(parse_pin).collect()).unwrap_or_default();
    let bm = s_of(&rr["bookmark"]).filter(|b| b != "-end-" && b != "null");
    (pins, bm)
}

const PIN_UA: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36";

fn pin_api(a: &ureq::Agent, resource: &str, options: serde_json::Value) -> Result<serde_json::Value, String> {
    let data = url_enc(&serde_json::json!({ "options": options }).to_string());
    a.get(&format!("https://www.pinterest.com/resource/{resource}Resource/get/?data={data}"))
        .set("User-Agent", PIN_UA)
        .set("X-Pinterest-PWS-Handler", "www/[username].js")
        .set("Accept", "application/json")
        .call()
        .map_err(|e| e.to_string())?
        .into_string()
        .map_err(|e| e.to_string())
        .and_then(|t| serde_json::from_str(&t).map_err(|e| e.to_string()))
}

/// Lädt die Liste einer öffentlichen Pinnwand (höchstens 500 Pins): {name, pins}.
pub fn pinterest_board(url: &str) -> Result<serde_json::Value, String> {
    let a = agent();
    let mut real = url.to_string();
    if url.contains("pin.it/") {
        if let Ok(r) = a.get(url).set("User-Agent", PIN_UA).call() {
            real = r.get_url().to_string();
        }
    }
    let (user, slug) = board_path(&real).ok_or("not a board")?;
    let board = pin_api(&a, "Board", serde_json::json!({ "username": user, "slug": slug }))?;
    let board = &board["resource_response"]["data"];
    let id = s_of(&board["id"]).ok_or("board")?;
    let name = s_of(&board["name"]).unwrap_or(slug);
    let mut pins: Vec<Pin> = Vec::new();
    let mut bookmark: Option<String> = None;
    loop {
        let mut opt = serde_json::json!({ "board_id": id, "page_size": 50 });
        if let Some(b) = &bookmark {
            opt["bookmarks"] = serde_json::json!([b]);
        }
        let (page, next) = parse_feed(&pin_api(&a, "BoardFeed", opt)?);
        let empty = page.is_empty();
        for p in page {
            if !pins.iter().any(|x| x.id == p.id) {
                pins.push(p);
            }
        }
        bookmark = next;
        if bookmark.is_none() || empty || pins.len() >= 500 {
            break;
        }
    }
    pins.truncate(500);
    Ok(serde_json::json!({ "name": name, "pins": pins }))
}

pub fn safe_name(s: &str) -> String {
    let t: String = s.chars().map(|c| if "\\/:*?\"<>|\n\r\t".contains(c) { ' ' } else { c }).collect();
    let t: String = t.trim().chars().take(60).collect();
    if t.is_empty() { "Pinterest".into() } else { t }
}

/// Speichert einen Pin (Bild oder MP4) als `<dir>/<name>.<ext>`.
pub fn pinterest_save_one(pin: &Pin, dir: &Path, name: &str) -> Result<String, String> {
    let u = pin.video.clone().or(pin.image.clone()).ok_or("empty")?;
    std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    let r = agent().get(&u).set("User-Agent", PIN_UA).set("Referer", "https://www.pinterest.com/").call().map_err(|e| e.to_string())?;
    let ext = if pin.video.is_some() {
        "mp4".to_string()
    } else {
        let e = u.rsplit('.').next().unwrap_or("jpg").split('?').next().unwrap_or("jpg").to_lowercase();
        if ["jpg", "jpeg", "png", "webp", "gif"].contains(&e.as_str()) { e } else { "jpg".into() }
    };
    let p = dir.join(format!("{name}.{ext}"));
    let mut f = std::fs::File::create(&p).map_err(|e| e.to_string())?;
    std::io::copy(&mut r.into_reader().take(500 * 1024 * 1024), &mut f).map_err(|e| e.to_string())?;
    Ok(p.to_string_lossy().to_string())
}
