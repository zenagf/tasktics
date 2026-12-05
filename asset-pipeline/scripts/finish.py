import argparse
import hashlib
import math
import sys
from collections import Counter, defaultdict
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

from common import CONFIG, ROOT, read_json, relative, sha256, write_json

MANIFESTS = ROOT / 'manifests'
PREVIEWS = ROOT / 'output/previews'
PAGE_CAP = 36
PAPER = '#e6ebe4'
INK = '#17251e'
LABEL = '#48594f'
CONFIGURATION = read_json(CONFIG)


def font(size, title=False):
    file = Path('C:/Windows/Fonts') / ('segoeuib.ttf' if title else 'segoeui.ttf')
    return ImageFont.truetype(str(file), size) if file.exists() else ImageFont.load_default(size=size)


def validated_image(file, size):
    with Image.open(ROOT / file) as png:
        png.verify()
    with Image.open(ROOT / file) as png:
        png.load()
        if png.format != 'PNG' or png.mode != 'RGBA' or png.size != size:
            raise ValueError(f'Expected {size} RGBA PNG: {file}')
        image = png.copy()
    alpha = image.getchannel('A')
    box = alpha.getbbox()
    if not box or alpha.getextrema()[0] != 0 or min(box[0], box[1], size[0] - box[2], size[1] - box[3]) < 1:
        raise ValueError(f'Blank, opaque or clipped: {file} {box}')
    return image


