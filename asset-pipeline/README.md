# Projek Ambabo asset pipeline

Run from the project root in PowerShell. The pipeline uses Blender in background mode and Python 3.11+ with Pillow. It locates Blender on PATH and in standard Windows install locations. The runner installs Pillow into the pipeline directory if it is missing.

```powershell
./asset-pipeline/Run-Pipeline.ps1 -Stage Pilot
./asset-pipeline/Run-Pipeline.ps1 -Stage Full
./asset-pipeline/Run-Pipeline.ps1 -Stage Full -Category paths
./asset-pipeline/Run-Pipeline.ps1 -Stage Full -Asset skeleton,slime -Offline
./asset-pipeline/Run-Pipeline.ps1 -Stage Full -Asset tile -Force
./asset-pipeline/Run-Pipeline.ps1 -Stage Full -ValidateOnly
```

Use `-Stage Fetch` to acquire sources only. `-BlenderPath` accepts a portable Blender executable. `-Offline` reads the existing source directories. If the sources were acquired in a partial run, rerunning the same command fills in missing files. Failed work is logged and available assets continue through the render step.

The pilot renders grass, straight path, a built tower, Skeleton run, and Slime walk. Review the labeled pilot contact sheet, terrain grid, and movement GIFs in `output/previews`. The full run renders every Kenney model once per planned orientation and the six selected Quaternius actions. Interrupted runs resume at the frame level. A cached PNG is reused when its content hash and render inputs match its validation receipt. `-Force` regenerates the selected sprites. `-ValidateOnly` checks receipts and rebuilds derived metadata or previews as needed.

## Sources and scale

- Kenney Tower Defense Kit 2.1. The fetcher discovers Kenney’s signed download through the pack page and extracts the ZIP under `source/kenney`. The 160 model IDs use GLB, with each model’s FBX and OBJ listed as equivalent source files. The GLBs reference the pack’s original colormap. [Official pack](https://kenney.nl/assets/tower-defense-kit)
- Quaternius Animated Monster Pack. The fetcher resolves the public Drive folder from the pack page and preserves its original Blend, FBX, OBJ, and material files under `source/quaternius`. Blender reads the Blender rigs and their action libraries. Bat and Dragon have catalog poses. [Official pack](https://quaternius.com/packs/animatedmonster.html)

One Kenney tile spans one world unit. Quaternius uses a single conversion of 0.32 world units per source unit for all four characters. The common scale is **128 px per world unit**. The camera looks from south at 60° above the ground. All output uses the same light rig, source materials, and transparent film. The templates in `blender/` contain the studio for both default canvas sizes. `config/pipeline.json` controls framing, source-unit conversion, renderer settings, and action mapping. This run used Blender 5.2.3 LTS and Eevee.

## JavaFX

Read `manifests/javafx_assets.json`. Resolve its paths from `asset-pipeline/`. The manifest gives the source and license, image or cell dimensions, top-left pixel anchors, facing, animation timing, and sheet layout.

- Draw a static image at `(screenX - anchor_x_px, screenY - anchor_y_px)`. Refer to `projection.projected_axis_vectors_px` for the map transform. At the default scale, east is `(+128, 0)`, north is `(0, -110.8513)`, and one unit of height moves the anchor `(0, -64)`.
- Tile anchors sit at the base. A flat grass tile is 0.2 world units tall, so entities standing on its top use a screen Y offset of −12.8 px. Draw north rows before south rows so tiles closer to the camera cover adjacent slab edges.
- Route directions are quarter-turns of the source model. South is the unrotated source and east is +90° about Z. For the straight road, south and north are aligned north–south, and east and west are aligned east–west. Each rotation keeps the same ground anchor.
- Read a sheet frame using `column = frameIndex % columns` and `row = frameIndex / columns` with integer division. The source rectangle starts at `(column * frame_width, row * frame_height)`. Use `frame_duration_ms` and `loop` to advance over `frame_count` cells. For an animation whose `loop` is false, stop advancing at its last frame.

## Files

| Path | Contents |
| --- | --- |
| `output/` | PNG sprites, enemy PNG frames and sheets, review GIFs |
| `output/previews/catalog/` | Labeled contact sheets by category |
| `manifests/inventory.json` | Source formats, evaluated geometry bounds, materials, rigs, and action ranges |
| `manifests/full_qa.json` | PNG and animation integrity results |
| `manifests/logs/` | Full runner logs and per-asset errors |
| `licenses/` | The two original CC0 license files |

See [REPORT.md](REPORT.md) for the completed export and asset availability.
