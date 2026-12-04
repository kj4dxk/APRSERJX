#!/usr/bin/env python3
"""Download an exact release filename, verify GitHub's digest, then install it."""
import argparse, hashlib, json, pathlib, platform, shutil, subprocess, tempfile, urllib.request

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--download-only',action='store_true')
    parser.add_argument('--directory',type=pathlib.Path,default=pathlib.Path.cwd())
    args=parser.parse_args()
    if platform.machine().lower() not in ('x86_64','amd64'):
        raise SystemExit('This release requires an x86-64 computer.')
    rpm=bool(shutil.which('zypper') or shutil.which('dnf')) and not shutil.which('apt-get')
    suffix='.rpm' if rpm else '.deb'
    with urllib.request.urlopen('https://api.github.com/repos/kj4dxk/APRSERJX/releases/latest',timeout=30) as response:
        release=json.load(response)
    assets=[a for a in release['assets'] if a['name'].endswith(suffix)]
    if len(assets)!=1: raise SystemExit('No unique package for this computer in the latest release.')
    asset=assets[0];name=asset['name'];url=asset['browser_download_url']
    if pathlib.Path(name).name!=name or not url.startswith('https://github.com/kj4dxk/APRSERJX/releases/download/'):
        raise SystemExit('Unexpected release asset.')
    args.directory.mkdir(parents=True,exist_ok=True)
    target=(args.directory/name).resolve()
    digest=hashlib.sha256()
    with tempfile.TemporaryDirectory(dir=args.directory) as tmp:
        downloaded=pathlib.Path(tmp)/name
        with urllib.request.urlopen(url,timeout=120) as response, downloaded.open('wb') as output:
            while True:
                chunk=response.read(1024*1024)
                if not chunk: break
                digest.update(chunk);output.write(chunk)
        if asset.get('digest')!='sha256:'+digest.hexdigest():
            raise SystemExit('Checksum mismatch; package was not installed.')
        downloaded.replace(target)
    print('Verified:',target,flush=True)
    if args.download_only:return
    if rpm:
        command=['zypper','--non-interactive','--no-gpg-checks','install',str(target),'cpio'] if shutil.which('zypper') else ['dnf','install',str(target),'cpio']
    else: command=['apt-get','install',str(target)]
    subprocess.run((['sudo'] if shutil.which('sudo') else [])+command,check=True)
    print('Start APRSERJX from your applications menu or /opt/aprserjx/bin/aprserjx')

if __name__=='__main__':main()
