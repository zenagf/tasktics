# Tasktics asset export report

Windows 11, Blender 5.2.3 LTS, Eevee, and Python 3.14.8. The game scale is 128 pixels per world unit, with an orthographic camera 60° above the ground. Kenney supplies the one-unit terrain grid. All Quaternius models use a shared 0.32 source-unit conversion.

## Exports

| Category | Source models | RGBA PNG sprites |
| --- | ---: | ---: |
| Environment | 36 | 36 |
| Terrain | 22 | 40 |
| Paths | 54 | 216 |
| Towers | 42 | 42 |
| Projectiles and beam effects | 6 | 6 |
| Traps | 0 | 0 |
| **Kenney total** | **160** | **340** |

The eight catalog pages also include the four Quaternius models. Bat and Dragon have one catalog pose each. Skeleton and Slime each have three exported animations facing south, east, north, and west. Every animation cell is 256 × 256 pixels.

| Enemy | Source action | Source range and FPS | Frames per direction | Duration | Loop |
| --- | --- | --- | ---: | ---: | --- |
| Skeleton | `Skeleton_Idle` | 0–80 at 30 | 32 | 2,666.7 ms | Yes |
| Skeleton | `Skeleton_Running` | 0–30 at 30 | 12 | 1,000 ms | Yes |
| Skeleton | `Skeleton_Death` | 0–11 at 30 | 4 | 366.7 ms | No |
| Slime | `Slime_Idle` | 0–60 at 24 | 30 | 2,500 ms | Yes |
| Slime | `Slime_Walk` | 0–20 at 24 | 10 | 833.3 ms | Yes |
| Slime | `Slime_Death` | 0–10 at 24 | 5 | 416.7 ms | No |

The animation export contains 372 individual PNG frames, 24 PNG sprite sheets, and 24 GIF previews. Duration matches the authored action. The looping clips omit their matching terminal pose.

## Selection guide

| Purpose | Start with these asset IDs |
| --- | --- |
| Grass, straight routes, corners, junctions | `tile`, `tile_straight`, `tile_bump`, `tile_corner_round`, `tile_corner_square`, `tile_split`, `tile_crossing` |
| Trees and rocks | `detail_tree`, `detail_tree_large`, `detail_rocks`, `detail_rocks_large` |
| Fences | `wood_structure_part` and `wood_structure_high_part` are individual fence segments. `wood_structure` and `wood_structure_high` are four-sided sections. |
| Castle-style defenses | `tower_square_build_a` and other assembled square tower variants, plus modular roofs, middles, and tops |
| Tower bases | `tower_round_base` and the `tower_*_bottom_*` pieces |
| Multi-target candidates | `weapon_catapult` and `weapon_cannon`, with boulder and cannonball ammunition |
| Single-target candidates | `weapon_ballista` and `weapon_turret`, with arrow and bullet ammunition |

Tower targeting behavior is a game design decision. The source models supply visual candidates. The packs contain no dedicated bush, bomb, mine, or standalone castle model. Skeleton supplies a run and Slime supplies a walk, so both have a movement export. All requested idle and death actions are present.

## Quality checks

- The grass, path, and tower pilot exposed incorrect Kenney palette sampling in the Cycles render. Eevee reproduced the supplied palette. The pilot terrain grid verified the 128 × 110.85 px projected spacing and north–south alignment of the straight road.
- Catalog review identified the grass and snow bump models as raised road segments. Both have four quarter-turn variants in the Paths category.
- The source and export poses were compared at every requested frame and facing. After applying the common unit conversion, ground offset, and planar root correction, the largest coordinate difference was below 0.000001 world units. Native endpoint geometry matched for all four looping actions.
- The pipeline verifies PNG decoding, transparency, silhouettes clear of image edges, fixed enemy anchors, sheet cell pixels, and GIF timing. It records automated results in [full_qa.json](manifests/full_qa.json) and the native pose comparison in [source_pose_qa.json](manifests/source_pose_qa.json).
- Both render templates reopened in Blender with the specified camera, lighting, RGBA output, and canvas settings. The Kenney extraction matched the archive byte for byte, and both copied licenses matched the original files.

No unresolved export failures. See the [full manifest](manifests/javafx_assets.json), [source inventory](manifests/inventory.json), and [rerun instructions](README.md).
