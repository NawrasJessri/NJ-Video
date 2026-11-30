// Verbindung zum Handy (NJ Video für Android) im eigenen WLAN:
// kleiner HTTP-Server (Empfangen/Anbieten von Dateien) + UDP-Suche per 4-stelligem Code.
use serde::Serialize;
use std::collections::hash_map::RandomState;
use std::hash::{BuildHasher, Hasher};
use std::io::Read;
use std::net::UdpSocket;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};

pub const HTTP_PORT: u16 = 47800;
pub const UDP_PORT: u16 = 47801;

#[derive(Clone, Serialize)]
pub struct Offered {
    pub id: String,
    pub name: String,
    pub size: u64,
    #[serde(skip)]
    pub path: PathBuf,
}

pub struct Phone {
    pub started: AtomicBool,
    pub token: String,
    pub code: String,
    pub port: Mutex<u16>,
    pub offered: Arc<Mutex<Vec<Offered>>>,
}

fn rnd() -> u64 {
    let mut h = RandomState::new().build_hasher();
    h.write_u128(std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_nanos()).unwrap_or(0));
    h.finish()
}

impl Phone {
    /// Token und Code bleiben gespeichert, damit die Kopplung dauerhaft gilt.
    pub fn load(data_dir: &Path) -> Phone {
        let f = data_dir.join("phone.json");
        let saved: Option<serde_json::Value> = std::fs::read_to_string(&f).ok().and_then(|s| serde_json::from_str(&s).ok());
        let (token, code) = match saved {
            Some(v) if v["token"].is_string() && v["code"].is_string() => (v["token"].as_str().unwrap().to_string(), v["code"].as_str().unwrap().to_string()),
            _ => {
                let t = format!("{:016x}{:016x}", rnd(), rnd());
                let c = format!("{:04}", rnd() % 10000);
                let _ = std::fs::write(&f, serde_json::json!({ "token": t, "code": c }).to_string());
                (t, c)
            }
        };
        Phone { started: AtomicBool::new(false), token, code, port: Mutex::new(HTTP_PORT), offered: Arc::new(Mutex::new(Vec::new())) }
    }
}

pub fn local_ip() -> Option<String> {
    let s = UdpSocket::bind("0.0.0.0:0").ok()?;
    s.connect("8.8.8.8:80").ok()?;
    let ip = s.local_addr().ok()?.ip();
    if ip.is_unspecified() { None } else { Some(ip.to_string()) }
}

pub fn pc_name() -> String {
    std::env::var("COMPUTERNAME").ok().filter(|s| !s.is_empty()).unwrap_or_else(|| "PC".into())
}

fn url_decode(s: &str) -> String {
    let b = s.as_bytes();
    let mut out = Vec::with_capacity(b.len());
    let mut i = 0;
    while i < b.len() {
        match b[i] {
            b'+' => out.push(b' '),
            b'%' if i + 2 < b.len() => {
                if let Ok(v) = u8::from_str_radix(&s[i + 1..i + 3], 16) {
                    out.push(v);
                    i += 2;
                } else {
                    out.push(b'%');
                }
            }
            c => out.push(c),
        }
        i += 1;
    }
    String::from_utf8_lossy(&out).to_string()
}

fn query(url: &str, key: &str) -> Option<String> {
    url.split_once('?')?.1.split('&').find_map(|kv| {
        let (k, v) = kv.split_once('=').unwrap_or((kv, ""));
        (k == key).then(|| url_decode(v))
    })
}

pub fn url_encode(s: &str) -> String {
    s.bytes()
        .map(|c| if c.is_ascii_alphanumeric() || b"-_.~".contains(&c) { (c as char).to_string() } else { format!("%{c:02X}") })
        .collect()
}

pub fn safe_name(n: &str) -> String {
    let base = n.rsplit(|c| c == '/' || c == '\\').next().unwrap_or("").to_string();
    let c: String = base.chars().map(|c| if "\\/:*?\"<>|".contains(c) || c.is_control() { '_' } else { c }).take(150).collect();
    if c.trim().is_empty() || c == "." || c == ".." { "datei".into() } else { c }
}

pub fn unique(dir: &Path, name: &str) -> PathBuf {
    let p = dir.join(name);
    if !p.exists() {
        return p;
    }
    let stem = Path::new(name).file_stem().map(|s| s.to_string_lossy().to_string()).unwrap_or_default();
    let ext = Path::new(name).extension().map(|s| format!(".{}", s.to_string_lossy())).unwrap_or_default();
    (2..).map(|i| dir.join(format!("{stem} ({i}){ext}"))).find(|p| !p.exists()).unwrap()
}

pub fn pair_url(ip: &str, port: u16, token: &str, code: &str) -> String {
    format!("http://{ip}:{port}/?k={token}&c={code}")
}

