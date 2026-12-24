// NJ Video für Windows – Hintergrundlogik.
// yt-dlp (+ FFmpeg, + Deno für YouTube) laden die Medien; Tray, Zwischenablage-Überwachung,
// Vorschau, Verkleinern und Ein-Klick-Update laufen hier.
#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::io::{BufRead, BufReader, Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Emitter, Manager, State, WebviewUrl, WebviewWindowBuilder, WindowEvent, Wry};
use tauri_plugin_clipboard_manager::ClipboardExt;
use tauri_plugin_opener::OpenerExt;

mod extra;

#[cfg(windows)]
use std::os::windows::process::CommandExt;

const CREATE_NO_WINDOW: u32 = 0x0800_0000;
const SUB_LANGS: &str = "ar,de,en,ar-orig,de-orig,en-orig";

// ---------------------------------------------------------------- Zustand

#[derive(Default)]
struct Jobs(Arc<Mutex<HashMap<String, Child>>>);

struct Flags {
    watch_clipboard: AtomicBool,
    close_to_tray: AtomicBool,
    pending_toast: Mutex<String>,
    /// 1.7.0: Link aus der Browser-Erweiterung beim ersten Start (Oberfläche noch nicht bereit)
    pending_link: Mutex<Option<serde_json::Value>>,
}

// ---------------------------------------------------------------- 1.7.0: Browser-Erweiterung (njvideo://)

