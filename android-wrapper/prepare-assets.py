from pathlib import Path
import shutil
import urllib.request

root = Path(__file__).resolve().parent.parent
dest = root / 'android-wrapper/app/src/main/assets'
dest.mkdir(parents=True, exist_ok=True)
for name in ('index.html','icon.svg','manifest.webmanifest'):
    shutil.copyfile(root/name,dest/name)

vendors = {
    'vendor/pdf-lib/pdf-lib.min.js': 'https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js',
    'vendor/ghostscript/gs.mjs': 'https://cdn.jsdelivr.net/npm/@jspawn/ghostscript-wasm@0.0.2/gs.mjs',
    'vendor/ghostscript/gs.js': 'https://cdn.jsdelivr.net/npm/@jspawn/ghostscript-wasm@0.0.2/gs.js',
    'vendor/ghostscript/gs.wasm': 'https://cdn.jsdelivr.net/npm/@jspawn/ghostscript-wasm@0.0.2/gs.wasm',
}
for relative,url in vendors.items():
    target = dest / relative
    target.parent.mkdir(parents=True,exist_ok=True)
    with urllib.request.urlopen(url, timeout=120) as source, target.open('wb') as output:
        shutil.copyfileobj(source, output)
    if target.stat().st_size == 0:
        raise RuntimeError('Empty library: ' + relative)

page = dest / 'index.html'
s = page.read_text(encoding='utf-8')
s = s.replace('https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js', './vendor/pdf-lib/pdf-lib.min.js')
s = s.replace("import('https://cdn.jsdelivr.net/npm/@jspawn/ghostscript-wasm@0.0.2/gs.mjs')", "import('./vendor/ghostscript/gs.mjs')")
s = s.replace("'https://cdn.jsdelivr.net/npm/@jspawn/ghostscript-wasm@0.0.2/'+f", "'./vendor/ghostscript/'+f")
s = s.replace("if('serviceWorker'in navigator&&location.protocol.startsWith('http'))", "if(false&&'serviceWorker'in navigator&&location.protocol.startsWith('http'))")
before = "function link(blob,name,box){let u=URL.createObjectURL(blob);urls.push(u);let a=document.createElement('a');a.href=u;a.download=name;a.textContent='Save '+name;box.appendChild(a)}"
after = """function link(blob,name,box){let u=URL.createObjectURL(blob);urls.push(u);let a=document.createElement('a');a.href=u;a.download=name;a.textContent='Save '+name;if(window.LocalPdfNative){a.href='#';a.onclick=async e=>{e.preventDefault();if(a.dataset.busy)return;a.dataset.busy='1';try{LocalPdfNative.begin(name,blob.type||'application/pdf');for(let i=0;i<blob.size;i+=196608){const bytes=new Uint8Array(await blob.slice(i,i+196608).arrayBuffer());let bin='';for(let j=0;j<bytes.length;j++)bin+=String.fromCharCode(bytes[j]);LocalPdfNative.append(btoa(bin))}LocalPdfNative.finish()}catch(err){status('Save failed: '+err.message)}finally{delete a.dataset.busy}}}box.appendChild(a)}"""
assert before in s, 'Cannot find original save method'
assert "import('./vendor/ghostscript/gs.mjs')" in s, 'Ghostscript import not rewritten'
assert "'./vendor/ghostscript/'+f" in s, 'WASM path not rewritten'
s = s.replace(before,after)
page.write_text(s, encoding='utf-8')
