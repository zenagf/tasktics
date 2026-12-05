import argparse
import hashlib
import json
import math
import sys
import traceback
from pathlib import Path

import bpy
import numpy as np
from mathutils import Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from common import CONFIG, LICENSE, ROOT, classify, read_json, relative, sha256, source_models, write_json

ARGS = argparse.ArgumentParser()
ARGS.add_argument('--stage', choices=['pilot', 'full'], required=True)
ARGS.add_argument('--asset', nargs='*', default=[])
ARGS.add_argument('--category', nargs='*', default=[])
ARGS.add_argument('--force', action='store_true')
ARGS.add_argument('--validate-only', action='store_true')
args = ARGS.parse_args(sys.argv[sys.argv.index('--') + 1:])
cfg = read_json(CONFIG)
out = ROOT / 'output'
cache = ROOT / 'manifests/cache'
ppu = cfg['pixels_per_world_unit']
padding = cfg['canvas']['padding']
elevation = math.radians(cfg['camera_elevation_deg'])
direction_angles = {'south': 0, 'east': 90, 'north': 180, 'west': 270}
code_key = ''.join(sha256(file) for file in (Path(__file__), Path(__file__).with_name('common.py'), CONFIG))
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.name = 'Tasktics Sprite Studio'
scene.render.engine = cfg['engine']
scene.render.film_transparent = True
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGBA'
scene.render.image_settings.color_depth = '8'
scene.render.image_settings.compression = 35
scene.render.dither_intensity = 0
scene.render.resolution_percentage = 100
scene.render.use_motion_blur = False
scene.render.use_persistent_data = True
scene.view_settings.view_transform = 'Standard'
scene.render.fps = cfg['target_fps']
if scene.render.engine == 'CYCLES':
    scene.cycles.device = 'CPU'
    scene.cycles.samples = cfg['samples']
    scene.cycles.use_denoising = True
elif hasattr(scene, 'eevee'):
    scene.eevee.taa_render_samples = cfg['samples']

studio = bpy.data.collections.new('Sprite Studio')
scene.collection.children.link(studio)
camera_data = bpy.data.cameras.new('60 Degree Orthographic')
camera = bpy.data.objects.new('Sprite Camera', camera_data)
studio.objects.link(camera)
scene.camera = camera
camera_data.type = 'ORTHO'
camera_data.dof.use_dof = False
view_axis = Vector((0, -math.cos(elevation), math.sin(elevation)))
camera.rotation_euler = (-view_axis).to_track_quat('-Z', 'Y').to_euler()
screen_up = Vector((0, math.sin(elevation), math.cos(elevation)))
screen_right = Vector((1, 0, 0))
world = bpy.data.worlds.new('Soft Ambient')
world.use_nodes = True
world.node_tree.nodes['Background'].inputs['Color'].default_value = (0.52, 0.52, 0.52, 1)
world.node_tree.nodes['Background'].inputs['Strength'].default_value = 0.38
scene.world = world

for name, vector, energy, angle in [
    ('Key', (-3, -4, 6), 2.0, 25), ('Fill', (4, -2, 4), 0.65, 45), ('Rim', (1, 4, 6), 0.55, 32)
]:
    data = bpy.data.lights.new(name, 'SUN')
    data.energy = energy
    data.angle = math.radians(angle)
    light = bpy.data.objects.new(name, data)
    studio.objects.link(light)
    light.location = Vector(vector)
    light.rotation_euler = (-light.location).to_track_quat('-Z', 'Y').to_euler()


def set_camera(size, anchor):
    width, height = size
    scene.render.resolution_x, scene.render.resolution_y = size
    camera_data.ortho_scale = max(size) / ppu
    target = screen_right * ((width / 2 - anchor[0]) / ppu)
    target += screen_up * ((anchor[1] - height / 2) / ppu)
    camera.location = target + view_axis * 15