/// Prozent-Kodierung auflösen (UTF-8, „+“ = Leerzeichen).
fn percent_decode(s: &str) -> String {
    let b = s.as_bytes();
    let mut out = Vec::with_capacity(b.len());
    let mut i = 0;
    while i < b.len() {
        match b[i] {
            b'%' if i + 2 < b.len() => {
                match std::str::from_utf8(&b[i + 1..i + 3]).ok().and_then(|h| u8::from_str_radix(h, 16).ok()) {
                    Some(v) => { out.push(v); i += 3; continue; }
                    None => out.push(b'%'),
                }
            }
            b'+' => out.push(b' '),
            c => out.push(c),
        }
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

/// „njvideo://download?type=audio&url=…“ → (Link, nur Audio)
fn parse_nj_link(arg: &str) -> Option<(String, bool)> {
    let a = arg.trim().trim_matches('"');
    if !a.to_ascii_lowercase().starts_with("njvideo:") { return None; }
    let query = a.split_once('?').map(|x| x.1).unwrap_or("");
    let mut url = None;
    let mut audio = false;
    for part in query.split('&') {
        let (k, v) = part.split_once('=').unwrap_or((part, ""));
        match k {
            "url" => url = Some(percent_decode(v)),
            "type" => audio = v == "audio",
            _ => {}
        }
    }
    let url = url?;
    if url.starts_with("http://") || url.starts_with("https://") { Some((url, audio)) } else { None }
}

fn link_from_args(args: &[String]) -> Option<serde_json::Value> {
    args.iter().find_map(|a| parse_nj_link(a)).map(|(url, audio)| serde_json::json!({ "url": url, "audio": audio, "fromBrowser": true }))
}

/// Protokoll „njvideo://“ für den aktuellen Benutzer eintragen (ohne Adminrechte, bei jedem Start aktualisiert).
#[cfg(windows)]
fn register_protocol() {
    let Ok(exe) = std::env::current_exe() else { return };
    let cmd = format!("\"{}\" \"%1\"", exe.to_string_lossy());
    let key = "HKCU\\Software\\Classes\\njvideo";
    let run = |args: &[&str]| {
        let _ = Command::new("reg").args(args).creation_flags(CREATE_NO_WINDOW).output();
    };
    run(&["add", key, "/ve", "/d", "URL:NJ Video", "/f"]);
    run(&["add", key, "/v", "URL Protocol", "/d", "", "/f"]);
    run(&["add", &format!("{key}\\shell\\open\\command"), "/ve", "/d", &cmd, "/f"]);
}

#[cfg(not(windows))]
fn register_protocol() {}

struct TrayItems {
    open: MenuItem<Wry>,
    video: MenuItem<Wry>,
    audio: MenuItem<Wry>,
    quit: MenuItem<Wry>,
}

#[derive(Deserialize, Clone)]
pub struct Job {
    pub id: String,
    pub url: String,
    pub audio: bool,
    /// Höhe in Pixel („360“…„2160“) oder „best“
    pub quality: String,
    /// Video: mp4 | mkv | webm – Audio: mp3 | m4a | opus | wav | flac
    #[serde(default)]
    pub format: String,
    pub subs: bool,
    pub playlist: bool,
    pub dir: String,
    /// Titelbild zusätzlich als JPG speichern
    #[serde(default)]
    pub thumb: bool,
}

#[derive(Serialize, Clone, Default)]
struct Event {
    id: String,
    kind: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    title: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    percent: Option<f64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    speed: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    eta: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    path: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    ok: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    canceled: Option<bool>,
    #[serde(skip_serializing_if = "Option::is_none")]
    error: Option<String>,
}

fn ev(id: &str, kind: &str) -> Event {
    Event { id: id.into(), kind: kind.into(), ..Default::default() }
}

// ---------------------------------------------------------------- Pfade

fn exe_dir() -> PathBuf {
    std::env::current_exe().ok().and_then(|p| p.parent().map(Path::to_path_buf)).unwrap_or_default()
}

/// Portable Version: neben der .exe liegt „portable.txt“ → alle Daten im Unterordner „data“.
fn is_portable() -> bool {
    exe_dir().join("portable.txt").exists()
}

fn data_dir(app: &AppHandle) -> Result<PathBuf, String> {
    let d = if is_portable() {
        exe_dir().join("data")
    } else {
        app.path().app_local_data_dir().map_err(|e| e.to_string())?
    };
    std::fs::create_dir_all(&d).map_err(|e| format!("Datenordner: {e}"))?;
    Ok(d)
}

fn bin_name(name: &str) -> String {
    if cfg!(windows) { format!("{name}.exe") } else { name.to_string() }
}

/// Ordner mit ffmpeg/ffprobe/deno (Programmordner bzw. neben der portablen .exe)
fn tools_dir(app: &AppHandle) -> PathBuf {
    let candidates = [
        app.path().resource_dir().map(|p| p.join("bin")).unwrap_or_default(),
        exe_dir().join("bin"),
    ];
    for c in &candidates {
        if c.join(bin_name("ffmpeg")).exists() {
            return c.clone();
        }
    }
    candidates[0].clone()
}

/// yt-dlp wird in einen beschreibbaren Ordner kopiert, damit „yt-dlp -U“ funktioniert.
fn ytdlp_path(app: &AppHandle) -> Result<PathBuf, String> {
    let dir = data_dir(app)?.join("bin");
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let target = dir.join(bin_name("yt-dlp"));
    let bundled = tools_dir(app).join(bin_name("yt-dlp"));
    let need_copy = !target.exists()
        || std::fs::metadata(&target).map(|m| m.len() == 0).unwrap_or(true);
    if need_copy {
        std::fs::copy(&bundled, &target)
            .map_err(|e| format!("yt-dlp nicht gefunden ({}): {e}", bundled.display()))?;
    }
    Ok(target)
}

fn tool_command(app: &AppHandle, program: &Path) -> Command {
    let mut c = Command::new(program);
    // Deno/ffmpeg im PATH, damit yt-dlp YouTube-Prüfungen lösen kann
    let tools = tools_dir(app);
    let path = std::env::var_os("PATH").unwrap_or_default();
    let mut paths = vec![tools];
    paths.extend(std::env::split_paths(&path));
    if let Ok(joined) = std::env::join_paths(paths) {
        c.env("PATH", joined);
    }
    c.env("PYTHONUTF8", "1").env("PYTHONIOENCODING", "utf-8");
    #[cfg(windows)]
    c.creation_flags(CREATE_NO_WINDOW);
    c
}

fn ytdlp_version(app: &AppHandle) -> String {
    ytdlp_path(app)
        .ok()
        .and_then(|p| tool_command(app, &p).arg("--version").output().ok())
        .map(|o| String::from_utf8_lossy(&o.stdout).trim().to_string())
        .unwrap_or_default()
}

fn default_dirs(app: &AppHandle) -> (PathBuf, PathBuf) {
    let base = app
        .path()
        .download_dir()
        .or_else(|_| app.path().home_dir().map(|h| h.join("Downloads")))
        .unwrap_or_else(|_| exe_dir())
        .join("NJ Video");
    (base.join("Video"), base.join("Audio"))
}

// ---------------------------------------------------------------- yt-dlp-Argumente

/// Formatauswahl mit sicherem Standard: MP4 (H.264 + AAC) spielt auf jedem Gerät.
pub fn is_tiktok(url: &str) -> bool {
    let u = url.to_lowercase();
    ["tiktok.com", "vm.tiktok.", "vt.tiktok.", "tiktokv.com"].iter().any(|h| u.contains(h))
}

pub fn build_args(job: &Job, ffmpeg_dir: &Path) -> Vec<String> {
    let mut a: Vec<String> = vec![
        "--newline".into(),
        "--encoding".into(),
        "utf-8".into(),
        "--no-colors".into(),
        "--no-simulate".into(),
        "--no-mtime".into(),
        "--ffmpeg-location".into(),
        ffmpeg_dir.to_string_lossy().into(),
        "-P".into(),
        job.dir.clone(),
        "-P".into(),
        format!("temp:{}", Path::new(&job.dir).join(".nj-temp").to_string_lossy()),
        "--progress-template".into(),
        "download:NJP|%(progress._percent_str)s|%(progress._speed_str)s|%(progress._eta_str)s".into(),
        "--print".into(),
        "before_dl:NJT|%(title)s".into(),
        "--print".into(),
        "after_move:NJF|%(filepath)s".into(),
        "--embed-metadata".into(),
        "--windows-filenames".into(),
        "--trim-filenames".into(),
        "160".into(),
    ];
    if job.playlist {
        a.extend(["--yes-playlist".into(), "-o".into(),
            "%(playlist_title|Playlist).80B/%(playlist_index|0)03d - %(title).120B.%(ext)s".into()]);
    } else {
        a.extend(["--no-playlist".into(), "-o".into(), "%(title).150B.%(ext)s".into()]);
    }
    if job.audio {
        let fmt = match job.format.as_str() {
            "m4a" | "opus" | "wav" | "flac" => job.format.as_str(),
            _ => "mp3",
        };
        a.extend(["-f".into(), "ba/b".into(), "-x".into(), "--audio-format".into(), fmt.into(),
            "--audio-quality".into(), "0".into()]);
        if fmt != "wav" {
            a.push("--embed-thumbnail".into());
        }
    } else {
        let h = if job.quality == "best" { None } else { job.quality.parse::<u32>().ok().or(Some(720)) };
        let hf = h.map(|h| format!("[height<={h}]")).unwrap_or_default();
        match job.format.as_str() {
            "mkv" => a.extend([
                "-f".into(), format!("bv*{hf}+ba/b{hf}/bv*+ba/b"),
                "--merge-output-format".into(), "mkv".into(),
            ]),
            "webm" => a.extend([
                "-f".into(), format!("bv*{hf}[ext=webm]+ba[ext=webm]/bv*{hf}+ba/b{hf}/b"),
                "--merge-output-format".into(), "webm/mkv".into(),
            ]),
            _ => {
                // 1.13: TikTok ohne Wasserzeichen – die gekennzeichnete Kopie ausschließen
                let tt = if is_tiktok(&job.url) { "b[format_note!*=watermark][format_id!*=download]/" } else { "" };
                // MP4: zuerst H.264 + AAC (überall abspielbar), sonst bestes Verfügbares
                a.extend([
                    "-f".into(),
                    format!("{tt}bv*{hf}[vcodec^=avc1]+ba[acodec^=mp4a]/b{hf}[ext=mp4]/bv*{hf}[vcodec^=avc1]+ba/bv*{hf}+ba/b{hf}/b"),
                    "--merge-output-format".into(), "mp4/mkv".into(),
                ]);
            }
        }
        if job.subs {
            a.extend(["--write-subs".into(), "--write-auto-subs".into(),
                "--sub-langs".into(), SUB_LANGS.into(), "--embed-subs".into()]);
        }
    }
    if job.thumb {
        a.extend(["--write-thumbnail".into(), "--convert-thumbnails".into(), "jpg".into()]);
    }
    a.push("--".into());
    a.push(job.url.clone());
    a
}

/// Fertige Mediendateien im Ordner (und eine Ebene darunter), die nach `since` geändert wurden – neueste zuerst.
fn newest_files(dir: &Path, since: std::time::SystemTime) -> Vec<String> {
    let mut out: Vec<(std::time::SystemTime, String)> = Vec::new();
    let mut scan = |d: &Path| {
        if let Ok(rd) = std::fs::read_dir(d) {
            for e in rd.flatten() {
                let p = e.path();
                if !p.is_file() {
                    continue;
                }
                const MEDIA: [&str; 12] = ["mp4", "mkv", "webm", "mov", "avi", "mp3", "m4a", "opus", "ogg", "wav", "flac", "aac"];
                let ext = p.extension().map(|e| e.to_string_lossy().to_lowercase()).unwrap_or_default();
                if !MEDIA.contains(&ext.as_str()) {
                    continue;
                }
                if let Ok(m) = e.metadata().and_then(|m| m.modified()) {
                    if m >= since {
                        out.push((m, p.to_string_lossy().to_string()));
                    }
                }
            }
        }
    };
    scan(dir);
    if let Ok(rd) = std::fs::read_dir(dir) {
        for e in rd.flatten() {
            if e.path().is_dir() && !e.file_name().to_string_lossy().starts_with('.') {
                scan(&e.path());
            }
        }
    }
    out.sort_by(|a, b| b.0.cmp(&a.0));
    out.into_iter().map(|(_, p)| p).collect()
}

fn clean(s: &str) -> Option<String> {
    let t = s.trim();
    if t.is_empty() || t == "NA" || t == "Unknown" { None } else { Some(t.to_string()) }
}

fn log_line(app: &AppHandle, text: &str) {
    if let Ok(d) = data_dir(app) {
        if let Ok(mut f) = std::fs::OpenOptions::new().create(true).append(true).open(d.join("nj-video.log")) {
            let _ = writeln!(f, "{text}");
        }
    }
}

// ---------------------------------------------------------------- Befehle

#[tauri::command]
fn nj_init(app: AppHandle, flags: State<Flags>) -> Result<serde_json::Value, String> {
    let (video, audio) = default_dirs(&app);
    let _ = std::fs::create_dir_all(&video);
    let _ = std::fs::create_dir_all(&audio);
    let tools = tools_dir(&app);
    Ok(serde_json::json!({
        "videoDir": video.to_string_lossy(),
        "audioDir": audio.to_string_lossy(),
        "ytdlp": ytdlp_version(&app),
        "version": app.package_info().version.to_string(),
        "portable": is_portable(),
        "deno": tools.join(bin_name("deno")).exists(),
        "pendingLink": flags.pending_link.lock().ok().and_then(|mut p| p.take()),
    }))
}

#[tauri::command]
fn nj_start(app: AppHandle, jobs: State<Jobs>, mut job: Job) -> Result<(), String> {
    let ytdlp = ytdlp_path(&app)?;
    let tools = tools_dir(&app);
    // Leerer oder relativer Zielordner → Standardordner (sonst landet die Datei im Arbeitsordner, z. B. Desktop)
    if job.dir.trim().is_empty() || !Path::new(&job.dir).is_absolute() {
        let (v, a) = default_dirs(&app);
        job.dir = (if job.audio { a } else { v }).to_string_lossy().to_string();
    }
    let started = std::time::SystemTime::now();
    let job_dir = PathBuf::from(&job.dir);
    std::fs::create_dir_all(&job.dir).map_err(|e| format!("Zielordner nicht beschreibbar ({}): {e}", job.dir))?;
    let args = build_args(&job, &tools);
    log_line(&app, &format!("START {} {:?}", job.id, args));
    let mut child = tool_command(&app, &ytdlp)
        .current_dir(&job.dir)
        .args(&args)
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .stdin(Stdio::null())
        .spawn()
        .map_err(|e| format!("Start fehlgeschlagen: {e}"))?;
    let stdout = child.stdout.take();
    let stderr = child.stderr.take();
    let id = job.id.clone();
    jobs.0.lock().unwrap().insert(id.clone(), child);

    let err_lines = Arc::new(Mutex::new(Vec::<String>::new()));
    if let Some(err) = stderr {
        let buf = err_lines.clone();
        std::thread::spawn(move || {
            for line in BufReader::new(err).lines().map_while(Result::ok) {
                let mut b = buf.lock().unwrap();
                b.push(line);
                if b.len() > 30 {
                    b.remove(0);
                }
            }
        });
    }

    let map = jobs.0.clone();
    let app2 = app.clone();
    std::thread::spawn(move || {
        let mut reported: Vec<String> = Vec::new();
        if let Some(out) = stdout {
            let mut reader = BufReader::new(out);
            let mut raw = Vec::new();
            loop {
                raw.clear();
                match reader.read_until(b'\n', &mut raw) {
                    Ok(0) | Err(_) => break,
                    Ok(_) => {}
                }
                let line = String::from_utf8_lossy(&raw).trim_end_matches(['\r', '\n']).to_string();
                if let Some(rest) = line.strip_prefix("NJP|") {
                    let p: Vec<&str> = rest.split('|').collect();
                    let mut e = ev(&id, "progress");
                    e.percent = p.first().and_then(|v| v.trim().trim_end_matches('%').trim().parse::<f64>().ok());
                    e.speed = p.get(1).and_then(|v| clean(v));
                    e.eta = p.get(2).and_then(|v| clean(v));
                    if e.percent.is_some() {
                        let _ = app2.emit("nj-event", e);
                    }
                } else if let Some(title) = line.strip_prefix("NJT|") {
                    let mut e = ev(&id, "title");
                    e.title = Some(title.trim().to_string());
                    let _ = app2.emit("nj-event", e);
                } else if let Some(path) = line.strip_prefix("NJF|") {
                    reported.push(path.trim().to_string());
                }
            }
        }
        let child = map.lock().unwrap().remove(&id);
        let mut e = ev(&id, "done");
        let mut ok = false;
        match child {
            None => {
                e.ok = Some(false);
                e.canceled = Some(true);
            }
            Some(mut c) => {
                ok = c.wait().map(|s| s.success()).unwrap_or(false);
                // kurz warten, bis stderr vollständig gelesen ist
                std::thread::sleep(std::time::Duration::from_millis(200));
                e.ok = Some(ok);
                if !ok {
                    let lines = err_lines.lock().unwrap();
                    let errors: Vec<&String> = lines.iter().filter(|l| l.contains("ERROR")).collect();
                    let msg = if errors.is_empty() { lines.join("\n") } else {
                        errors.iter().map(|s| s.as_str()).collect::<Vec<_>>().join("\n")
                    };
                    log_line(&app2, &format!("FEHLER {id}: {}", lines.join("\n")));
                    e.error = Some(msg);
                }
            }
        }
        // Gemeldete Pfade prüfen; fehlt eine Datei (z. B. Zeichensatzproblem), die neuesten Dateien im Zielordner nehmen
        let mut files: Vec<String> = reported.iter().filter(|p| Path::new(p).exists()).cloned().collect();
        let wanted = reported.len().max(1);
        if ok && files.len() < wanted {
            let mut found = newest_files(&job_dir, started);
            found.retain(|f| !files.contains(f));
            let missing = wanted - files.len();
            files.extend(found.into_iter().take(missing));
        }
        log_line(&app2, &format!("ENDE {id} ok={ok} gemeldet={reported:?} dateien={files:?}"));
        for f in &files {
            let mut fe = ev(&id, "file");
            fe.title = Path::new(f).file_stem().map(|s| s.to_string_lossy().to_string());
            fe.path = Some(f.clone());
            let _ = app2.emit("nj-event", fe);
        }
        let _ = app2.emit("nj-event", e);
    });
    Ok(())
}

fn kill_tree(child: &mut Child) {
    #[cfg(windows)]
    {
        let _ = Command::new("taskkill")
            .args(["/PID", &child.id().to_string(), "/T", "/F"])
            .creation_flags(CREATE_NO_WINDOW)
            .status();
    }
    let _ = child.kill();
    let _ = child.wait();
}

#[tauri::command]
fn nj_cancel(jobs: State<Jobs>, id: String) -> Result<(), String> {
    if let Some(mut child) = jobs.0.lock().unwrap().remove(&id) {
        kill_tree(&mut child);
    }
    Ok(())
}

/// Vorschau: Titel, Bild, Dauer und geschätzte Größen je Qualität.
#[tauri::command]
async fn nj_probe(app: AppHandle, url: String) -> Result<serde_json::Value, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let ytdlp = ytdlp_path(&app)?;
        let out = tool_command(&app, &ytdlp)
            .args(["-J", "--no-playlist", "--no-warnings", "--flat-playlist", "--", &url])
            .output()
            .map_err(|e| e.to_string())?;
        if !out.status.success() {
            return Err(String::from_utf8_lossy(&out.stderr).lines().last().unwrap_or("").to_string());
        }
        let v: serde_json::Value = serde_json::from_slice(&out.stdout).map_err(|e| e.to_string())?;
        let formats = v["formats"].as_array().cloned().unwrap_or_default();
        let size = |f: &serde_json::Value| f["filesize"].as_f64().or(f["filesize_approx"].as_f64()).unwrap_or(0.0);
        let best_audio = formats.iter()
            .filter(|f| f["vcodec"].as_str() == Some("none") && f["acodec"].as_str().map(|a| a != "none").unwrap_or(false))
            .map(size).fold(0.0, f64::max);
        let mut sizes = serde_json::Map::new();
        for h in [360u64, 480, 720, 1080, 1440, 2160] {
            let best = formats.iter()
                .filter(|f| f["height"].as_u64() == Some(h) && f["vcodec"].as_str().map(|c| c != "none").unwrap_or(false))
                .map(|f| size(f) + if f["acodec"].as_str() == Some("none") { best_audio } else { 0.0 })
                .fold(0.0, f64::max);
            if best > 0.0 {
                sizes.insert(h.to_string(), serde_json::json!(best));
            } else if formats.iter().any(|f| f["height"].as_u64() == Some(h)) {
                sizes.insert(h.to_string(), serde_json::json!(0));
            }
        }
        if best_audio > 0.0 {
            sizes.insert("audio".into(), serde_json::json!(best_audio));
        }
        let entries = v["entries"].as_array().map(|e| e.len()).unwrap_or(0);
        Ok(serde_json::json!({
            "title": v["title"], "thumbnail": v["thumbnail"], "duration": v["duration"],
            "uploader": v["uploader"].as_str().or(v["channel"].as_str()),
            "sizes": sizes, "entries": entries,
        }))
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Liefert den Text der Untertitel (VTT/SRT) in der gewünschten Sprache – zuerst neben dem Video,
/// sonst per yt-dlp vom Link (ohne Video). Fehler „nosubs“, wenn es keine gibt.
#[tauri::command]
async fn nj_subs(app: AppHandle, path: String, url: String, lang: String) -> Result<String, String> {
    tauri::async_runtime::spawn_blocking(move || {
        if !lang.chars().all(|c| c.is_ascii_alphabetic()) || lang.is_empty() || lang.len() > 3 {
            return Err("lang".into());
        }
        if let Some(f) = extra::find_sidecar_subs(Path::new(&path), &lang) {
            return std::fs::read_to_string(f).map_err(|e| e.to_string());
        }
        if !url.starts_with("http") {
            return Err("nosubs".into());
        }
        let dir = std::env::temp_dir().join("nj_dub");
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
        let ytdlp = ytdlp_path(&app)?;
        let langs = format!("{lang},{lang}-orig,{lang}-.*");
        let tpl = dir.join("s.%(ext)s").to_string_lossy().to_string();
        let _ = tool_command(&app, &ytdlp)
            .args(["--skip-download", "--write-subs", "--write-auto-subs", "--no-playlist", "--no-warnings",
                   "--sub-langs", &langs, "--sub-format", "vtt/srt/best", "-o", &tpl, "--", &url])
            .output()
            .map_err(|e| e.to_string())?;
        let mut files: Vec<PathBuf> = std::fs::read_dir(&dir).map_err(|e| e.to_string())?.flatten().map(|e| e.path())
            .filter(|p| matches!(p.extension().and_then(|e| e.to_str()), Some("vtt") | Some("srt"))).collect();
        files.sort_by_key(|p| p.to_string_lossy().contains("-orig"));
        match files.first() {
            Some(f) => std::fs::read_to_string(f).map_err(|e| e.to_string()),
            None => Err("nosubs".into()),
        }
    })
    .await
    .map_err(|e| e.to_string())?
}

#[tauri::command]
async fn nj_update_ytdlp(app: AppHandle) -> Result<String, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let p = ytdlp_path(&app)?;
        let out = tool_command(&app, &p).arg("-U").output().map_err(|e| e.to_string())?;
        if !out.status.success() {
            return Err(String::from_utf8_lossy(&out.stderr).to_string());
        }
        Ok(ytdlp_version(&app))
    })
    .await
    .map_err(|e| e.to_string())?
}

