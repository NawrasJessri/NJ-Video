// NJ Video für Windows – Hintergrundlogik: startet yt-dlp (mit ffmpeg) und meldet den Fortschritt an die Oberfläche.
#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;
use std::process::{Child, Command, Stdio};
use std::sync::{Arc, Mutex};
use tauri::{AppHandle, Emitter, Manager, State};

#[cfg(windows)]
use std::os::windows::process::CommandExt;

const CREATE_NO_WINDOW: u32 = 0x0800_0000;
const SUB_LANGS: &str = "ar,de,en,ar-orig,de-orig,en-orig";

#[derive(Default)]
struct Jobs(Arc<Mutex<HashMap<String, Child>>>);

#[derive(Deserialize)]
struct Job {
    id: String,
    url: String,
    audio: bool,
    quality: String,
    subs: bool,
    playlist: bool,
    dir: String,
}

#[derive(Serialize, Clone)]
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

impl Event {
    fn new(id: &str, kind: &str) -> Self {
        Event {
            id: id.into(),
            kind: kind.into(),
            title: None,
            percent: None,
            speed: None,
            eta: None,
            path: None,
            ok: None,
            canceled: None,
            error: None,
        }
    }
}

fn command(program: &PathBuf) -> Command {
    let mut c = Command::new(program);
    c.env("PYTHONUTF8", "1").env("PYTHONIOENCODING", "utf-8");
    #[cfg(windows)]
    c.creation_flags(CREATE_NO_WINDOW);
    c
}

fn bin_name(name: &str) -> String {
    if cfg!(windows) {
        format!("{name}.exe")
    } else {
        name.to_string()
    }
}

/// yt-dlp liegt in einem beschreibbaren Ordner (für „yt-dlp -U“), ffmpeg bleibt im Programmordner.
fn ytdlp_path(app: &AppHandle) -> Result<PathBuf, String> {
    let data = app.path().app_local_data_dir().map_err(|e| e.to_string())?.join("bin");
    std::fs::create_dir_all(&data).map_err(|e| e.to_string())?;
    let target = data.join(bin_name("yt-dlp"));
    if !target.exists() {
        let bundled = ffmpeg_dir(app)?.join(bin_name("yt-dlp"));
        std::fs::copy(&bundled, &target).map_err(|e| format!("yt-dlp fehlt: {e}"))?;
    }
    Ok(target)
}

fn ffmpeg_dir(app: &AppHandle) -> Result<PathBuf, String> {
    Ok(app.path().resource_dir().map_err(|e| e.to_string())?.join("bin"))
}

fn ytdlp_version(app: &AppHandle) -> String {
    ytdlp_path(app)
        .ok()
        .and_then(|p| command(&p).arg("--version").output().ok())
        .map(|o| String::from_utf8_lossy(&o.stdout).trim().to_string())
        .unwrap_or_default()
}

#[tauri::command]
fn nj_init(app: AppHandle) -> Result<serde_json::Value, String> {
    let base = app
        .path()
        .download_dir()
        .map_err(|e| e.to_string())?
        .join("NJ Video");
    let video = base.join("Video");
    let audio = base.join("Audio");
    let _ = std::fs::create_dir_all(&video);
    let _ = std::fs::create_dir_all(&audio);
    Ok(serde_json::json!({
        "videoDir": video.to_string_lossy(),
        "audioDir": audio.to_string_lossy(),
        "ytdlp": ytdlp_version(&app),
        "version": app.package_info().version.to_string(),
    }))
}

fn build_args(job: &Job, ffmpeg: &PathBuf) -> Vec<String> {
    let mut a: Vec<String> = vec![
        "--newline".into(),
        "--no-colors".into(),
        "--no-simulate".into(),
        "--ffmpeg-location".into(),
        ffmpeg.to_string_lossy().into(),
        "-P".into(),
        job.dir.clone(),
        "--progress-template".into(),
        "download:NJP|%(progress._percent_str)s|%(progress._speed_str)s|%(progress._eta_str)s".into(),
        "--print".into(),
        "before_dl:NJT|%(title)s".into(),
        "--print".into(),
        "after_move:NJF|%(filepath)s".into(),
        "--embed-metadata".into(),
    ];
    if job.playlist {
        a.extend(["--yes-playlist".into(), "-o".into(),
            "%(playlist_title).80B/%(playlist_index)03d - %(title).120B.%(ext)s".into()]);
    } else {
        a.extend(["--no-playlist".into(), "-o".into(), "%(title).150B.%(ext)s".into()]);
    }
    if job.audio {
        a.extend([
            "-x".into(), "--audio-format".into(), "mp3".into(), "--audio-quality".into(), "0".into(),
            "--embed-thumbnail".into(),
        ]);
    } else {
        let h = job.quality.parse::<u32>().unwrap_or(720);
        a.extend([
            "-f".into(), "bv*+ba/b".into(),
            "-S".into(), format!("res:{h},vcodec:h264,acodec:aac,ext:mp4:m4a"),
            "--merge-output-format".into(), "mp4".into(),
        ]);
        if job.subs {
            a.extend([
                "--write-subs".into(), "--write-auto-subs".into(),
                "--sub-langs".into(), SUB_LANGS.into(), "--embed-subs".into(),
            ]);
        }
    }
    a.push("--".into());
    a.push(job.url.clone());
    a
}

