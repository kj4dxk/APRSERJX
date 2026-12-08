"""Verify installed Basic/Full tracking maps follow two delayed loopback positions."""
import http.server, socketserver, threading, tempfile, subprocess, os, math, json, time
from pathlib import Path
from io import BytesIO
from PIL import Image

buf=BytesIO();Image.new('RGB',(256,256),(65,166,107)).save(buf,format='PNG');tile=buf.getvalue()
points=[(47.61,-122.33),(40.71,-74.0)]
def xy(lat,lon,z):
 n=2**z
 return int((lon+180)/360*n),int((1-math.asinh(math.tan(math.radians(lat)))/math.pi)/2*n)
def packet(lat,lon):
 def coordinate(value,longitude):
  degree=int(abs(value));minute=(abs(value)-degree)*60
  return f'{degree:0{3 if longitude else 2}d}{minute:05.2f}'+(('W' if value<0 else 'E') if longitude else ('S' if value<0 else 'N'))
 return ('N1CALL-7>APRS,TCPIP*:!'+coordinate(lat,False)+'/'+coordinate(lon,True)+'>Local follow fixture\r\n').encode()

def check(basic):
 reached=[threading.Event(),threading.Event()];done=threading.Event()
 class Tiles(http.server.BaseHTTPRequestHandler):
  def do_GET(self):
   if self.path.startswith('/tracking/'):
    try:
     z,x,y=self.path.split('/')[2:5];z,x,y=int(z),int(x),int(y.split('.')[0])
     for i,(lat,lon) in enumerate(points):
      tx,ty=xy(lat,lon,z)
      if z>=10 and abs(tx-x)<=1 and abs(ty-y)<=1:
       if not reached[i].is_set():print('Tracking tiles reached fixture position',i+1,flush=True)
       reached[i].set()
    except (ValueError,IndexError):pass
   self.send_response(200);self.send_header('Content-Type','image/png');self.end_headers();self.wfile.write(tile)
  def log_message(self,*args):pass
 class Feed(socketserver.StreamRequestHandler):
  def handle(self):
   try:
    self.wfile.write(b'# Local receive-only follow fixture\r\n');self.wfile.flush();self.rfile.readline()
    self.wfile.write(b'# logresp N1ABC-13 unverified, server LOCAL-FIXTURE\r\n');self.wfile.flush()
    # The tracking window starts with no station position; both updates arrive later.
    time.sleep(2);self.wfile.write(packet(*points[0]));self.wfile.flush();print('Sent delayed first position',flush=True)
    if reached[0].wait(100):
     time.sleep(1);self.wfile.write(packet(*points[1]));self.wfile.flush();print('Sent moving second position',flush=True)
    done.wait(130)
   except OSError:pass
 class Server(socketserver.ThreadingTCPServer):daemon_threads=True;allow_reuse_address=True
 with tempfile.TemporaryDirectory() as tmp,http.server.ThreadingHTTPServer(('127.0.0.1',0),Tiles) as maps,Server(('127.0.0.1',0),Feed) as feed:
  for server in (maps,feed):threading.Thread(target=server.serve_forever,daemon=True).start()
  url=f'http://127.0.0.1:{maps.server_port}'
  view='N1CALL-7|map.tile_url='+url+'/tracking/{z}/{x}/{y}.png'
  Path(tmp,'settings.toml').write_text(f'''[aprs]
callsign="N1ABC-13"
passcode="-1"
server="127.0.0.1"
port={feed.server_address[1]}
connect_on_startup=true
[beacon]
enabled=false
[map]
latitude=49.2
longitude=-122.9
initial_zoom=12.0
basic_renderer={str(basic).lower()}
snapshot_renderer=true
tile_url="{url}/base/{{z}}/{{x}}/{{y}}.png"
[display]
tracking_calls=["N1CALL-7"]
chat_visible=false
[logging]
full_feed_mode="off"
[multitrack]
views={json.dumps([view])}
''')
  with Path(tmp,'application.log').open('w+') as log:
   app=subprocess.Popen([os.environ.get('APRSERJX_TEST_LAUNCHER','/opt/aprserjx/bin/aprserjx')],env={**os.environ,'APRSERJX_HOME':tmp},stdout=log,stderr=log)
   try:
    deadline=time.monotonic()+120
    while not all(e.is_set() for e in reached) and time.monotonic()<deadline:
     if app.poll() is not None:raise AssertionError('Application exited before following the fixture')
     time.sleep(.25)
    assert all(e.is_set() for e in reached),f'Tracking did not follow delayed/moving positions: {[e.is_set() for e in reached]}'
    print('Installed', 'Basic' if basic else 'Full', 'tracking map followed delayed Seattle and New York positions',flush=True)
   except BaseException:
    log.flush();log.seek(0);print(log.read()[-5000:]);raise
   finally:
    done.set();app.terminate();app.wait(timeout=15);feed.shutdown();maps.shutdown()
for mode in (True,False):check(mode)