#[tauri::command]
fn nj_file_info(path: String) -> serde_json::Value {
    match std::fs::metadata(&path) {
        Ok(m) => serde_json::json!({ "exists": true, "size": m.len() }),
        Err(_) => serde_json::json!({ "exists": false, "size": 0 }),
    }
}

#[tauri::command]
fn nj_delete_file(path: String) -> Result<bool, String> {
    std::fs::remove_file(&path).map(|_| true).map_err(|e| e.to_string())
}

#[tauri::command]
fn nj_open(app: AppHandle, path: String) -> Result<(), String> {
    app.opener().open_path(path, None::<&str>).map_err(|e| e.to_string())
}

#[tauri::command]
fn nj_reveal(app: AppHandle, path: String) -> Result<(), String> {
    if Path::new(&path).is_dir() {
        return app.opener().open_path(path, None::<&str>).map_err(|e| e.to_string());
    }
    app.opener().reveal_item_in_dir(path).map_err(|e| e.to_string())
}

#[tauri::command]
fn nj_open_log(app: AppHandle) -> Result<(), String> {
    let p = data_dir(&app)?.join("nj-video.log");
    if !p.exists() {
        let _ = std::fs::write(&p, "NJ Video\n");
    }
    app.opener().open_path(p.to_string_lossy().to_string(), None::<&str>).map_err(|e| e.to_string())
}

