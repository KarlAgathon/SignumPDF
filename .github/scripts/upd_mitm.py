from mitmproxy import http
import os
F=os.path.join(os.path.dirname(os.path.abspath(__file__)),'upd-stable.json')
def request(f):
    if f.request.path.split('?')[0].endswith('/stable.json'):
        f.response=http.Response.make(200,open(F,'rb').read(),{'content-type':'text/plain'})
def responseheaders(f): f.response.stream=True
def response(f): print('MITM',f.request.method,f.request.pretty_host,f.request.path[:60],'range',f.request.headers.get('range'),f.response.status_code,f.response.headers.get('content-length'),flush=True)
