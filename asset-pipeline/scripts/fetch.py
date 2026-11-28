import argparse
import html
import json
import re
import shutil
import sys
import time
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.request import Request, urlopen

from common import CONFIG, ROOT, read_json, relative, sha256, source_models, write_json

SOURCE = ROOT / 'source'
ARCHIVES = SOURCE / 'archives'
CONFIGURATION = read_json(CONFIG)
USER_AGENT = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)'
MONSTERS = ('Bat', 'Dragon', 'Skeleton', 'Slime')
QUAT_FILES = ['License.txt', 'Preview.jpg'] + [
    f'{directory}/{model}.{extension}'
    for directory, extension in [('Blend', 'blend'), ('FBX', 'fbx'), ('OBJ', 'obj'), ('OBJ', 'mtl')]
    for model in MONSTERS
]


def request(url, referer=None):
    headers = {'User-Agent': USER_AGENT, 'Cache-Control': 'no-cache'}
    if referer:
        headers['Referer'] = referer
    return urlopen(Request(url, headers=headers), timeout=45)


def page(url, referer=None):
    with request(url, referer) as response:
        return response.read().decode('utf-8')


def download(url, path, referer=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    pending = path.with_suffix(path.suffix + '.part')
    for attempt in range(3):
        try:
            with request(url, referer) as response, pending.open('wb') as stream:
                if 'text/html' in response.headers.get('Content-Type', ''):
                    raise ValueError('Expected a download, received HTML')
                shutil.copyfileobj(response, stream)
            if not pending.stat().st_size:
                raise ValueError('Empty download')
            if path.suffix == '.zip' and not zipfile.is_zipfile(pending):
                raise ValueError('Invalid ZIP response')
            pending.replace(path)
            print(f'Downloaded {relative(path)}', flush=True)
            return
        except (OSError, ValueError) as error:
            if attempt == 2:
                raise RuntimeError(f'{url}: {error}') from error
            time.sleep(attempt + 1)


def local_zip(pattern):
    for folder in (ARCHIVES, ROOT.parent, Path.home() / 'Downloads'):
        for path in sorted(folder.glob('*.zip')):
            if re.search(pattern, re.sub(r'[^a-z0-9]+', ' ', path.stem.lower())) and zipfile.is_zipfile(path):
                return path
    return None


def copy_original(stream, target):
    if target.exists():
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    temporary = target.with_suffix(target.suffix + '.part')
    with temporary.open('wb') as output:
        shutil.copyfileobj(stream, output)
    temporary.replace(target)


def extract(archive, target, top_level=None):
    with zipfile.ZipFile(archive) as zipped:
        for member in zipped.infolist():
            parts = member.filename.replace('\\', '/').strip('/').split('/')
            if member.is_dir() or '__MACOSX' in parts:
                continue
            if any(p in {'', '.', '..'} or ':' in p for p in parts):
                raise ValueError(f'Unsafe ZIP path: {member.filename}')
            if top_level and parts[0] == top_level:
                parts = parts[1:]
            if target.joinpath(*parts).exists():
                continue
            with zipped.open(member) as stream:
                copy_original(stream, target.joinpath(*parts))


def fetch_kenney():
    name = 'kenney'
    source = SOURCE / name
    url = CONFIGURATION[name]['source_url']
    archive = local_zip(r'tower defense kit')
    if not (source / 'License.txt').exists() or len(source_models(name)) < 160:
        if not archive:
            match = re.search(r"""data-download-id=['"]([^'"]+)""", page(url))
            if not match:
                raise ValueError(f'Could not discover the Kenney download token at {url}')
            endpoint = f'https://kenney.nl/download-link/{match[1]}'
            signed = json.loads(page(endpoint, url))['url']
            archive = ARCHIVES / 'kenney_tower_defense_kit.zip'
            download(signed, archive, url)
        extract(archive, source)
    if not (source / 'License.txt').is_file() or len(source_models(name)) < 160:
        raise FileNotFoundError(f'Kenney kit or original license missing under {source}')
    return {'source_url': url, 'archive': archive.name if archive else None,
            'archive_sha256': sha256(archive) if archive else None}


def drive_rows(url):
    pattern = r'<tr data-selectable data-id="([^"]+)"[^>]*>(?:(?!</tr>).)*?<div class="JxSEve" aria-label="([^"]+)"'
    rows = re.findall(pattern, page(url), re.DOTALL)
    return {
        html.unescape(label).split(' Shared folder')[0] if label.endswith(' Shared folder')
        else html.unescape(label).rsplit(' ', 2)[0]: file_id
        for file_id, label in rows
    }


def fetch_quaternius():
    name = 'quaternius'
    source = SOURCE / name
    url = CONFIGURATION[name]['source_url']
    archive = local_zip(r'animated monsters?')
    if archive and not all((source / file).exists() for file in QUAT_FILES):
        with zipfile.ZipFile(archive) as zipped:
            roots = {p.split('/')[0] for p in zipped.namelist() if '/' in p and not p.startswith('__MACOSX/')}
        strip = next(iter(roots)) if len(roots) == 1 and not roots.intersection({'Blend', 'FBX', 'OBJ'}) else None
        extract(archive, source, strip)
    missing = [file for file in QUAT_FILES if not (source / file).is_file()]
    if missing:
        match = re.search(r'https://drive\.google\.com/drive/folders/([\w-]+)', page(url))
        if not match:
            raise ValueError(f'Could not discover the official Quaternius Drive folder at {url}')
        folder = 'https://drive.google.com/drive/folders/' + match[1]
        ids = drive_rows(folder)
        for directory in {'Blend', 'FBX', 'OBJ'} & {file.split('/')[0] for file in missing}:
            r = drive_rows(f'https://drive.google.com/drive/folders/{ids[directory]}')
            ids.update({f'{directory}/{file}': file_id for file, file_id in r.items()})
        def get_file(file):
            endpoint = f'https://drive.usercontent.google.com/download?id={ids[file]}&export=download&confirm=t'
            download(endpoint, source / file, folder)
        with ThreadPoolExecutor(max_workers=4) as pool:
            list(pool.map(get_file, missing))
    if not all((source / file).is_file() for file in QUAT_FILES):
        raise FileNotFoundError(f'Incomplete Quaternius folder at {source}')
    return {'source_url': url, 'archive': archive.name if archive else None,
            'delivery': 'Official Google Drive folder, preserving original files and layout'}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--offline', action='store_true')
    args = parser.parse_args()
    records = {}
    provenance = ROOT / 'manifests' / 'sources.json'
    previous = read_json(provenance) if provenance.exists() else {}
    for name, fetch in [('kenney', fetch_kenney), ('quaternius', fetch_quaternius)]:
        try:
            if args.offline:
                source = SOURCE / name
                models = source_models(name)
                if not models or not (source / 'License.txt').is_file():
                    raise FileNotFoundError(f'No complete local source and license under {source}')
                records[name] = {key: value for key, value in previous.get(name, {}).items() if key != 'error'}
                records[name].setdefault('source_url', CONFIGURATION[name]['source_url'])
                records[name].setdefault('delivery', 'Existing local source')
            else:
                records[name] = fetch()
            print(f'{name}: local sources ready', flush=True)
        except (OSError, ValueError, RuntimeError, KeyError, zipfile.BadZipFile) as error:
            print(f'{name} source acquisition: {error}', file=sys.stderr)
            records[name] = {'source_url': CONFIGURATION[name]['source_url'], 'error': str(error)}
        license_path = SOURCE / name / 'License.txt'
        if license_path.is_file():
            with license_path.open('rb') as stream:
                copy_original(stream, ROOT / 'licenses' / f'{name}_license.txt')
            records[name]['license_sha256'] = sha256(license_path)
    write_json(provenance, records)
    return int(any('error' in record for record in records.values()))


if __name__ == '__main__':
    sys.exit(main())