#[tauri::command]
fn nj_settings(flags: State<Flags>, watch: bool, tray: bool) {
    flags.watch_clipboard.store(watch, Ordering::Relaxed);
    flags.close_to_tray.store(tray, Ordering::Relaxed);
}

#[tauri::command]
fn nj_tray_labels(items: State<TrayItems>, open: String, video: String, audio: String, quit: String) {
    let _ = items.open.set_text(open);
    let _ = items.video.set_text(video);
    let _ = items.audio.set_text(audio);
    let _ = items.quit.set_text(quit);
}

/// Video verkleinern (z. B. für WhatsApp) – Original bleibt erhalten.
#[tauri::command]
fn nj_compress(app: AppHandle, jobs: State<Jobs>, id: String, input: String, height: u32, target_mb: Option<f64>) -> Result<String, String> {
    let tools = tools_dir(&app);
    let inp = PathBuf::from(&input);
    let stem = inp.file_stem().map(|s| s.to_string_lossy().to_string()).unwrap_or_else(|| "video".into());
    // 1.13: Größe nach Ziel (Entwurf „ج“) – Bitrate und Höhe aus Dauer und Ziel-MB
    let plan = target_mb.filter(|m| *m > 0.0).map(|mb| {
        let (dur, h, size) = media_probe(&app, &input);
        extra::size_plan(dur, size, h, (mb * 1024.0 * 1024.0) as u64)
    });
    let height = plan.map(|p| p.1).unwrap_or(height);
    let out = match target_mb {
        Some(mb) if plan.is_some() => inp.with_file_name(format!("{stem} ({} MB).mp4", (mb * 10.0).round() / 10.0)),
        _ => inp.with_file_name(format!("{stem} ({height}p).mp4")),
    };
    // Dauer mit ffprobe
    let dur = tool_command(&app, &tools.join(bin_name("ffprobe")))
        .args(["-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", &input])
        .output()
        .ok()
        .and_then(|o| String::from_utf8_lossy(&o.stdout).trim().parse::<f64>().ok())
        .unwrap_or(0.0);
    let scale = format!("scale=-2:'min({height},ih)'");
    let rate: Vec<String> = match plan {
        Some((bps, ..)) => vec!["-b:v".into(), bps.to_string(), "-maxrate".into(), ((bps as f64 * 1.15) as u32).to_string(), "-bufsize".into(), (bps * 2).to_string(),
            "-b:a".into(), "128k".into()],
        None => vec!["-crf".into(), "28".into(), "-b:a".into(), "96k".into()],
    };
    let mut child = tool_command(&app, &tools.join(bin_name("ffmpeg")))
        .args(["-y", "-i", &input, "-vf", &scale, "-c:v", "libx264", "-preset", "veryfast", "-c:a", "aac"])
        .args(&rate)
        .args(["-movflags", "+faststart", "-progress", "pipe:1", "-nostats"])
        .arg(&out)
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .stdin(Stdio::null())
        .spawn()
        .map_err(|e| e.to_string())?;
    let stdout = child.stdout.take();
    jobs.0.lock().unwrap().insert(id.clone(), child);
    let map = jobs.0.clone();
    let out_s = out.to_string_lossy().to_string();
    let out2 = out_s.clone();
    std::thread::spawn(move || {
        if let Some(o) = stdout {
            for line in BufReader::new(o).lines().map_while(Result::ok) {
                if let Some(us) = line.strip_prefix("out_time_us=").or(line.strip_prefix("out_time_ms=")) {
                    if let Ok(v) = us.trim().parse::<f64>() {
                        if dur > 0.0 {
                            let mut e = ev(&id, "cprogress");
                            e.percent = Some((v / 1_000_000.0 / dur * 100.0).clamp(0.0, 100.0));
                            let _ = app.emit("nj-event", e);
                        }
                    }
                }
            }
        }
        let child = map.lock().unwrap().remove(&id);
        let mut e = ev(&id, "cdone");
        match child {
            None => {
                e.ok = Some(false);
                e.canceled = Some(true);
                let _ = std::fs::remove_file(&out2);
            }
            Some(mut c) => {
                let ok = c.wait().map(|s| s.success()).unwrap_or(false);
                e.ok = Some(ok);
                e.path = Some(out2);
            }
        }
        let _ = app.emit("nj-event", e);
    });
    Ok(out_s)
}

// ---------------------------------------------------------------- Werkzeuge

#[derive(Deserialize, Clone, Default)]
pub struct ToolOpts {
    #[serde(default)]
    pub start: f64,
    #[serde(default)]
    pub end: f64,
    #[serde(default)]
    pub noise: bool,
    #[serde(default)]
    pub level: bool,
    #[serde(default)]
    pub speech: bool,
    /// Teilen für den Status: Länge eines Teils in Sekunden
    #[serde(default)]
    pub seg: f64,
    /// Tempo 0,5 – 2
    #[serde(default)]
    pub speed: f64,
}

fn probe_duration(app: &AppHandle, input: &str) -> f64 {
    let tools = tools_dir(app);
    tool_command(app, &tools.join(bin_name("ffprobe")))
        .args(["-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", input])
        .output()
        .ok()
        .and_then(|o| String::from_utf8_lossy(&o.stdout).trim().parse::<f64>().ok())
        .unwrap_or(0.0)
}

fn unique_path(dir: &Path, stem: &str, ext: &str) -> PathBuf {
    let clean: String = stem.chars().map(|c| if "\\/:*?\"<>|".contains(c) { '_' } else { c }).take(90).collect();
    let mut p = dir.join(format!("{clean}.{ext}"));
    let mut i = 2;
    while p.exists() {
        p = dir.join(format!("{clean} ({i}).{ext}"));
        i += 1;
    }
    p
}

fn hms(sec: f64) -> String {
    let s = sec.max(0.0) as u64;
    if s >= 3600 { format!("{}.{:02}.{:02}", s / 3600, s / 60 % 60, s % 60) } else { format!("{}.{:02}", s / 60, s % 60) }
}

