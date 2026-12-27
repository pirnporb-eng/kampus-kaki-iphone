import http.server,sys
class H(http.server.SimpleHTTPRequestHandler):
    extensions_map={**http.server.SimpleHTTPRequestHandler.extensions_map,'.wasm':'application/wasm','.js':'text/javascript'}
    def do_POST(s):
        b=s.rfile.read(int(s.headers['content-length'])); print(sys.argv[2],b.decode()[:600],flush=True); s.send_response(204); s.end_headers()
    def log_message(s,f,*a): pass
http.server.ThreadingHTTPServer(('127.0.0.1',int(sys.argv[2])),lambda *a:H(*a,directory=sys.argv[1])).serve_forever()