fn clean(s: &str) -> Option<String> {
    let t = s.trim();
    if t.is_empty() || t == "NA" || t == "Unknown" {
        None
    } else {
        Some(t.to_string())
    }
}

#[tauri::command]
fn nj_start(app: AppHandle, jobs: State<Jobs>, job: Job) -> Result<(), String> {
    let ytdlp = ytdlp_path(&app)?;
    let ffmpeg = ffmpeg_dir(&app)?;
    let _ = std::fs::create_dir_all(&job.dir);
    let mut child = command(&ytdlp)
        .args(build_args(&job, &ffmpeg))
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .stdin(Stdio::null())
        .spawn()
        .map_err(|e| format!("Start fehlgeschlagen: {e}"))?;
    let stdout = child.stdout.take();
    let stderr = child.stderr.take();
    let id = job.id.clone();
    jobs.0.lock().unwrap().insert(id.clone(), child);

    // Fehlermeldungen sammeln
    let err_buf = Arc::new(Mutex::new(String::new()));
    if let Some(err) = stderr {
        let buf = err_buf.clone();
        std::thread::spawn(move || {
            for line in BufReader::new(err).lines().map_while(Result::ok) {
                if line.contains("ERROR") {
                    *buf.lock().unwrap() = line;
                }
            }
        });
    }

    let map = jobs.0.clone();
    std::thread::spawn(move || {
        if let Some(out) = stdout {
            for line in BufReader::new(out).lines().map_while(Result::ok) {
                if let Some(rest) = line.strip_prefix("NJP|") {
                    let p: Vec<&str> = rest.split('|').collect();
                    let mut e = Event::new(&id, "progress");
                    e.percent = p.first().and_then(|v| v.trim().trim_end_matches('%').trim().parse::<f64>().ok());
                    e.speed = p.get(1).and_then(|v| clean(v));
                    e.eta = p.get(2).and_then(|v| clean(v));
                    if e.percent.is_some() {
                        let _ = app.emit("nj-event", e);
                    }
                } else if let Some(title) = line.strip_prefix("NJT|") {
                    let mut e = Event::new(&id, "title");
                    e.title = Some(title.trim().to_string());
                    let _ = app.emit("nj-event", e);
                } else if let Some(path) = line.strip_prefix("NJF|") {
                    let mut e = Event::new(&id, "file");
                    e.path = Some(path.trim().to_string());
                    let _ = app.emit("nj-event", e);
                }
            }
        }
        // Ende: Prozess wurde abgebrochen, wenn er nicht mehr in der Liste steht
        let child = map.lock().unwrap().remove(&id);
        let mut e = Event::new(&id, "done");
        match child {
            None => {
                e.ok = Some(false);
                e.canceled = Some(true);
            }
            Some(mut c) => {
                let ok = c.wait().map(|s| s.success()).unwrap_or(false);
                e.ok = Some(ok);
                if !ok {
                    e.error = Some(err_buf.lock().unwrap().clone());
                }
            }
        }
        let _ = app.emit("nj-event", e);
    });
    Ok(())
}

/// Bricht einen Download ab (inklusive Unterprozesse wie ffmpeg). Fortsetzen = erneut starten.
#[tauri::command]
fn nj_cancel(jobs: State<Jobs>, id: String) -> Result<(), String> {
    if let Some(mut child) = jobs.0.lock().unwrap().remove(&id) {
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
    Ok(())
}

#[tauri::command]
fn nj_update_ytdlp(app: AppHandle) -> Result<String, String> {
    let p = ytdlp_path(&app)?;
    let out = command(&p).arg("-U").output().map_err(|e| e.to_string())?;
    if !out.status.success() {
        return Err(String::from_utf8_lossy(&out.stderr).to_string());
    }
    Ok(ytdlp_version(&app))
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

fn main() {
    tauri::Builder::default()
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_clipboard_manager::init())
        .plugin(tauri_plugin_dialog::init())
        .manage(Jobs::default())
        .invoke_handler(tauri::generate_handler![
            nj_init,
            nj_start,
            nj_cancel,
            nj_update_ytdlp,
            nj_file_info,
            nj_delete_file
        ])
        .run(tauri::generate_context!())
        .expect("NJ Video konnte nicht gestartet werden");
}
