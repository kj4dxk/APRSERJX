"""Launch the installed desktop app against a local tile server and inspect the X11 framebuffer."""
import http.server
import os
from pathlib import Path
import subprocess
import tempfile
import threading
import time
from io import BytesIO
from PIL import Image, ImageGrab, ImageChops

color = (65, 166, 107)
buf = BytesIO()
Image.new("RGB", (256, 256), color).save(buf, format="PNG")
tile = buf.getvalue()

class Tiles(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200)
        self.send_header("Content-Type", "image/png")
        self.end_headers()
        self.wfile.write(tile)

def check_renderer(basic, legacy_wayland=False):
  with tempfile.TemporaryDirectory() as tmp, http.server.ThreadingHTTPServer(("127.0.0.1", 0), Tiles) as server:
    threading.Thread(target=server.serve_forever, daemon=True).start()
    text = Path("settings.example.toml").read_text()
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if line.startswith("tile_url ="):
            lines[i] = 'tile_url = "http://127.0.0.1:%d/{z}/{x}/{y}.png"' % server.server_port
        elif line.startswith("snapshot_renderer =") and legacy_wayland:
            lines[i] = "snapshot_renderer = false"
        elif line.startswith("basic_renderer ="):
            lines[i] = "basic_renderer = " + str(basic).lower()
    Path(tmp, "settings.toml").write_text("\n".join(lines)+"\n")
    # A jpackage parent sets this private marker. It must not suppress the
    # child launcher's config when an older version restarts into an update.
    session={"XDG_SESSION_TYPE":"wayland"} if legacy_wayland else {}
    child=subprocess.Popen([os.environ.get("APRSERJX_TEST_LAUNCHER","/opt/aprserjx/bin/aprserjx"),"--demo"],env={**os.environ,**session,"APRSERJX_HOME":tmp,"_JPACKAGE_LAUNCHER":"1"})
    try:
        for _ in range(60):
            time.sleep(1)
            assert child.poll() is None, child.returncode
            frame = ImageGrab.grab().convert("RGB")
            pixels = sum(1 for p in frame.resize((256,192), Image.Resampling.NEAREST).getdata() if p == color)
            if pixels > 500:
                # Tiles must never paint into the title/menu/ribbon region.
                header = frame.crop((0, 0, frame.width, 100))
                assert color not in header.getdata(), "Map tiles escaped into the application header"
                print("Installed", "Basic" if basic else "Full", "map displayed clipped tiles (legacy Wayland preference: %s):" % legacy_wayland, pixels, "sample pixels")
                if not basic:
                    # Let the first image settle, then verify unchanged symbols do not
                    # flicker when the clock and status recompositions continue.
                    time.sleep(3)
                    frame=ImageGrab.grab().convert("RGB")
                    mask=Image.eval(ImageChops.difference(frame,Image.new("RGB",frame.size,color)).convert("L"),lambda p:255 if p==0 else 0)
                    bounds=mask.getbbox()
                    assert bounds, "No settled tile surface"
                    cx=(bounds[0]+bounds[2])//2;cy=(bounds[1]+bounds[3])//2
                    region=(cx-50,cy-50,cx+50,cy+50)
                    reference=frame.crop(region)
                    assert sum(p!=color for p in reference.getdata())>15, "Station fixture is missing from map center"
                    for _ in range(8):
                        time.sleep(1)
                        current=ImageGrab.grab().convert("RGB").crop(region)
                        assert ImageChops.difference(reference,current).getbbox() is None, "Station sprites changed without a packet or camera update"
                    print("Full-map station sprites remained stable across clock/status updates",flush=True)
                break
        else:
            raise RuntimeError("No tile pixels in installed application window")
    finally:
        child.terminate()
        child.wait(timeout=15)
        server.shutdown()

for basic in (True, False):
    check_renderer(basic)

# Exercise compatibility selection with a legacy native-rendering preference.
# This is an environment-policy fixture under Xvfb, not a Wayland compositor test.
check_renderer(False, legacy_wayland=True)