def import_asset(path, scale):
    group = bpy.data.collections.new('Imported Asset')
    scene.collection.children.link(group)
    action_set = set(bpy.data.actions)
    source_rate = 24
    if path.suffix.lower() == '.blend':
        # Reading scene settings separately keeps the render studio intact.
        with bpy.data.libraries.load(str(path)) as (source, target):
            target.scenes = source.scenes[:1]
            target.actions = source.actions
        source_scene = target.scenes[0]
        source_rate = source_scene.render.fps / source_scene.render.fps_base
        selected = [obj for obj in source_scene.objects if obj.type in {'MESH', 'ARMATURE', 'EMPTY'}]
        for obj in selected:
            group.objects.link(obj)
        bpy.data.scenes.remove(source_scene)
    else:
        before = set(scene.objects)
        ext = path.suffix.lower()
        if ext == '.glb':
            bpy.ops.import_scene.gltf(filepath=str(path))
        elif ext == '.fbx':
            bpy.ops.import_scene.fbx(filepath=str(path), use_anim=True)
            source_rate = scene.render.fps / scene.render.fps_base
        else:
            bpy.ops.wm.obj_import(filepath=str(path))
        selected = [obj for obj in scene.objects if obj not in before]
        for obj in selected:
            for owner in list(obj.users_collection):
                owner.objects.unlink(obj)
            group.objects.link(obj)
    pivot = bpy.data.objects.new('Ground Anchor', None)
    group.objects.link(pivot)
    for obj in selected:
        obj.hide_viewport = False
        obj.hide_render = False
        obj.hide_set(False)
        if obj.parent not in selected:
            transform = obj.matrix_basis.copy() if obj.parent is None else obj.matrix_world.copy()
            obj.parent = pivot
            obj.matrix_parent_inverse.identity()
            obj.matrix_basis = transform
    pivot.scale = (scale,) * 3
    meshes = [obj for obj in selected if obj.type == 'MESH']
    rigs = [obj for obj in selected if obj.type == 'ARMATURE']
    if not meshes:
        raise ValueError(f'No mesh in {path}')
    return group, pivot, meshes, rigs, sorted(set(bpy.data.actions) - action_set, key=lambda a: a.name), source_rate


def positions(meshes):
    bpy.context.view_layer.update()
    dg = bpy.context.evaluated_depsgraph_get()
    for obj in meshes:
        evaluated = obj.evaluated_get(dg)
        matrix = evaluated.matrix_world
        for vertex in evaluated.data.vertices:
            yield matrix @ vertex.co


def bounds(points):
    coords = list(zip(*points))
    return tuple(min(axis) for axis in coords), tuple(max(axis) for axis in coords)


def projection(meshes):
    return bounds((p.x * ppu, screen_up.dot(p) * ppu) for p in positions(meshes))


def union(boxes):
    return bounds(pt for box in boxes for pt in box)


