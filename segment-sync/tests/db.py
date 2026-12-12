"""Start the official RTDB emulator on 127.0.0.1:19000 before running this test."""
import json,base64,time,urllib.request,urllib.error,pathlib
base='http://127.0.0.1:19000/'
def req(path,uid=None,data=None,admin=False,match=None):
    url=base+path+'.json?ns=demo-nesquik'
    headers={'X-Firebase-ETag':'true'} if data is None else {}
    if admin:headers['Authorization']='Bearer owner'
    if match:headers['If-Match']=match
    if uid:
        enc=lambda v:base64.urlsafe_b64encode(json.dumps(v).encode()).decode().strip('=')
        url+='&auth='+enc({'alg':'none','typ':'JWT'})+'.'+enc({'sub':uid,'user_id':uid,'iat':int(time.time()),'exp':int(time.time())+3600,'aud':'demo-nesquik','iss':'https://securetoken.google.com/demo-nesquik','firebase':{'sign_in_provider':'password'}})+'.'
    try:
        r=urllib.request.urlopen(urllib.request.Request(url,headers=headers,data=None if data is None else json.dumps(data).encode(),method='GET' if data is None else 'PUT'))
        return r.status,r.read(),r.headers.get('ETag')
    except urllib.error.HTTPError as ex:return ex.code,ex.read(),None
rules=json.loads((pathlib.Path(__file__).parent.parent/'database.rules.json').read_text().replace('REMPLACER_PAR_UID','alice'))
r=req('.settings/rules',data=rules,admin=True)
assert r[0]==200,r
p='segments/alice'
for uri,who in [(p,None),(p,'bob'),('segments/bob','bob'),('segments','alice')]:
    assert req(uri,who)[0] in (401,403)
r=req(p,'alice')
assert r[0]==200 and r[2],r
doc={'revision':'a'*36,'videos':{'a1234567890':'00:12-00:27'}}
assert req(p,'bob',doc)[0] in (401,403)
v=req(p,'alice',doc,match=r[2])
assert v[0]==200,v
doc['revision']='b'*36
assert req(p,'alice',doc,match=r[2])[0]==412
doc['videos']['bad']='x'
assert req(p,'alice',doc)[0] in (401,403)
print('RTDB permissions, validation and If-Match OK')
import os,subprocess
if 'SYNC_CP' in os.environ:
    enc=lambda v:base64.urlsafe_b64encode(json.dumps(v).encode()).decode().strip('=')
    token=enc({'alg':'none','typ':'JWT'})+'.'+enc({'sub':'alice','user_id':'alice','iat':int(time.time()),'exp':int(time.time())+3600,'aud':'demo-nesquik','iss':'https://securetoken.google.com/demo-nesquik','firebase':{'sign_in_provider':'password'}})+'.'
    subprocess.run(['java','-cp',os.environ['SYNC_CP'],'fr.nesquik.sync.SyncTest'],input=token.encode(),check=True)