pub fn app_link(ip: &str, port: u16, token: &str, code: &str) -> String {
    format!("njvideo://pair?h={ip}&p={port}&k={token}&c={code}&n={}", url_encode(&pc_name()))
}

pub fn qr_svg(text: &str) -> String {
    qrcode::QrCode::new(text.as_bytes())
        .map(|c| c.render::<qrcode::render::svg::Color>().min_dimensions(220, 220).quiet_zone(true).build())
        .unwrap_or_default()
}

#[derive(Serialize, Clone, Debug)]
pub struct RecvEvent {
    pub name: String,
    pub path: String,
    pub size: u64,
}

/// Startet HTTP-Server und UDP-Suche (einmalig).
pub type OnRecv = Arc<dyn Fn(RecvEvent) + Send + Sync>;

pub fn start(on_recv: OnRecv, phone: &Phone, recv_dir: PathBuf) -> Result<u16, String> {
    if phone.started.swap(true, Ordering::SeqCst) {
        return Ok(*phone.port.lock().unwrap());
    }
    let mut server = None;
    let mut port = HTTP_PORT;
    for p in HTTP_PORT..HTTP_PORT + 10 {
        if let Ok(s) = tiny_http::Server::http(("0.0.0.0", p)) {
            server = Some(s);
            port = p;
            break;
        }
    }
    let server = match server {
        Some(s) => Arc::new(s),
        None => {
            phone.started.store(false, Ordering::SeqCst);
            return Err("port".into());
        }
    };
    *phone.port.lock().unwrap() = port;
    let token = phone.token.clone();
    let code = phone.code.clone();
    let offered = phone.offered.clone();

    // UDP: „NJVIDEO?1234“ → „NJVIDEO!{…}“
    {
        let token = token.clone();
        let code = code.clone();
        std::thread::spawn(move || {
            let Ok(sock) = UdpSocket::bind(("0.0.0.0", UDP_PORT)) else { return };
            let mut buf = [0u8; 256];
            loop {
                let Ok((n, from)) = sock.recv_from(&mut buf) else { continue };
                let msg = String::from_utf8_lossy(&buf[..n]);
                if msg.trim() == format!("NJVIDEO?{code}") {
                    let reply = format!("NJVIDEO!{}", serde_json::json!({ "port": port, "token": token, "name": pc_name(), "code": code }));
                    let _ = sock.send_to(reply.as_bytes(), from);
                }
            }
        });
    }

    let _ = std::fs::create_dir_all(&recv_dir);
    for _ in 0..4 {
        let server = server.clone();
        let token = token.clone();
        let code = code.clone();
        let offered = offered.clone();
        let recv_dir = recv_dir.clone();
        let on_recv = on_recv.clone();
        std::thread::spawn(move || {
            for rq in server.incoming_requests() {
                handle(rq, &on_recv, &token, &code, port, &offered, &recv_dir);
            }
        });
    }
    Ok(port)
}

fn json_resp(v: serde_json::Value) -> tiny_http::Response<std::io::Cursor<Vec<u8>>> {
    tiny_http::Response::from_string(v.to_string())
        .with_header(tiny_http::Header::from_bytes(&b"Content-Type"[..], &b"application/json; charset=utf-8"[..]).unwrap())
}