/// Liefert die FFmpeg-Versuche (bei Stickern mehrere Qualitätsstufen) für ein Werkzeug.
pub fn tool_args(kind: &str, input: &str, out: &str, o: &ToolOpts) -> Result<Vec<Vec<String>>, String> {
    let s = |v: &str| v.to_string();
    let len = (o.end - o.start).max(0.3);
    let cut = vec![s("-ss"), format!("{:.3}", o.start), s("-t"), format!("{:.3}", len), s("-i"), s(input)];
    let tail = |mut v: Vec<String>| {
        v.extend([s("-progress"), s("pipe:1"), s("-nostats"), s(out)]);
        v
    };
    let mut base = vec![s("-y"), s("-hide_banner")];
    Ok(match kind {
        "clip" => {
            base.extend(cut);
            base.extend(["-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart"].map(s));
            vec![tail(base)]
        }
        "audio" => {
            base.extend(cut);
            base.extend(["-vn", "-c:a", "libmp3lame", "-q:a", "2"].map(s));
            vec![tail(base)]
        }
        "gif" => {
            base.extend(cut);
            base.extend([s("-filter_complex"),
                s("[0:v]fps=12,scale=480:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=160[p];[b][p]paletteuse=dither=bayer:bayer_scale=4"),
                s("-loop"), s("0")]);
            vec![tail(base)]
        }
        "sticker" => [(15, 60), (12, 45), (10, 32), (8, 22)]
            .iter()
            .map(|(fps, q)| {
                let mut v = base.clone();
                v.extend(cut.clone());
                v.extend([s("-vf"),
                    format!("fps={fps},scale=512:512:force_original_aspect_ratio=decrease,format=rgba,pad=512:512:(ow-iw)/2:(oh-ih)/2:color=black@0"),
                    s("-an"), s("-c:v"), s("libwebp"), s("-lossless"), s("0"), s("-q:v"), q.to_string(),
                    s("-compression_level"), s("4"), s("-loop"), s("0"), s("-preset"), s("picture")]);
                tail(v)
            })
            .collect(),
        "enhance" => {
            let mut f: Vec<&str> = Vec::new();
            if o.speech { f.push("highpass=f=90,lowpass=f=9000,equalizer=f=3000:t=q:w=1.2:g=4"); }
            if o.noise { f.push("afftdn=nf=-25"); }
            if o.level { f.push("loudnorm=I=-16:TP=-1.5:LRA=11"); }
            if f.is_empty() { return Err("no filter".into()); }
            base.extend([s("-i"), s(input)]);
            let audio_only = out.ends_with(".mp3") || out.ends_with(".m4a");
            if audio_only { base.push(s("-vn")); } else { base.extend(["-map", "0:v:0", "-map", "0:a:0", "-c:v", "copy"].map(s)); }
            base.extend([s("-af"), f.join(",")]);
            if out.ends_with(".mp3") { base.extend(["-c:a", "libmp3lame", "-q:a", "2"].map(s)); }
            else { base.extend(["-c:a", "aac", "-b:a", "192k"].map(s)); }
            if out.ends_with(".mp4") { base.extend(["-movflags", "+faststart"].map(s)); }
            vec![tail(base)]
        }
        "voice" => {
            base.extend([s("-i"), s(input)]);
            base.extend(["-vn", "-map", "0:a:0", "-ac", "1", "-ar", "48000", "-c:a", "libopus", "-b:a", "40k",
                "-application", "voip"].map(s));
            vec![tail(base)]
        }
        "split" => {
            // etwas kürzer als die Grenze, damit WhatsApp nicht nachschneidet
            let seg = (if o.seg > 0.0 { o.seg } else { 60.0 } - 0.2).max(1.0);
            base.extend([s("-i"), s(input)]);
            base.extend(["-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23", "-pix_fmt", "yuv420p"].map(s));
            base.extend([s("-force_key_frames"), format!("expr:gte(t,n_forced*{seg})"), s("-c:a"), s("aac"), s("-b:a"), s("128k"),
                s("-f"), s("segment"), s("-segment_time"), format!("{seg}"), s("-segment_time_delta"), s("0.05"), s("-reset_timestamps"), s("1"),
                s("-segment_start_number"), s("1"), s("-segment_format_options"), s("movflags=+faststart")]);
            vec![tail(base)]
        }
        "speed" => {
            let sp = if o.speed > 0.0 { o.speed.clamp(0.5, 2.0) } else { 1.5 };
            base.extend([s("-i"), s(input)]);
            let audio_only = out.ends_with(".mp3") || out.ends_with(".m4a");
            if audio_only {
                base.extend([s("-vn"), s("-af"), format!("atempo={sp:.3}")]);
            } else {
                base.extend([s("-filter_complex"), format!("[0:v]setpts=PTS/{sp:.3}[v];[0:a]atempo={sp:.3}[a]"), s("-map"), s("[v]"), s("-map"), s("[a]"),
                    s("-c:v"), s("libx264"), s("-preset"), s("veryfast"), s("-crf"), s("22"), s("-pix_fmt"), s("yuv420p"), s("-movflags"), s("+faststart")]);
            }
            if out.ends_with(".mp3") { base.extend(["-c:a", "libmp3lame", "-q:a", "2"].map(s)); } else { base.extend(["-c:a", "aac", "-b:a", "160k"].map(s)); }
            // Video ohne Ton: zweiter Versuch nur mit Bild
            let mut silent = vec![s("-y"), s("-hide_banner"), s("-i"), s(input), s("-an"), s("-vf"), format!("setpts=PTS/{sp:.3}"),
                s("-c:v"), s("libx264"), s("-preset"), s("veryfast"), s("-crf"), s("22"), s("-pix_fmt"), s("yuv420p"), s("-movflags"), s("+faststart")];
            silent = tail(silent);
            if audio_only { vec![tail(base)] } else { vec![tail(base), silent] }
        }
        "cover" => {
            base.extend([s("-ss"), format!("{:.3}", o.start), s("-i"), s(input)]);
            base.extend(["-frames:v", "1", "-q:v", "2"].map(s));
            vec![tail(base)]
        }
        _ => return Err(format!("unknown tool {kind}")),
    })
}

/// Werkzeug ausführen: Schneiden, Sticker, GIF, Audio-Ausschnitt, Ton verbessern, Sprachnachricht, Titelbild.
/// Das Original bleibt unverändert; das Ergebnis liegt im selben Ordner.
#[tauri::command]
fn nj_tool(app: AppHandle, jobs: State<Jobs>, id: String, input: String, kind: String, opts: ToolOpts) -> Result<String, String> {
    let tools = tools_dir(&app);
    let inp = PathBuf::from(&input);
    let dir = inp.parent().map(Path::to_path_buf).unwrap_or_default();
    let stem = inp.file_stem().map(|s| s.to_string_lossy().to_string()).unwrap_or_else(|| "NJ".into());
    let ext_in = inp.extension().map(|e| e.to_string_lossy().to_lowercase()).unwrap_or_default();
    let is_audio = ["mp3", "m4a", "opus", "ogg", "wav", "flac", "aac"].contains(&ext_in.as_str());
    let total = probe_duration(&app, &input);
    let range = format!("{}-{}", hms(opts.start), hms(opts.end));
    let mut result_dir: Option<PathBuf> = None;
    let out = match kind.as_str() {
        "split" => {
            let clean: String = stem.chars().map(|c| if "\\/:*?\"<>|%".contains(c) { '_' } else { c }).take(60).collect();
            let mut folder = dir.join(format!("{clean} (Status)"));
            let mut i = 2;
            while folder.exists() {
                folder = dir.join(format!("{clean} (Status {i})"));
                i += 1;
            }
            std::fs::create_dir_all(&folder).map_err(|e| e.to_string())?;
            result_dir = Some(folder.clone());
            folder.join(format!("{clean} %02d.mp4"))
        }
        "speed" => {
            let sp = if opts.speed > 0.0 { opts.speed.clamp(0.5, 2.0) } else { 1.5 };
            let ext = if !is_audio { "mp4" } else if ext_in == "mp3" { "mp3" } else { "m4a" };
            unique_path(&dir, &format!("{stem} ({}x)", format!("{sp:.2}").trim_end_matches('0').trim_end_matches('.')), ext)
        }
        "clip" => unique_path(&dir, &format!("{stem} (Clip {range})"), "mp4"),
        "audio" => unique_path(&dir, &format!("{stem} (Audio {range})"), "mp3"),
        "gif" => unique_path(&dir, &format!("{stem} (GIF)"), "gif"),
        "sticker" => unique_path(&dir, &format!("{stem} (Sticker)"), "webp"),
        "enhance" => unique_path(&dir, &format!("{stem} (HD-Audio)"), if !is_audio { "mp4" } else if ext_in == "mp3" { "mp3" } else { "m4a" }),
        "voice" => unique_path(&dir, &format!("{stem} (WhatsApp)"), "ogg"),
        "cover" => unique_path(&dir, &format!("{stem} (Cover)"), "jpg"),
        _ => return Err("unknown".into()),
    };
    let out_s = out.to_string_lossy().to_string();
    let attempts = tool_args(&kind, &input, &out_s, &opts)?;
    let dur = match kind.as_str() {
        "clip" | "audio" | "gif" | "sticker" => (opts.end - opts.start).max(0.3),
        "speed" => total / if opts.speed > 0.0 { opts.speed.clamp(0.5, 2.0) } else { 1.5 },
        _ => total,
    };
    let ffmpeg = tools.join(bin_name("ffmpeg"));
    let map = jobs.0.clone();
    let out2 = out_s.clone();
    std::thread::spawn(move || {
        let mut ok = false;
        let mut canceled = false;
        for args in attempts {
            let child = tool_command(&app, &ffmpeg).args(&args).stdout(Stdio::piped()).stderr(Stdio::null()).stdin(Stdio::null()).spawn();
            let mut child = match child {
                Ok(c) => c,
                Err(e) => {
                    log_line(&app, &format!("tool {kind}: {e}"));
                    break;
                }
            };
            let stdout = child.stdout.take();
            map.lock().unwrap().insert(id.clone(), child);
            if let Some(o) = stdout {
                for line in BufReader::new(o).lines().map_while(Result::ok) {
                    if let Some(us) = line.strip_prefix("out_time_us=").or(line.strip_prefix("out_time_ms=")) {
                        if let Ok(v) = us.trim().parse::<f64>() {
                            if dur > 0.0 {
                                let mut e = ev(&id, "tprogress");
                                e.percent = Some((v / 1_000_000.0 / dur * 100.0).clamp(0.0, 100.0));
                                let _ = app.emit("nj-event", e);
                            }
                        }
                    }
                }
            }
            match map.lock().unwrap().remove(&id) {
                None => {
                    canceled = true;
                    break;
                }
                Some(mut c) => ok = c.wait().map(|s| s.success()).unwrap_or(false),
            }
            if !ok {
                break;
            }
            // WhatsApp-Sticker: höchstens 500 KB
            let size = std::fs::metadata(&out2).map(|m| m.len()).unwrap_or(0);
            if kind == "sticker" && size > 490_000 {
                ok = false;
                continue;
            }
            break;
        }
        let mut e = ev(&id, "tdone");
        e.ok = Some(ok);
        e.canceled = Some(canceled);
        match (&result_dir, ok) {
            (Some(d), true) => e.path = Some(d.to_string_lossy().to_string()),
            (Some(d), false) => { let _ = std::fs::remove_dir_all(d); }
            (None, true) => e.path = Some(out2),
            (None, false) => { let _ = std::fs::remove_file(&out2); }
        }
        let _ = app.emit("nj-event", e);
    });
    Ok(out_s)
}