def framing(box, minimum):
    (lo_x, lo_y), (hi_x, hi_y) = box
    width = height = minimum
    while width < 2 * (max(-lo_x, hi_x) + padding + 1):
        width *= 2
    bottom = max(0, math.ceil(-lo_y)) + padding
    top = max(0, math.ceil(hi_y)) + padding
    while height < top + bottom + 1:
        height *= 2
    anchor = [width // 2, min(height - bottom, max(top, height // 2))]
    return (width, height), anchor


def describe(meshes, rigs):
    materials = sorted({s.material for m in meshes for s in m.material_slots if s.material}, key=lambda m: m.name)
    images = {}
    for m in materials:
        for node in m.node_tree.nodes if m.node_tree else []:
            if node.type == 'TEX_IMAGE' and node.image:
                image = node.image
                images[image.name] = {'name': image.name, 'size': list(image.size), 'packed': bool(image.packed_file)}
    return {
        'mesh_names': [m.name for m in meshes],
        'vertices': sum(len(m.data.vertices) for m in meshes),
        'faces': sum(len(m.data.polygons) for m in meshes),
        'materials': [m.name for m in materials],
        'material_textures': list(images.values()),
        'rigs': [{'name': r.name, 'bone_names': [b.name for b in r.data.bones]} for r in rigs],
    }


def cleanup(previous):
    for obj in list(bpy.data.objects):
        if obj not in previous:
            bpy.data.objects.remove(obj, do_unlink=True)
    for collection in list(scene.collection.children):
        if collection != studio:
            bpy.data.collections.remove(collection)
    for action in list(bpy.data.actions):
        bpy.data.actions.remove(action)
    bpy.data.orphans_purge(do_recursive=True)


def validate_png(path, size):
    image = bpy.data.images.load(str(path), check_existing=False)
    try:
        if tuple(image.size) != size or image.channels != 4:
            raise ValueError(f'Wrong PNG dimensions or channel count: {path}')
        pixels = np.empty(size[0] * size[1] * 4, dtype=np.float32)
        image.pixels.foreach_get(pixels)
        alpha = pixels[3::4].reshape(size[1], size[0])[::-1]
        ys, xs = np.where(alpha > 0.01)
        if not xs.size or alpha.min() != 0:
            raise ValueError(f'Blank image or missing transparency: {path}')
        bbox = [int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1]
        if min(bbox[0], bbox[1], size[0] - bbox[2], size[1] - bbox[3]) < 2:
            raise ValueError(f'Clipped or insufficient guard pixels: {path} {bbox}')
        return bbox
    finally:
        bpy.data.images.remove(image)


def render_image(path, size, anchor, render_key):
    slot = cache / 'frames' / Path(relative(path)).with_suffix('.json')
    if path.is_file() and slot.is_file() and not args.force:
        receipt = read_json(slot)
        if receipt['key'] == render_key and receipt['sha256'] == sha256(path):
            return receipt['bbox'], True
    if args.validate_only:
        raise ValueError(f'Render missing or changed: {relative(path)}')
    path.parent.mkdir(parents=True, exist_ok=True)
    pending = path.with_suffix('.part.png')
    set_camera(size, anchor)
    scene.render.filepath = str(pending)
    bpy.ops.render.render(write_still=True)
    bbox = validate_png(pending, size)
    pending.replace(path)
    write_json(slot, {'key': render_key, 'sha256': sha256(path), 'bbox': bbox})
    return bbox, False


def signature(path, extra):
    payload = [code_key, bpy.app.version_string, relative(path), sha256(path), extra]
    if path.suffix.lower() in {'.glb', '.fbx', '.obj'}:
        payload += [(relative(p), sha256(p)) for p in sorted(path.parent.rglob('*'))
                    if p.is_file() and p.suffix.lower() in {'.png', '.jpg', '.mtl', '.tga'}]
    return hashlib.sha256(json.dumps(payload).encode()).hexdigest()


def entry(asset, category, role, pack, source, size, anchor):
    return {
        'asset_id': asset, 'category': category, 'role': role, 'pack': pack, 'source_file': relative(source),
        'source_url': cfg[pack]['source_url'], 'license': LICENSE,
        'license_file': f'licenses/{pack}_license.txt',
        'width': size[0], 'height': size[1], 'anchor_x_px': anchor[0], 'anchor_y_px': anchor[1],
        'pixels_per_world_unit': ppu, 'animation_name': None, 'source_action': None, 'frame_count': 1,
        'frame_duration_ms': None, 'loop': False, 'sprite_sheet': None,
    }


def print_progress(name, fresh, total):
    print(f'PIPELINE {name}: {fresh} rendered, {total - fresh} validated from cache', flush=True)


def render_static(asset, source, variants):
    category, role = classify(asset)
    group, pivot, meshes, rigs, actions, _ = import_asset(source, cfg['kenney']['world_units_per_source_unit'])
    dimensions = bounds(positions(meshes))
    pivot.location.z = -dimensions[0][2]
    inventory = {
        **describe(meshes, rigs), 'asset_id': asset, 'category': category, 'role': role,
        'source_file': relative(source), 'available_source_files': [relative(p) for p in variants],
        'world_bounds_before_ground_alignment': dimensions, 'actions': [a.name for a in actions],
    }
    if asset in {'tile', 'snow_tile'}:
        inventory['walkable_surface_z_world'] = round(dimensions[1][2] - dimensions[0][2], 6)
    directional = cfg['kenney']['rotate_paths'] and category in {'paths', 'terrain'} and (
        category == 'paths' or role == 'terrain_edge' or asset.endswith('_slope'))
    directions = direction_angles if directional else {'south': 0}
    boxes = []
    for angle in directions.values():
        pivot.rotation_euler.z = math.radians(angle)
        boxes.append(projection(meshes))
    minimum = cfg['canvas']['small'] if category == 'projectiles' or role in {
        'rocks', 'crystal', 'dirt', 'selection_marker', 'spawn_marker'} else cfg['canvas']['default']
    size, anchor = framing(union(boxes), minimum)
    key = signature(source, asset)
    exports = []
    fresh = 0
    for facing, angle in directions.items():
        if args.stage == 'pilot' and facing != 'south':
            continue
        pivot.rotation_euler.z = math.radians(angle)
        path = out / category / (f'{asset}_{facing}.png' if directional else f'{asset}.png')
        bbox, reused = render_image(path, size, anchor, key + facing)
        exports.append({**entry(asset, category, role, 'kenney', source, size, anchor),
                        'facing_direction': facing if directional else None, 'rotation_deg': angle,
                        'output_file': relative(path), 'alpha_bbox_px': bbox})
        fresh += not reused
    print_progress(asset, fresh, len(exports))
    return inventory, exports


def bind_action(rig, action):
    data = rig.animation_data_create()
    data.use_nla = False
    data.action = action
    if hasattr(data, 'action_slot') and len(action.slots):
        data.action_slot = action.slots[0]


def pose(pivot, rig, root_bone, floor, angle, frame):
    pivot.rotation_euler.z = math.radians(angle)
    pivot.location = (0, 0, -floor)
    start = math.floor(frame)
    scene.frame_set(start, subframe=frame - start)
    bpy.context.view_layer.update()
    evaluated = rig.evaluated_get(bpy.context.evaluated_depsgraph_get())
    root = evaluated.matrix_world @ evaluated.pose.bones[root_bone].head if root_bone else evaluated.matrix_world.translation
    pivot.location.x = -root.x
    pivot.location.y = -root.y


def samples_for(action, source_rate, loop):
    first, last = action.frame_range
    duration = (last - first) / source_rate
    count = max(2, round(duration * cfg['target_fps']))
    times = [first + (last - first) * i / (count if loop else count - 1) for i in range(count)]
    return times, duration


def render_enemy(asset, source, variants, settings):
    group, pivot, meshes, rigs, actions, source_rate = import_asset(
        source, cfg['quaternius']['world_units_per_source_unit'])
    if len(rigs) != 1:
        raise ValueError(f'Expected one armature, got {len(rigs)}: {source}')
    rig = rigs[0]
    root_bone = settings['root']
    rig.data.pose_position = 'REST'
    baseline = bounds(positions(meshes))
    floor = baseline[0][2] if asset in {'skeleton', 'slime'} else 0
    rig.data.pose_position = 'POSE'
    known = {action.name: action for action in actions}
    action_map = settings.get('animations', {})
    inventory = {
        **describe(meshes, rigs), 'asset_id': asset, 'category': 'enemies', 'role': 'monster',
        'source_file': relative(source), 'available_source_files': [relative(p) for p in variants],
        'world_bounds_in_rest_pose': baseline, 'floor_world': floor, 'source_fps': source_rate,
        'actions': [{'name': a.name, 'frame_start': float(a.frame_range[0]),
                     'frame_end': float(a.frame_range[1]), 'action_slot_count': len(a.slots) if hasattr(a, 'slots') else None}
                    for a in actions],
        'configured_actions': action_map, 'missing_actions': [name for name, actual in action_map.items() if actual not in known],
        'ground_motion_root': root_bone, 'front_to_south_deg': settings['front_to_south_deg'],
    }
    clips = {}
    boxes = []
    for name, actual in action_map.items():
        if actual not in known:
            continue
        action = known[actual]
        loop = name != 'death'
        times, duration = samples_for(action, source_rate, loop)
        bind_action(rig, action)
        for angle in direction_angles.values():
            for frame in times:
                pose(pivot, rig, root_bone, floor, angle + settings['front_to_south_deg'], frame)
                boxes.append(projection(meshes))
        clips[name] = (action, loop, times, duration)
    if not clips:
        actual = settings.get('catalog_action')
        action = known.get(actual)
        if action:
            bind_action(rig, action)
            pose(pivot, rig, root_bone, floor, settings['front_to_south_deg'], action.frame_range[0])
        size, anchor = framing(projection(meshes), cfg['canvas']['enemy'])
        path = out / 'previews' / 'catalog_models' / f'{asset}.png'
        bbox, reused = render_image(path, size, anchor, signature(source, 'catalog'))
        inventory['catalog_pose'] = relative(path)
        print_progress(asset, int(not reused), 1)
        return inventory, []
    size, anchor = framing(union(boxes), cfg['canvas']['enemy'])
    exports = []
    key = signature(source, [asset, size, anchor])
    for name, (action, loop, times, duration) in clips.items():
        if args.stage == 'pilot' and f'{asset}/{name}' not in cfg['pilot']['animated']:
            continue
        bind_action(rig, action)
        for facing, angle in direction_angles.items():
            frames = []
            boxes = []
            fresh = 0
            for index, frame in enumerate(times):
                pose(pivot, rig, root_bone, floor, angle + settings['front_to_south_deg'], frame)
                path = out / 'enemies' / asset / name / facing / f'{index:03d}.png'
                bbox, reused = render_image(path, size, anchor, f'{key}/{name}/{facing}/{frame}')
                frames.append(relative(path))
                boxes.append(bbox)
                fresh += not reused
            sheet = out / 'enemies' / asset / f'{name}_{facing}.png'
            columns = min(8, len(frames))
            rows = math.ceil(len(frames) / columns)
            exports.append({
                **entry(asset, 'enemies', 'monster', 'quaternius', source, size, anchor),
                'facing_direction': facing, 'rotation_deg': angle, 'animation_name': name,
                'source_action': action.name, 'source_fps': source_rate, 'source_sample_frames': times,
                'output_file': relative(sheet), 'frame_files': frames, 'frame_count': len(frames),
                'frame_duration_ms': duration * 1000 / len(frames), 'duration_ms': duration * 1000, 'loop': loop,
                'alpha_bbox_px': [min(b[0] for b in boxes), min(b[1] for b in boxes),
                                  max(b[2] for b in boxes), max(b[3] for b in boxes)],
                'sprite_sheet': {'frame_width': size[0], 'frame_height': size[1],
                                 'width': columns * size[0], 'height': rows * size[1],
                                 'columns': columns, 'rows': rows, 'order': 'row_major', 'spacing_px': 0},
            })
            print_progress(f'{asset}/{name}/{facing}', fresh, len(frames))
    return inventory, exports


def main():
    if not args.validate_only:
        for name, size in [('static', cfg['canvas']['default']), ('enemy', cfg['canvas']['enemy'])]:
            set_camera((size, size), (size // 2, size // 2))
            scene['pixels_per_world_unit'] = ppu
            scene['camera_elevation_deg'] = cfg['camera_elevation_deg']
            path = ROOT / 'blender' / f'{name}_studio.blend'
            template_key = cache / f'{name}_studio.json'
            if args.force or not path.exists() or not template_key.exists() or read_json(template_key)['key'] != code_key:
                bpy.ops.wm.save_as_mainfile(filepath=str(path), copy=True)
                write_json(template_key, {'key': code_key})
    failure = []
    previous = set(bpy.data.objects)
    summaries = []
    for pack in ('kenney', 'quaternius'):
        models = source_models(pack)
        if not models:
            failure.append(f'No local source models for {pack}')
        priority = cfg['kenney']['format_priority'] if pack == 'kenney' else ['.blend', '.fbx']
        for asset, variants in models.items():
            category = classify(asset)[0] if pack == 'kenney' else 'enemies'
            if args.asset and asset not in args.asset or args.category and category not in args.category:
                continue
            if args.stage == 'pilot':
                pilot = cfg['pilot']['static'] if pack == 'kenney' else [s.split('/')[0] for s in cfg['pilot']['animated']]
                if asset not in pilot:
                    continue
            source = next((v for ext in priority for v in variants if v.suffix.lower() == ext), None)
            if not source:
                failure.append(f'No supported model for {pack}/{asset}')
                continue
            try:
                if pack == 'kenney':
                    inventory, exports = render_static(asset, source, variants)
                else:
                    inventory, exports = render_enemy(asset, source, variants, cfg['quaternius']['characters'][asset])
                summary = {'renderer_key': code_key, 'inventory': {**inventory, 'pack': pack}, 'exports': exports}
                write_json(cache / args.stage / f'{pack}_{asset}.json', summary)
                summaries.append(asset)
            except Exception:
                failure.append(f'{pack}/{asset}\n{traceback.format_exc()}')
                print(f'PIPELINE ERROR {pack}/{asset}\n{failure[-1]}', flush=True)
            finally:
                cleanup(previous)
    missing_filters = set(args.asset) - set(summaries)
    failure.extend(f'Asset filter matched no successful render: {asset}' for asset in sorted(missing_filters))
    if not summaries and not failure:
        failure.append('The selected filters matched no assets')
    write_json(ROOT / 'manifests' / f'{args.stage}_render_status.json',
               {'blender_version': bpy.app.version_string, 'assets_processed': summaries, 'errors': failure})
    if failure:
        raise RuntimeError(f'{len(failure)} pipeline errors; see the render status JSON and run log')


if __name__ == '__main__':
    main()