fn handle(mut rq: tiny_http::Request, on_recv: &OnRecv, token: &str, code: &str, port: u16, offered: &Arc<Mutex<Vec<Offered>>>, recv_dir: &Path) {
    let url = rq.url().to_string();
    let path = url.split('?').next().unwrap_or("/").to_string();
    let header_token = rq.headers().iter().find(|h| h.field.equiv("X-NJ-Token")).map(|h| h.value.as_str().to_string());
    let authed = header_token.as_deref() == Some(token) || query(&url, "k").as_deref() == Some(token);
    if !authed {
        let _ = rq.respond(tiny_http::Response::from_string("NJ Video").with_status_code(403));
        return;
    }
    match (rq.method().as_str(), path.as_str()) {
        ("GET", "/") => {
            let host = rq.headers().iter().find(|h| h.field.equiv("Host")).map(|h| h.value.as_str().to_string()).unwrap_or_default();
            let ip = host.split(':').next().unwrap_or("").to_string();
            let html = PAGE
                .replace("{{APP}}", &app_link(&ip, port, token, code))
                .replace("{{TOKEN}}", token)
                .replace("{{NAME}}", &pc_name());
            let _ = rq.respond(
                tiny_http::Response::from_string(html)
                    .with_header(tiny_http::Header::from_bytes(&b"Content-Type"[..], &b"text/html; charset=utf-8"[..]).unwrap()),
            );
        }
        ("GET", "/api/info") => {
            let _ = rq.respond(json_resp(serde_json::json!({ "name": pc_name(), "version": env!("CARGO_PKG_VERSION") })));
        }
        ("GET", "/api/files") => {
            let list = offered.lock().unwrap().clone();
            let _ = rq.respond(json_resp(serde_json::to_value(list).unwrap_or_default()));
        }
        ("GET", p) if p.starts_with("/api/file/") => {
            let id = &p["/api/file/".len()..];
            let f = offered.lock().unwrap().iter().find(|o| o.id == id).cloned();
            match f.and_then(|o| std::fs::File::open(&o.path).ok().map(|f| (o, f))) {
                Some((o, file)) => {
                    let disp = format!("attachment; filename*=UTF-8''{}", url_encode(&o.name));
                    let _ = rq.respond(
                        tiny_http::Response::from_file(file)
                            .with_header(tiny_http::Header::from_bytes(&b"Content-Type"[..], &b"application/octet-stream"[..]).unwrap())
                            .with_header(tiny_http::Header::from_bytes(&b"Content-Disposition"[..], disp.as_bytes()).unwrap()),
                    );
                }
                None => {
                    let _ = rq.respond(tiny_http::Response::from_string("not found").with_status_code(404));
                }
            }
        }
        ("POST", "/api/upload") => {
            let name = safe_name(&query(&url, "name").unwrap_or_else(|| "datei".into()));
            let out = unique(recv_dir, &name);
            let tmp = out.with_extension("nj-part");
            let ok = (|| -> std::io::Result<u64> {
                let mut f = std::fs::File::create(&tmp)?;
                let n = std::io::copy(&mut rq.as_reader().take(16 * 1024 * 1024 * 1024), &mut f)?;
                drop(f);
                std::fs::rename(&tmp, &out)?;
                Ok(n)
            })();
            match ok {
                Ok(n) => {
                    on_recv(RecvEvent { name: name.clone(), path: out.to_string_lossy().to_string(), size: n });
                    let _ = rq.respond(json_resp(serde_json::json!({ "ok": true })));
                }
                Err(e) => {
                    let _ = std::fs::remove_file(&tmp);
                    let _ = rq.respond(tiny_http::Response::from_string(e.to_string()).with_status_code(500));
                }
            }
        }
        _ => {
            let _ = rq.respond(tiny_http::Response::from_string("not found").with_status_code(404));
        }
    }
}