// ---------------------------------------------------------------- Bilder · Tresor · Aufräumen (1.4)

fn vault(app: &AppHandle) -> Result<extra::Vault, String> {
    Ok(extra::Vault { dir: data_dir(app)?.join(".nj-vault") })
}

fn vault_open(app: &AppHandle, pw: &str) -> Result<extra::Vault, String> {
    let v = vault(app)?;
    v.check(pw)?;
    Ok(v)
}

/// 1.9: Musik-Link (Spotify, Deezer, Anghami, Apple) → Titel + Künstler
#[tauri::command]
async fn nj_match(url: String) -> Result<serde_json::Value, String> {
    tauri::async_runtime::spawn_blocking(move || extra::match_song(&url)).await.map_err(|e| e.to_string())?
}

/// 1.9: Liedtext – zuerst .lrc neben der Datei, sonst LRCLIB
#[tauri::command]
async fn nj_lyrics(path: String, title: String, artist: String, duration: u64) -> Result<String, String> {
    tauri::async_runtime::spawn_blocking(move || {
        if let Some(l) = extra::sidecar_lrc(std::path::Path::new(&path)) {
            return Ok(l);
        }
        extra::lyrics(&title, &artist, duration)
    })
    .await
    .map_err(|e| e.to_string())?
}

/// 1.13: Dauer (s), kürzere Seite (px) und Größe (Bytes) einer Videodatei.
fn media_probe(app: &AppHandle, input: &str) -> (f64, u32, u64) {
    let tools = tools_dir(app);
    let out = tool_command(app, &tools.join(bin_name("ffprobe")))
        .args(["-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height:format=duration", "-of", "default=nw=1", input])
        .output()
        .map(|o| String::from_utf8_lossy(&o.stdout).to_string())
        .unwrap_or_default();
    let mut dur = 0.0;
    let (mut w, mut h) = (0u32, 0u32);
    for l in out.lines() {
        if let Some(v) = l.strip_prefix("duration=") { dur = v.trim().parse().unwrap_or(0.0); }
        if let Some(v) = l.strip_prefix("width=") { w = v.trim().parse().unwrap_or(0); }
        if let Some(v) = l.strip_prefix("height=") { h = v.trim().parse().unwrap_or(0); }
    }
    let short = if w > 0 && h > 0 { w.min(h) } else { h };
    (dur, short, std::fs::metadata(input).map(|m| m.len()).unwrap_or(0))
}

#[tauri::command]
fn nj_media_probe(app: AppHandle, input: String) -> serde_json::Value {
    let (dur, h, size) = media_probe(&app, &input);
    serde_json::json!({ "duration": dur, "height": h, "size": size })
}

/// 1.13: Pinterest-Pinnwand lesen (Entwurf „ب“).
#[tauri::command]
async fn nj_pinterest(url: String) -> Result<serde_json::Value, String> {
    tauri::async_runtime::spawn_blocking(move || extra::pinterest_board(&url)).await.map_err(|e| e.to_string())?
}

/// 1.13: gewählte Pins nach „NJ Video\Bilder\<Pinnwand>“ speichern; Fortschritt als Ereignis „pprogress“/„pdone“.
#[tauri::command]
fn nj_pin_save(app: AppHandle, id: String, board: String, pins: Vec<extra::Pin>) -> Result<String, String> {
    let (video, _) = default_dirs(&app);
    let base = video.parent().map(|p| p.join("Bilder")).unwrap_or_else(|| video.join("Bilder"));
    let name = extra::safe_name(&board);
    let dir = base.join(&name);
    let dir_s = dir.to_string_lossy().to_string();
    std::thread::spawn(move || {
        let total = pins.len().max(1);
        let mut ok = 0;
        for (i, p) in pins.iter().enumerate() {
            if !p.ytdlp && extra::pinterest_save_one(p, &dir, &format!("{name} {}", i + 1)).is_ok() {
                ok += 1;
            }
            let mut e = ev(&id, "pprogress");
            e.percent = Some((i + 1) as f64 * 100.0 / total as f64);
            let _ = app.emit("nj-event", e);
        }
        let mut e = ev(&id, "pdone");
        e.ok = Some(true);
        e.title = Some(ok.to_string());
        e.path = Some(dir.to_string_lossy().to_string());
        let _ = app.emit("nj-event", e);
    });
    Ok(dir_s)
}

/// Bilder aus einem öffentlichen Beitrag (Instagram, Facebook …) nach „NJ Video\Bilder“.
#[tauri::command]
async fn nj_images(app: AppHandle, url: String) -> Result<Vec<String>, String> {
    let (video, _) = default_dirs(&app);
    let dir = video.parent().map(|p| p.join("Bilder")).unwrap_or_else(|| video.join("Bilder"));
    tauri::async_runtime::spawn_blocking(move || extra::download_images(&url, &dir)).await.map_err(|e| e.to_string())?
}

#[tauri::command]
fn nj_vault_state(app: AppHandle) -> Result<bool, String> {
    Ok(vault(&app)?.has_password())
}

#[tauri::command]
fn nj_vault_setpw(app: AppHandle, pw: String) -> Result<(), String> {
    vault(&app)?.set_password(&pw)
}

#[tauri::command]
fn nj_vault_list(app: AppHandle, pw: String) -> Result<Vec<serde_json::Value>, String> {
    let v = vault_open(&app, &pw)?;
    Ok(v.list().into_iter().map(|e| {
        let path = v.path_of(&e.id).to_string_lossy().to_string();
        let mut j = serde_json::to_value(e).unwrap();
        j["path"] = serde_json::Value::String(path);
        j
    }).collect())
}

#[tauri::command]
fn nj_vault_add(app: AppHandle, pw: String, path: String) -> Result<(), String> {
    vault_open(&app, &pw)?.add(Path::new(&path)).map(|_| ())
}

#[tauri::command]
fn nj_vault_restore(app: AppHandle, pw: String, id: String) -> Result<String, String> {
    let (video, _) = default_dirs(&app);
    vault_open(&app, &pw)?.restore(&id, &video)
}

#[tauri::command]
fn nj_vault_delete(app: AppHandle, pw: String, id: String) -> Result<(), String> {
    vault_open(&app, &pw)?.delete(&id)
}

#[tauri::command]
async fn nj_clean_scan(dirs: Vec<String>, history: Vec<String>) -> Result<extra::CleanResult, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let d: Vec<PathBuf> = dirs.iter().map(PathBuf::from).filter(|p| p.exists()).collect();
        extra::scan(&d, &history)
    })
    .await
    .map_err(|e| e.to_string())
}

