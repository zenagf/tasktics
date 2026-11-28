import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LICENSE = 'CC0-1.0'
CONFIG = ROOT / 'config/pipeline.json'


def relative(path):
    return path.relative_to(ROOT).as_posix()


def snake(value):
    value = re.sub(r'([a-z0-9])([A-Z])', r'\1_\2', value)
    return re.sub(r'[^a-z0-9]+', '_', value.lower()).strip('_')


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


def write_json(path, contents):
    path.parent.mkdir(parents=True, exist_ok=True)
    pending = path.with_suffix(path.suffix + '.part')
    pending.write_text(json.dumps(contents, indent=2) + '\n', encoding='utf-8')
    pending.replace(path)


def sha256(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def classify(asset):
    name = asset.removeprefix('snow_')
    if name.startswith('tile'):
        routes = ('bump', 'corner', 'crossing', 'end', 'river', 'spawn', 'split', 'straight', 'transition', 'wide')
        # The inward and outward corners are cliff edges rather than road tiles.
        if name.startswith(('tile_corner_inner', 'tile_corner_outer')):
            return 'terrain', 'terrain_edge'
        if any(name.startswith(f'tile_{route}') for route in routes):
            return 'paths', 'waterway' if name.startswith('tile_river') else 'route_tile'
        return 'terrain', 'terrain_tile'
    if name.startswith('weapon_ammo_'):
        return 'projectiles', 'ammunition'
    if name.startswith(('bomb_', 'mine_')):
        return 'traps', 'trap'
    if name.startswith('tower_'):
        if '_build_' in name:
            return 'towers', 'built_tower'
        if name.endswith('_base') or '_bottom_' in name:
            return 'towers', 'tower_base'
        return 'towers', 'tower_component'
    if name.startswith('weapon_'):
        role = 'multi_target_candidate' if name in ('weapon_catapult', 'weapon_cannon') else 'single_target_candidate'
        return 'towers', role
    if name.startswith('enemy_'):
        if '_beam' in name:
            return 'projectiles', 'beam_effect'
        return 'environment', 'ufo_component' if name.endswith('_weapon') else 'ufo'
    if name.startswith('wood_structure'):
        return 'environment', 'wooden_structure'
    if name.startswith('detail_'):
        return 'environment', name.removeprefix('detail_').removesuffix('_large')
    if name.startswith('spawn_'):
        return 'environment', 'spawn_marker'
    return 'environment', 'selection_marker' if name.startswith('selection_') else 'prop'


def source_models(pack):
    base = ROOT / 'source' / pack
    extensions = {'.blend', '.glb', '.fbx', '.obj'}
    by_id = {}
    for path in sorted(base.rglob('*')):
        if path.is_file() and path.suffix.lower() in extensions:
            by_id.setdefault(snake(path.stem), []).append(path)
    return by_id