def save_png(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    pending = path.with_suffix('.part.png')
    image.save(pending, optimize=False)
    pending.replace(path)


def sprite_sheet(item, frames):
    layout = item['sprite_sheet']
    width, height, columns = item['width'], item['height'], layout['columns']
    atlas = Image.new('RGBA', (layout['width'], layout['height']))
    for index, frame in enumerate(frames):
        atlas.paste(frame, ((index % columns) * width, (index // columns) * height))
    path = ROOT / item['output_file']
    if path.exists():
        try:
            previous = validated_image(item['output_file'], atlas.size)
            if previous.tobytes() == atlas.tobytes():
                return
        except (OSError, ValueError, SyntaxError):
            pass
    save_png(atlas, path)
    if validated_image(item['output_file'], atlas.size).tobytes() != atlas.tobytes():
        raise ValueError(f'Atlas differs from source frames: {item["output_file"]}')


def gif_preview(item, frames):
    path = PREVIEWS / item['asset_id'] / f'{item["animation_name"]}_{item["facing_direction"]}.gif'
    path.parent.mkdir(parents=True, exist_ok=True)
    signature = hashlib.sha256()
    signature.update(str((item['duration_ms'], item['loop'])).encode())
    for frame in frames:
        signature.update(frame.tobytes())
    receipt = MANIFESTS / 'cache/previews' / f'{path.parent.name}_{path.stem}.json'
    key = signature.hexdigest()
    if path.exists() and receipt.exists() and read_json(receipt) == {'key': key, 'sha256': sha256(path)}:
        return relative(path)
    anchor = (item['anchor_x_px'], item['anchor_y_px'])
    clip = [max(0, item['alpha_bbox_px'][0] - 12), max(0, item['alpha_bbox_px'][1] - 12),
            min(item['width'], item['alpha_bbox_px'][2] + 12), min(item['height'], item['alpha_bbox_px'][3] + 12)]
    clip[0] = max(0, min(clip[0], anchor[0] - 25))
    clip[1] = max(0, min(clip[1], anchor[1] - 12))
    clip[2] = min(item['width'], max(clip[2], anchor[0] + 25))
    clip[3] = min(item['height'], max(clip[3], anchor[1] + 12))
    pictures = []
    for frame in frames:
        picture = Image.new('RGBA', frame.size, PAPER)
        draw = ImageDraw.Draw(picture)
        x, y = anchor
        draw.line((x - 13, y, x + 13, y), fill='#a8b9aa')
        draw.line((x, y - 8, x, y + 8), fill='#a8b9aa')
        picture.alpha_composite(frame)
        pictures.append(picture.crop(clip).convert('RGB'))
    interval = item['frame_duration_ms']
    durations = [10 * (round((i + 1) * interval / 10) - round(i * interval / 10)) for i in range(len(frames))]
    pending = path.with_suffix('.part.gif')
    options = {'loop': 0} if item['loop'] else {}
    pictures[0].save(pending, save_all=True, append_images=pictures[1:], duration=durations,
                     disposal=2, optimize=False, **options)
    with Image.open(pending) as result:
        decoded_duration = 0
        for i in range(result.n_frames):
            result.seek(i)
            result.load()
            decoded_duration += result.info.get('duration', 0)
        if abs(decoded_duration - item['duration_ms']) > 5.1:
            raise ValueError(f'Incorrect GIF timing: {path}')
    pending.replace(path)
    write_json(receipt, {'key': key, 'sha256': sha256(path)})
    return relative(path)


def motion_check(item, frames):
    alpha = [f.getchannel('A').point(lambda p: 255 if p >= 128 else 0) for f in frames]
    def change(a, b):
        return ImageChops.difference(a, b).histogram()[255] / max(1, ImageChops.lighter(a, b).histogram()[255])
    changes = [change(a, b) for a, b in zip(alpha, alpha[1:])]
    seam = change(alpha[-1], alpha[0]) if item['loop'] else None
    if not any(changes) and all(f.tobytes() == frames[0].tobytes() for f in frames[1:]):
        raise ValueError(f'Animation has a single pose: {item["output_file"]}')
    if item['loop'] and (item['source_sample_frames'][-1] >= item['source_sample_frames'][0] +
                        item['duration_ms'] * item['source_fps'] / 1000):
        raise ValueError(f'Loop samples its duplicated source endpoint: {item["output_file"]}')
    return {'largest_adjacent_silhouette_delta': round(max(changes), 4),
            'loop_seam_silhouette_delta': round(seam, 4) if seam is not None else None}


def catalog_page(items, heading, subheading, path, columns=6, natural_scale=False):
    cell_w, cell_h = (222, 224) if natural_scale else (206, 174)
    inset = 30
    header = 101
    image = Image.new('RGBA', (inset * 2 + columns * cell_w, header + math.ceil(len(items) / columns) * cell_h + inset), PAPER)
    draw = ImageDraw.Draw(image)
    draw.text((inset, 18), heading, fill=INK, font=font(30, True))
    draw.text((inset, 58), subheading, fill=LABEL, font=font(15))
    draw.line((inset, 84, image.width - inset, 84), fill='#86988a')
    for i, (name, detail, file) in enumerate(items):
        x, y = (i % columns) * cell_w + inset, (i // columns) * cell_h + header
        with Image.open(ROOT / file) as source:
            sprite = source.convert('RGBA')
        sprite = sprite.crop(sprite.getbbox())
        if not natural_scale:
            sprite.thumbnail((cell_w - 28, cell_h - 49), Image.Resampling.LANCZOS)
        image.alpha_composite(sprite, (x + (cell_w - sprite.width) // 2, y + (cell_h - 43 - sprite.height) // 2))
        draw.text((x + 4, y + cell_h - 41), name, fill=INK, font=font(14, True))
        draw.text((x + 4, y + cell_h - 22), detail, fill=LABEL, font=font(12))
    save_png(image.convert('RGB'), path)
    return relative(path)


def terrain_probe(assets, stage):
    static = {(a['asset_id'], a['facing_direction']): a for a in assets if not a['animation_name']}
    grass = static.get(('tile', None))
    straight = static.get(('tile_straight', 'south')) or static.get(('tile_straight', None))
    if not grass or not straight:
        return None
    raw_cell = straight['pixels_per_world_unit']
    dy = raw_cell * math.sin(math.radians(CONFIGURATION['camera_elevation_deg']))
    place = [(column, row, straight if column == 1 else grass) for row in range(3) for column in range(3)]
    board = Image.new('RGBA', (round(3 * raw_cell + 80), round(3 * dy + 151)), PAPER)
    for column, row, sprite in place:
        dest = (round(40 + (column + 0.5) * raw_cell - sprite['anchor_x_px']),
                round(103 + (row + 0.5) * dy - sprite['anchor_y_px']))
        board.alpha_composite(validated_image(sprite['output_file'], (sprite['width'], sprite['height'])), dest)
    draw = ImageDraw.Draw(board)
    draw.text((38, 18), 'Terrain alignment', fill=INK, font=font(24, True))
    draw.text((38, 48), f'1 world unit per tile   /   {raw_cell} × {dy:.2f} px grid step', fill=LABEL, font=font(14))
    path = PREVIEWS / f'{stage}_terrain_alignment.png'
    save_png(board.convert('RGB'), path)
    return relative(path)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--stage', required=True, choices=['pilot', 'full'])
    args = parser.parse_args()
    stage = args.stage
    status = read_json(MANIFESTS / f'{stage}_render_status.json')
    bundles = [read_json(p) for p in sorted((MANIFESTS / 'cache' / stage).glob('*.json'))]
    renderer_key = ''.join(sha256(p) for p in (Path(__file__).with_name('render.py'), Path(__file__).with_name('common.py'), CONFIG))
    bundles = [b for b in bundles if b.get('renderer_key', renderer_key) == renderer_key]
    inventory = [b['inventory'] for b in bundles]
    assets = [a for b in bundles for a in b['exports']]
    issues = list(status['errors'])
    verified = []
    motion = []
    poses = {}
    by_category = defaultdict(list)
    anchor_by_enemy = defaultdict(set)
    for item in assets:
        file = item['output_file']
        size = (item['width'], item['height'])
        try:
            if not (ROOT / item['license_file']).is_file():
                raise FileNotFoundError(item['license_file'])
            if item['animation_name']:
                frames = [validated_image(f, size) for f in item['frame_files']]
                if len(frames) != item['frame_count'] or not frames:
                    raise ValueError(f'Frame count mismatch: {file}')
                sprite_sheet(item, frames)
                item['preview_gif'] = gif_preview(item, frames)
                motion.append({'output_file': file, **motion_check(item, frames)})
                anchor_by_enemy[item['asset_id']].add((*size, item['anchor_x_px'], item['anchor_y_px']))
                if stage == 'pilot' or item['animation_name'] == 'idle':
                    poses[item['asset_id'], item['facing_direction']] = item['frame_files'][0]
            else:
                validated_image(file, size)
                if item['facing_direction'] in (None, 'south'):
                    by_category[item['category']].append((item['asset_id'], item['role'].replace('_', ' '), file))
            verified.append(item)
        except (OSError, ValueError, SyntaxError) as error:
            issues.append(str(error))
    for enemy, anchors in anchor_by_enemy.items():
        if len(anchors) != 1:
            issues.append(f'Frame canvas or anchor changed between clips for {enemy}')
    for model in inventory:
        if model.get('catalog_pose'):
            with Image.open(ROOT / model['catalog_pose']) as im:
                validated_image(model['catalog_pose'], im.size)
            by_category['enemies'].append((model['asset_id'], 'Quaternius', model['catalog_pose']))
        for missing in model.get('missing_actions', []):
            issues.append(f'Missing configured source action {model["asset_id"]}/{missing}')
    catalog = []
    if stage == 'pilot':
        rows = [(name, desc, file) for category in sorted(by_category) for name, desc, file in by_category[category]]
        rows += [(enemy, facing, file) for (enemy, facing), file in poses.items()]
        if rows:
            catalog.append(catalog_page(rows, 'Tasktics pilot renders', 'Original colors and shared pixel scale',
                                        PREVIEWS / 'pilot_overview.png', columns=4, natural_scale=True))
    else:
        for enemy, facing in sorted(poses):
            if facing == 'south':
                by_category['enemies'].append((enemy, 'Quaternius', poses[enemy, facing]))
        for category, rows in sorted(by_category.items()):
            rows.sort()
            pages = math.ceil(len(rows) / PAGE_CAP)
            for i in range(pages):
                page = f'  /  {i + 1} of {pages}' if pages > 1 else ''
                catalog.append(catalog_page(rows[i * PAGE_CAP:(i + 1) * PAGE_CAP], category.title(),
                                            f'Tasktics asset catalog{page}',
                                            PREVIEWS / 'catalog' / f'{category}_{i + 1:02d}.png'))
    terrain_file = terrain_probe(verified, stage)
    counts = Counter(a['category'] for a in verified if not a['animation_name'])
    integrity = {
        'stage': stage, 'blender_version': status['blender_version'],
        'inventory_models': Counter(m['pack'] for m in inventory),
        'static_pngs_by_category': counts,
        'animation_sheets': sum(bool(a['animation_name']) for a in verified),
        'animation_frames': sum(a['frame_count'] for a in verified if a['animation_name']),
        'validated_gif_previews': sum('preview_gif' in a for a in verified),
        'animation_motion': motion, 'catalog_pages': catalog, 'terrain_preview': terrain_file, 'errors': issues,
    }
    name = 'javafx_assets' if stage == 'full' else 'pilot_assets'
    ppu = CONFIGURATION['pixels_per_world_unit']
    angle = math.radians(CONFIGURATION['camera_elevation_deg'])
    write_json(MANIFESTS / f'{name}.json', {
        'schema_version': 1, 'base_directory': '..', 'image_origin': 'top_left', 'blender_version': status['blender_version'],
        'projection': {'type': 'orthographic', 'camera_elevation_deg': CONFIGURATION['camera_elevation_deg'],
                       'camera_side': 'south', 'pixels_per_world_unit': ppu,
                       'projected_axis_vectors_px': {'east': [ppu, 0], 'north': [0, -ppu * math.sin(angle)],
                                                     'up': [0, -ppu * math.cos(angle)]},
                       'unit_scale_by_pack': {p: CONFIGURATION[p]['world_units_per_source_unit']
                                              for p in ('kenney', 'quaternius')}},
        'assets': verified,
    })
    write_json(MANIFESTS / ('inventory.json' if stage == 'full' else 'pilot_inventory.json'),
               {'models': inventory, 'catalog_pages': catalog})
    write_json(MANIFESTS / f'{stage}_qa.json', integrity)
    print(f'{stage}: {sum(counts.values())} static PNGs, {integrity["animation_frames"]} enemy frames, '
          f'{integrity["animation_sheets"]} sheets, {len(catalog)} catalog pages, {len(issues)} errors')
    for issue in issues:
        print(issue, file=sys.stderr)
    return bool(issues)


if __name__ == '__main__':
    sys.exit(main())