#[tauri::command]
async fn nj_clean_delete(paths: Vec<String>, recycle: bool) -> Result<serde_json::Value, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let (freed, n) = extra::remove(&paths, recycle);
        serde_json::json!({ "freed": freed, "count": n })
    })
    .await
    .map_err(|e| e.to_string())
}

/// Ein-Klick-Update: neue Setup.exe laden, starten und NJ Video schließen.
#[tauri::command]
async fn nj_install_update(app: AppHandle, url: String) -> Result<(), String> {
    tauri::async_runtime::spawn_blocking(move || {
        let tls = native_tls::TlsConnector::new().map_err(|e| e.to_string())?;
        let agent = ureq::AgentBuilder::new().tls_connector(Arc::new(tls)).build();
        let resp = agent.get(&url).call().map_err(|e| e.to_string())?;
        let total = resp.header("Content-Length").and_then(|v| v.parse::<f64>().ok()).unwrap_or(0.0);
        let target = std::env::temp_dir().join("NJ-Video-Setup-update.exe");
        let mut file = std::fs::File::create(&target).map_err(|e| e.to_string())?;
        let mut reader = resp.into_reader();
        let mut buf = vec![0u8; 256 * 1024];
        let mut done = 0f64;
        let mut last = 0f64;
        loop {
            let n = reader.read(&mut buf).map_err(|e| e.to_string())?;
            if n == 0 {
                break;
            }
            file.write_all(&buf[..n]).map_err(|e| e.to_string())?;
            done += n as f64;
            if total > 0.0 && (done - last) > total / 100.0 {
                last = done;
                let mut e = ev("update", "uprogress");
                e.percent = Some(done / total * 100.0);
                let _ = app.emit("nj-event", e);
            }
        }
        drop(file);
        // 1.12.0: „ثبّت وأعد التشغيل“ – still installieren (/S) und danach NJ Video wieder öffnen.
        // Falls das stille Installieren nicht geht, startet das normale Setup (wie bisher).
        let exe = std::env::current_exe().map_err(|e| e.to_string())?;
        let script = format!(
            "start \"\" /wait \"{}\" /S & start \"\" \"{}\"",
            target.display(),
            exe.display()
        );
        let silent = Command::new("cmd")
            .arg("/C")
            .raw_arg(&script)
            .creation_flags(CREATE_NO_WINDOW)
            .spawn();
        if silent.is_err() {
            Command::new(&target).spawn().map_err(|e| e.to_string())?;
        }
        app.exit(0);
        Ok(())
    })
    .await
    .map_err(|e| e.to_string())?
}

#[tauri::command]
fn nj_toast_url(flags: State<Flags>) -> String {
    flags.pending_toast.lock().unwrap().clone()
}

/// Antwort aus dem kleinen Hinweisfenster (Video/Audio/Ignorieren)
#[tauri::command]
fn nj_toast_action(app: AppHandle, action: String, url: String) {
    if let Some(w) = app.get_webview_window("toast") {
        let _ = w.close();
    }
    if action == "video" || action == "audio" {
        let _ = app.emit("nj-quick", serde_json::json!({ "url": url, "audio": action == "audio" }));
    }
}

// ---------------------------------------------------------------- Tray & Zwischenablage

fn show_main(app: &AppHandle) {
    if let Some(w) = app.get_webview_window("main") {
        let _ = w.show();
        let _ = w.unminimize();
        let _ = w.set_focus();
    }
}

fn is_video_link(s: &str) -> Option<String> {
    let t = s.trim();
    if t.contains(char::is_whitespace) || !(t.starts_with("http://") || t.starts_with("https://")) {
        return None;
    }
    const HOSTS: [&str; 12] = ["youtube.com", "youtu.be", "facebook.com", "fb.watch", "instagram.com", "tiktok.com",
        "twitter.com", "x.com", "vimeo.com", "dailymotion.com", "soundcloud.com", "twitch.tv"];
    if HOSTS.iter().any(|h| t.contains(h)) { Some(t.to_string()) } else { None }
}

fn show_toast(app: &AppHandle, url: &str) {
    *app.state::<Flags>().pending_toast.lock().unwrap() = url.to_string();
    if let Some(w) = app.get_webview_window("toast") {
        let _ = w.emit("nj-toast", url);
        let _ = w.show();
        return;
    }
    let (w, h) = (400.0, 170.0);
    let mut builder = WebviewWindowBuilder::new(app, "toast", WebviewUrl::App("toast.html".into()))
        .title("NJ Video")
        .inner_size(w, h)
        .resizable(false)
        .decorations(false)
        .always_on_top(true)
        .skip_taskbar(true)
        .focused(false);
    if let Ok(Some(m)) = app.primary_monitor() {
        let sf = m.scale_factor();
        let size = m.size();
        let x = size.width as f64 / sf - w - 18.0;
        let y = size.height as f64 / sf - h - 64.0;
        builder = builder.position(x, y);
    }
    let _ = builder.build();
}

/// 1.8.0: Tastenkürzel überall in Windows – Strg+Umschalt+D lädt den kopierten Link als Video, Strg+Umschalt+M als Audio.
fn register_hotkeys(app: &AppHandle) {
    use tauri_plugin_global_shortcut::{Code, GlobalShortcutExt, Modifiers, Shortcut, ShortcutState};
    let video = Shortcut::new(Some(Modifiers::CONTROL | Modifiers::SHIFT), Code::KeyD);
    let audio = Shortcut::new(Some(Modifiers::CONTROL | Modifiers::SHIFT), Code::KeyM);
    let plugin = tauri_plugin_global_shortcut::Builder::new()
        .with_handler(move |app, sc, ev| {
            if ev.state() != ShortcutState::Pressed { return; }
            let is_audio = sc == &audio;
            if sc != &video && !is_audio { return; }
            let text = app.clipboard().read_text().unwrap_or_default();
            let _ = app.emit("nj-quick", serde_json::json!({ "url": text, "audio": is_audio, "fromTray": true }));
        })
        .build();
    if app.plugin(plugin).is_ok() {
        let _ = app.global_shortcut().register(video);
        let _ = app.global_shortcut().register(audio);
    }
}

fn start_clipboard_watch(app: AppHandle) {
    std::thread::spawn(move || {
        let mut last = app.clipboard().read_text().unwrap_or_default();
        loop {
            std::thread::sleep(std::time::Duration::from_millis(1200));
            let flags = app.state::<Flags>();
            if !flags.watch_clipboard.load(Ordering::Relaxed) {
                continue;
            }
            let text = app.clipboard().read_text().unwrap_or_default();
            if text == last {
                continue;
            }
            last = text.clone();
            if let Some(url) = is_video_link(&text) {
                let main_focused = app.get_webview_window("main")
                    .and_then(|w| w.is_focused().ok())
                    .unwrap_or(false);
                if main_focused {
                    let _ = app.emit("nj-clip", url);
                } else {
                    let a = app.clone();
                    let _ = app.run_on_main_thread(move || show_toast(&a, &url));
                }
            }
        }
    });
}

fn build_tray(app: &tauri::App) -> tauri::Result<TrayItems> {
    let open = MenuItem::with_id(app, "open", "NJ Video", true, None::<&str>)?;
    let video = MenuItem::with_id(app, "video", "Video", true, None::<&str>)?;
    let audio = MenuItem::with_id(app, "audio", "Audio", true, None::<&str>)?;
    let quit = MenuItem::with_id(app, "quit", "Quit", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&open, &video, &audio, &quit])?;
    let mut tray = TrayIconBuilder::with_id("nj")
        .tooltip("NJ Video")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| match event.id.as_ref() {
            "open" => show_main(app),
            "quit" => app.exit(0),
            id @ ("video" | "audio") => {
                let text = app.clipboard().read_text().unwrap_or_default();
                let _ = app.emit("nj-quick", serde_json::json!({ "url": text, "audio": id == "audio", "fromTray": true }));
            }
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. } = event {
                show_main(tray.app_handle());
            }
        });
    if let Some(icon) = app.default_window_icon() {
        tray = tray.icon(icon.clone());
    }
    tray.build(app)?;
    Ok(TrayItems { open, video, audio, quit })
}

