import http.server,sys
class H(http.server.SimpleHTTPRequestHandler):
    extensions_map={**http.server.SimpleHTTPRequestHandler.extensions_map,'.wasm':'application/wasm','.js':'text/javascript'}
    def do_POST(s):
        b=s.rfile.read(int(s.headers['content-length'])); print('LOG',b.decode(),flush=True); s.send_response(204); s.end_headers()
    def log_message(s,f,*a): print(f%a,flush=True)
http.server.ThreadingHTTPServer(('127.0.0.1',8123),lambda *a:H(*a,directory='site/public')).serve_forever()
