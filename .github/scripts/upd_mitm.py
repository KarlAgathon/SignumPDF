from mitmproxy import http
import os,re
F=os.path.join(os.path.dirname(os.path.abspath(__file__)),'upd-stable.json'); A='/tmp/new.apk'
def request(f):
    p=f.request.path.split('?')[0]
    if p.endswith('/stable.json'): f.response=http.Response.make(200,open(F,'rb').read(),{'content-type':'text/plain'})
    elif p.endswith('-STABLE.apk'):
        n=os.path.getsize(A); r=re.match(r'bytes=(\d+)-(\d*)',f.request.headers.get('range','')); a=int(r.group(1)) if r else 0; z=int(r.group(2)) if r and r.group(2) else n-1
        with open(A,'rb') as h: h.seek(a); b=h.read(z-a+1)
        k={'content-type':'application/vnd.android.package-archive','accept-ranges':'bytes','etag':'"t"'}
        if r: k['content-range']=f'bytes {a}-{z}/{n}'
        f.response=http.Response.make(206 if r else 200,b,k)
def response(f): print('MITM',f.request.method,f.request.pretty_host,f.request.path[:60],'range',f.request.headers.get('range'),f.response.status_code,f.response.headers.get('content-length'),flush=True)