/// Seite für den Handy-Browser (nach dem Scannen des QR-Codes): App öffnen oder direkt im Browser senden/laden.
const PAGE: &str = r##"<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>NJ Video</title><style>
body{margin:0;font-family:system-ui,"Segoe UI",Tahoma,sans-serif;background:linear-gradient(155deg,#dbe9ff,#f7e7d2 55%,#cfeee9);min-height:100vh;color:#12223b}
.w{max-width:520px;margin:0 auto;padding:22px 16px}.c{background:rgba(255,255,255,.7);border:1px solid #fff;border-radius:24px;padding:18px;margin-bottom:14px;box-shadow:0 10px 30px rgba(15,42,74,.12)}
h1{font-size:24px;margin:0 0 4px}p{margin:6px 0;color:#4f5d75;font-weight:600}
.b{display:block;text-align:center;text-decoration:none;color:#fff;font-weight:800;font-size:17px;padding:14px;border-radius:18px;background:linear-gradient(150deg,#2f6fe0,#0F2A4A);margin-top:10px;border:0;width:100%}
.g{background:linear-gradient(150deg,#f1be52,#c9781a)}.f{display:flex;justify-content:space-between;gap:10px;padding:10px 0;border-bottom:1px solid #0001;font-weight:700}
.f a{color:#2f6fe0}#st{font-weight:800;color:#128a86}</style></head><body><div class="w">
<div class="c"><h1>NJ Video ↔ {{NAME}}</h1><p id="t1"></p><a class="b g" href="{{APP}}" id="t2"></a></div>
<div class="c"><b id="t3"></b><input type="file" id="fi" multiple style="margin:10px 0;width:100%"><button class="b" id="up"></button><p id="st"></p></div>
<div class="c"><b id="t4"></b><div id="fl"></div></div></div><script>
const ar=navigator.language.startsWith('ar'),de=navigator.language.startsWith('de');if(ar)document.dir='rtl';
const T=ar?['اضغط الزر لربط تطبيق NJ Video بهذا الكمبيوتر.','افتح في تطبيق NJ Video','أو أرسل ملفات من المتصفح:','إرسال','ملفات من الكمبيوتر','تم ✔','لا توجد ملفات']:de?['Tippe auf die Schaltfläche, um NJ Video mit diesem PC zu verbinden.','In NJ Video öffnen','Oder Dateien direkt im Browser senden:','Senden','Dateien vom PC','Fertig ✔','Keine Dateien']:['Tap the button to connect the NJ Video app with this PC.','Open in NJ Video','Or send files from the browser:','Send','Files from the PC','Done ✔','No files'];
t1.textContent=T[0];t2.textContent=T[1];t3.textContent=T[2];up.textContent=T[3];t4.textContent=T[4];
const k='{{TOKEN}}';
up.onclick=async()=>{for(const f of fi.files){st.textContent=f.name+' …';await fetch('/api/upload?k='+k+'&name='+encodeURIComponent(f.name),{method:'POST',body:f});}st.textContent=T[5];};
fetch('/api/files?k='+k).then(r=>r.json()).then(l=>{fl.innerHTML=l.length?'':'<p>'+T[6]+'</p>';for(const f of l){const d=document.createElement('div');d.className='f';const s=document.createElement('span');s.textContent=f.name;const a=document.createElement('a');a.href='/api/file/'+f.id+'?k='+k;a.textContent='⬇';d.append(s,a);fl.append(d);}});
</script></body></html>"##;

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn helpers() {
        assert_eq!(query("/api/upload?name=a%20b.mp4&k=x", "name").as_deref(), Some("a b.mp4"));
        assert_eq!(safe_name("..\\..\\evil.exe"), "evil.exe");
        assert_eq!(safe_name("../x"), "x");
        assert!(qr_svg("njvideo://pair?h=1").contains("<svg"));
        assert_eq!(url_encode("ä b"), "%C3%A4%20b");
    }

    /// Ende-zu-Ende: Server starten, Datei senden, Liste/Download, UDP-Suche, Zugriff ohne Token.
    #[test]
    fn server_roundtrip() {
        let dir = std::env::temp_dir().join(format!("nj-phone-{}", rnd()));
        std::fs::create_dir_all(&dir).unwrap();
        let ph = Phone::load(&dir);
        let got = Arc::new(Mutex::new(Vec::<RecvEvent>::new()));
        let g2 = got.clone();
        let port = start(Arc::new(move |e| g2.lock().unwrap().push(e)), &ph, dir.join("Vom Handy")).unwrap();
        let base = format!("http://127.0.0.1:{port}");
        // ohne Token verboten
        assert!(ureq::get(&format!("{base}/api/info")).call().is_err());
        let info: serde_json::Value = ureq::get(&format!("{base}/api/info")).set("X-NJ-Token", &ph.token).call().unwrap().into_string().map(|t| serde_json::from_str(&t).unwrap()).unwrap();
        assert!(info["name"].is_string());
        // Upload mit arabischem Namen
        let body = vec![7u8; 300_000];
        ureq::post(&format!("{base}/api/upload?name={}", url_encode("رحلة العائلة.mp4")))
            .set("X-NJ-Token", &ph.token).send_bytes(&body).unwrap();
        let ev = got.lock().unwrap()[0].clone();
        assert_eq!(ev.name, "رحلة العائلة.mp4");
        assert_eq!(std::fs::metadata(&ev.path).unwrap().len(), 300_000);
        // Angebotene Datei laden
        let f = dir.join("offer.bin");
        std::fs::write(&f, b"hello").unwrap();
        ph.offered.lock().unwrap().push(Offered { id: "0".into(), name: "offer.bin".into(), size: 5, path: f });
        let list: serde_json::Value = ureq::get(&format!("{base}/api/files?k={}", ph.token)).call().unwrap().into_string().map(|t| serde_json::from_str(&t).unwrap()).unwrap();
        assert_eq!(list[0]["name"], "offer.bin");
        let mut data = String::new();
        ureq::get(&format!("{base}/api/file/0")).set("X-NJ-Token", &ph.token).call().unwrap().into_reader().read_to_string(&mut data).unwrap();
        assert_eq!(data, "hello");
        // Seite für den Browser
        let page = ureq::get(&format!("{base}/?k={}", ph.token)).call().unwrap().into_string().unwrap();
        assert!(page.contains("njvideo://pair"));
        // UDP-Suche per Code
        let s = UdpSocket::bind("127.0.0.1:0").unwrap();
        s.set_read_timeout(Some(std::time::Duration::from_secs(3))).unwrap();
        s.send_to(format!("NJVIDEO?{}", ph.code).as_bytes(), ("127.0.0.1", UDP_PORT)).unwrap();
        let mut buf = [0u8; 512];
        let (n, _) = s.recv_from(&mut buf).unwrap();
        let reply = String::from_utf8_lossy(&buf[..n]).to_string();
        assert!(reply.starts_with("NJVIDEO!") && reply.contains(&ph.token));
        // falscher Code → keine Antwort
        s.send_to(b"NJVIDEO?0000x", ("127.0.0.1", UDP_PORT)).unwrap();
        assert!(s.recv_from(&mut buf).is_err());
    }
}
