"""
Ferit'in Flask modelini taklit eden geliştirme sunucusu (mock server).
Sadece Python standart kütüphanesini kullanır, ek kurulum gerekmez.

Çalıştır:   python3 mock_flask.py
Adresler (Ferit'in Flask'ıyla birebir aynı):
  GET  /api/status          -> 4 kameranın durumu
  GET  /api/camera/<id>     -> tek kamera
  GET  /api/snapshot/<id>   -> o anki kare (JPEG)
  GET  /video_feed/<id>     -> canlı yayın (MJPEG, multipart/x-mixed-replace, 10 kare/sn)
Kontrol (sadece mock'ta var):
  POST /mock/fire/<id>      -> kamerada alev + duman başlat
  POST /mock/smoke/<id>     -> kamerada sadece duman başlat
  POST /mock/clear/<id>     -> kamerayı normale döndür

Kareler: tools/mock_frames/cam<id>/*.jpg (extract_mock_frames.swift üretir, repoya girmez).
Klasör yoksa her kamera aşağıdaki küçük sabit resmi gösterir.
"""

import base64
import json
import random
import re
import threading
import time
from datetime import datetime
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = 5050  # macOS 5000 portunu AirPlay için kullandığından 5050

CAMERAS = {
    1: "North Pine Forest",
    2: "West Mountain Valley",
    3: "East Misty Ridge",
    4: "South Watchtower",
}
WINDOW_SIZE = 12

# Küçük bir örnek görüntü (160x90 JPEG), dosya gerektirmesin diye koda gömülü
SNAPSHOT_JPEG = base64.b64decode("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")

STREAM_FPS = 10
FRAMES_DIR = Path(__file__).parent / "mock_frames"


def log(message):
    """Saatli log (milisaniyeyle): açılış/kapanış sırasını görebilmek için."""
    print(f"{datetime.now().strftime('%H:%M:%S.%f')[:-3]} {message}", flush=True)


def load_frames(cam_id):
    """Kameranın karelerini belleğe yükler (kamera başına ~7 MB); yoksa sabit resim."""
    files = sorted((FRAMES_DIR / f"cam{cam_id}").glob("*.jpg"))
    return [f.read_bytes() for f in files] or [SNAPSHOT_JPEG]


FRAMES = {cam_id: load_frames(cam_id) for cam_id in CAMERAS}


def current_frame(cam_id):
    """O anki kare: saate göre seçilir, böylece yayın ve snapshot aynı kareyi gösterir ve video döngüye girer."""
    frames = FRAMES[cam_id]
    return frames[int(time.time() * STREAM_FPS) % len(frames)]


lock = threading.Lock()
# Açık yayın sayısı (proxy'nin bağlantıları kapatıp kapatmadığını görmek için loglanır)
active_streams = 0
# Her kamera için alarm durumu: None (normal), "fire" veya "smoke"
alarms = {cam_id: None for cam_id in CAMERAS}


def camera_state(cam_id):
    """Ferit'in get_state_dict() çıktısıyla aynı alanları üretir."""
    with lock:
        alarm = alarms[cam_id]
    now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")  # Ferit gibi: saat dilimi yok
    base = {
        "cam_id": cam_id,
        "name": CAMERAS[cam_id],
        "snapshot_url": f"/api/snapshot/{cam_id}",
        "stream_url": f"/video_feed/{cam_id}",
        "updated_at": now,
        "window_size": WINDOW_SIZE,
    }
    if alarm is None:
        return base | {
            "alarm": False, "status": "NORMAL", "confidence": 0,
            "fire_detected": False, "smoke_detected": False,
            "persistence_hits": 0, "growth_ratio": 1.0, "time_to_detection_sec": None,
        }
    return base | {
        "alarm": True,
        "status": "ALARM: WILDFIRE CONFIRMED",
        "confidence": round(random.uniform(0.45, 0.95), 2),
        "fire_detected": alarm == "fire",
        "smoke_detected": True,
        "persistence_hits": random.randint(5, WINDOW_SIZE),
        "growth_ratio": round(random.uniform(1.5, 12.0), 2),
        "time_to_detection_sec": round(random.uniform(2.0, 6.0), 2),
    }


class Handler(BaseHTTPRequestHandler):

    def do_GET(self):
        if self.path == "/api/status":
            cams = [camera_state(c) for c in CAMERAS]
            self.send_json(200, {
                "timestamp": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
                "any_alarm": any(c["alarm"] for c in cams),
                "alarm_cameras": [c["cam_id"] for c in cams if c["alarm"]],
                "cameras": cams,
            })
            return
        m = re.fullmatch(r"/api/camera/(\d+)", self.path)
        if m and int(m.group(1)) in CAMERAS:
            self.send_json(200, camera_state(int(m.group(1))))
            return
        m = re.fullmatch(r"/api/snapshot/(\d+)", self.path)
        if m and int(m.group(1)) in CAMERAS:
            self.send_response(200)
            self.send_header("Content-Type", "image/jpeg")
            frame = current_frame(int(m.group(1)))
            self.send_header("Content-Length", str(len(frame)))
            self.end_headers()
            self.wfile.write(frame)
            return
        m = re.fullmatch(r"/video_feed/(\d+)", self.path)
        if m and int(m.group(1)) in CAMERAS:
            self.stream(int(m.group(1)))
            return
        self.send_json(404, {"error": "Not found"})

    def do_POST(self):
        m = re.fullmatch(r"/mock/(fire|smoke|clear)/(\d+)", self.path)
        if not m or int(m.group(2)) not in CAMERAS:
            self.send_json(404, {"error": "Use /mock/fire|smoke|clear/<1-4>"})
            return
        action, cam_id = m.group(1), int(m.group(2))
        with lock:
            alarms[cam_id] = None if action == "clear" else action
        log(f"[MOCK] Camera {cam_id} -> {action.upper()}")
        self.send_json(200, camera_state(cam_id))

    def stream(self, cam_id):
        """Flask'taki yaygın MJPEG kalıbının aynısı: parçalarda Content-Length YOK,
        bağlantı istemci kapatana kadar açık kalır."""
        global active_streams
        self.send_response(200)
        self.send_header("Content-Type", "multipart/x-mixed-replace; boundary=frame")
        self.send_header("Cache-Control", "no-cache")
        self.end_headers()
        with lock:
            active_streams += 1
            log(f"[MOCK] Stream camera {cam_id} opened (active: {active_streams})")
        try:
            while True:
                frame = current_frame(cam_id)
                self.wfile.write(b"--frame\r\nContent-Type: image/jpeg\r\n\r\n" + frame + b"\r\n")
                self.wfile.flush()
                time.sleep(1 / STREAM_FPS)
        except (BrokenPipeError, ConnectionResetError):
            pass  # İstemci bağlantıyı kapattı: normal bitiş
        finally:
            with lock:
                active_streams -= 1
                log(f"[MOCK] Stream camera {cam_id} closed (active: {active_streams})")

    def send_json(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, fmt, *args):
        pass  # Saniyede bir gelen istekler terminali doldurmasın


if __name__ == "__main__":
    loaded = ", ".join(f"cam{c}: {len(FRAMES[c])}" for c in CAMERAS)
    print(f"Mock Flask running on http://localhost:{PORT} (frames {loaded})", flush=True)
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