fn main() {
    tauri::Builder::default()
        .plugin(tauri_plugin_single_instance::init(|app, args, _cwd| {
            show_main(app);
            if let Some(q) = link_from_args(&args) { let _ = app.emit("nj-quick", q); }
        }))
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_clipboard_manager::init())
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_notification::init())
        .manage(Jobs::default())
        .manage(Flags {
            watch_clipboard: AtomicBool::new(true),
            close_to_tray: AtomicBool::new(true),
            pending_toast: Mutex::new(String::new()),
            pending_link: Mutex::new(link_from_args(&std::env::args().collect::<Vec<_>>())),
        })
        .setup(|app| {
            // Hauptfenster (Ziehen & Ablegen von Links im Fenster erlaubt)
            let mut b = WebviewWindowBuilder::new(app, "main", WebviewUrl::default())
                .title("NJ Video")
                .inner_size(1180.0, 760.0)
                .min_inner_size(900.0, 600.0)
                .center()
                .disable_drag_drop_handler();
            if is_portable() {
                b = b.data_directory(exe_dir().join("data").join("webview"));
            }
            b.build()?;
            let items = build_tray(app)?;
            app.manage(items);
            start_clipboard_watch(app.handle().clone());
            std::thread::spawn(register_protocol);
            register_hotkeys(app.handle());
            Ok(())
        })
        .on_window_event(|window, event| {
            if let WindowEvent::CloseRequested { api, .. } = event {
                if window.label() == "main" && window.state::<Flags>().close_to_tray.load(Ordering::Relaxed) {
                    let _ = window.hide();
                    api.prevent_close();
                    let _ = window.emit("nj-hidden", ());
                }
            }
        })
        .invoke_handler(tauri::generate_handler![
            nj_init, nj_start, nj_cancel, nj_probe, nj_update_ytdlp, nj_file_info, nj_delete_file,
            nj_open, nj_reveal, nj_open_log, nj_settings, nj_tray_labels, nj_compress,
            nj_tool, nj_images, nj_match, nj_lyrics, nj_vault_state, nj_vault_setpw, nj_vault_list, nj_vault_add, nj_vault_restore,
            nj_vault_delete, nj_clean_scan, nj_clean_delete, nj_install_update,
            nj_toast_url, nj_toast_action, nj_subs, nj_media_probe, nj_pinterest, nj_pin_save
        ])
        .run(tauri::generate_context!())
        .expect("NJ Video konnte nicht gestartet werden");
}

// ---------------------------------------------------------------- Tests

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn browser_links() {
        let (u, a) = parse_nj_link("njvideo://download?type=audio&url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3DjNQ%26t%3D5").unwrap();
        assert_eq!(u, "https://www.youtube.com/watch?v=jNQ&t=5");
        assert!(a);
        let (u, a) = parse_nj_link("\"njvideo://download?url=https%3A%2F%2Fx.com%2Fa%C3%A4&type=video\"").unwrap();
        assert_eq!(u, "https://x.com/aä");
        assert!(!a);
        assert!(parse_nj_link("njvideo://download?url=file%3A%2F%2Fc%3A%2Fx").is_none());
        assert!(parse_nj_link("https://youtube.com").is_none());
        assert_eq!(percent_decode("%E2%9C%93%"), "✓%");
    }

    fn job(audio: bool, format: &str, quality: &str) -> Job {
        Job { id: "t".into(), url: std::env::var("NJ_TEST_URL").unwrap_or("https://example.com/v.mp4".into()),
            audio, quality: quality.into(), format: format.into(), subs: false, playlist: false, thumb: false,
            dir: std::env::var("NJ_TEST_DIR").unwrap_or(std::env::temp_dir().join("تنزيلات NJ").to_string_lossy().into()) }
    }

    #[test]
    fn tiktok_clean() {
        let mut j = job(false, "mp4", "720");
        j.url = "https://www.tiktok.com/@nj/video/1".into();
        assert!(build_args(&j, Path::new("C:/bin")).iter().any(|x| x.starts_with("b[format_note!*=watermark]")));
        assert!(!build_args(&job(false, "mp4", "720"), Path::new("C:/bin")).iter().any(|x| x.contains("watermark")));
    }

    #[test]
    fn args_contain_formats() {
        let a = build_args(&job(false, "mp4", "720"), Path::new("C:/bin"));
        assert!(a.iter().any(|x| x.contains("vcodec^=avc1") && x.contains("height<=720")));
        let a = build_args(&job(true, "m4a", "0"), Path::new("C:/bin"));
        assert!(a.windows(2).any(|w| w[0] == "--audio-format" && w[1] == "m4a"));
    }

    /// Echter Download mit yt-dlp/ffmpeg (läuft im Windows-Workflow): NJ_YTDLP, NJ_TOOLS, NJ_TEST_URL
    #[test]
    #[ignore]
    fn smoke_download() {
        let ytdlp = PathBuf::from(std::env::var("NJ_YTDLP").expect("NJ_YTDLP"));
        let tools = PathBuf::from(std::env::var("NJ_TOOLS").expect("NJ_TOOLS"));
        for (audio, fmt, q) in [(false, "mp4", "720"), (false, "mkv", "best"), (true, "mp3", "0"), (true, "m4a", "0")] {
            let j = job(audio, fmt, q);
            std::fs::create_dir_all(&j.dir).unwrap();
            let path = std::env::var_os("PATH").unwrap_or_default();
            let mut paths = vec![tools.clone()];
            paths.extend(std::env::split_paths(&path));
            let out = Command::new(&ytdlp)
                .args(build_args(&j, &tools))
                .env("PATH", std::env::join_paths(paths).unwrap())
                .env("PYTHONUTF8", "1")
                .output()
                .unwrap();
            let so = String::from_utf8_lossy(&out.stdout);
            println!("--- {fmt}/{q}\n{so}\n{}", String::from_utf8_lossy(&out.stderr));
            assert!(out.status.success(), "Download {fmt} fehlgeschlagen");
            let file = so.lines().find_map(|l| l.strip_prefix("NJF|")).expect("keine Datei gemeldet");
            assert!(Path::new(file.trim()).exists(), "Datei fehlt: {file}");
        }
    }

    #[test]
    fn tool_args_build() {
        let o = ToolOpts { start: 1.0, end: 4.0, noise: true, level: true, speech: false, ..Default::default() };
        assert!(tool_args("split", "in.mp4", "o %02d.mp4", &ToolOpts { seg: 30.0, ..Default::default() }).unwrap()[0].iter().any(|x| x == "segment"));
        assert_eq!(tool_args("speed", "in.mp4", "o.mp4", &ToolOpts { speed: 2.0, ..Default::default() }).unwrap().len(), 2);
        assert_eq!(tool_args("sticker", "in.mp4", "o.webp", &o).unwrap().len(), 4);
        let e = tool_args("enhance", "in.mp4", "o.mp4", &o).unwrap();
        assert!(e[0].iter().any(|x| x.contains("afftdn") && x.contains("loudnorm")));
        assert!(tool_args("enhance", "in.mp4", "o.mp4", &ToolOpts::default()).is_err());
    }

    /// Alle Werkzeuge mit dem echten FFmpeg (läuft im Windows-Workflow): NJ_TOOLS
    #[test]
    #[ignore]
    fn tools_run() {
        let tools = PathBuf::from(std::env::var("NJ_TOOLS").expect("NJ_TOOLS"));
        let ffmpeg = tools.join(bin_name("ffmpeg"));
        let dir = std::env::temp_dir().join("NJ أدوات");
        std::fs::create_dir_all(&dir).unwrap();
        let input = dir.join("اختبار.mp4");
        let st = Command::new(&ffmpeg)
            .args(["-y", "-f", "lavfi", "-i", "testsrc2=size=1280x720:rate=30", "-f", "lavfi", "-i", "sine=f=440:sample_rate=44100",
                "-t", "8", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac"])
            .arg(&input)
            .status()
            .unwrap();
        assert!(st.success());
        let inp = input.to_string_lossy().to_string();
        let o = ToolOpts { start: 1.0, end: 5.0, noise: true, level: true, speech: true, seg: 3.0, speed: 1.5, ..Default::default() };
        for (kind, ext) in [("clip", "mp4"), ("audio", "mp3"), ("gif", "gif"), ("sticker", "webp"), ("enhance", "mp4"), ("voice", "ogg"), ("cover", "jpg"), ("speed", "mp4")] {
            let out = dir.join(format!("out-{kind}.{ext}"));
            let mut done = false;
            for args in tool_args(kind, &inp, &out.to_string_lossy(), &o).unwrap() {
                let r = Command::new(&ffmpeg).args(&args).output().unwrap();
                assert!(r.status.success(), "{kind}: {}", String::from_utf8_lossy(&r.stderr));
                let size = std::fs::metadata(&out).map(|m| m.len()).unwrap_or(0);
                println!("{kind}: {size} Bytes");
                if kind != "sticker" || size <= 490_000 {
                    done = size > 0;
                    break;
                }
            }
            assert!(done, "{kind} ohne Ergebnis");
        }
    }
}
