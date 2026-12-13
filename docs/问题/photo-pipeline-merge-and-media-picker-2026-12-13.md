# Photo Editing Pipeline Merge + Format-Classified Media Picker

Status: approved direction, ready for implementation.
Scope: Android app `F:\ruanjian\ai`. No backend change required.

## 0. Non-negotiable constraint

**Do not delete any existing information.** The current RAW page already shows file info, camera/lens,
shot parameters, white balance record, CFA pattern, black level, white level, bit depth, sensor size,
histogram, hue distribution, decoding engine, timing. All of it must survive the merge, in the same
or a better presentation. Merging means adding capability around the existing data, not replacing or
dropping panels.

Specifically:

- `RawContent`, `HistogramCard`, `HueChart`, `Section`, `MetaRow` blocks stay and stay reachable.
- `AdjustPanel` (exposure / contrast / saturation / temperature) stays; it becomes shared by bitmap
  and RAW sources instead of RAW-only.
- `AiPanel` stays; it gains structured parameter output, apply/cancel, and multi-turn follow-up.
- Existing export-to-gallery behavior stays.

## 1. Problem statement

1. Built-in DNG decode produced inverted-looking colors. Root cause: `DngDecoder.demosaic` packed
   `gamma(b)` into the red byte and `gamma(r)` into the blue byte. Fixed in commit `fb848f4`.
   LibRaw path (`raw_jni.cpp` line ~342) packs `r<<16 | g<<8 | b` and is correct.
2. Editing is RAW-only. Ordinary JPG/PNG never reach the adjust panel.
3. There is no picker that lets the user browse images grouped by format; the file picker is a raw
   `ACTION_OPEN_DOCUMENT` with `*/*`.
4. AI returns prose only in older builds; structured apply/cancel/follow-up landed in `fb848f4` but
   lives only on the RAW page.

## 2. Target architecture

### 2.1 One editor, two sources

Introduce a single editing surface, `PhotoEditorPage`, that accepts either source:

```kotlin
sealed interface EditSource {
    data class Bitmap8(val bitmap: Bitmap, val name: String) : EditSource          // JPG/PNG/WebP/HEIC/GIF
    data class Raw16(val loader: suspend () -> Loaded, val name: String) : EditSource // DNG/CR2/NEF/...
}
```

Rules:

- Bitmap8 enters the 8-bit adjust path (existing `ColorMatrix` behavior, ARGB_8888).
- Raw16 decodes through `RawLoader` and keeps a float/16-bit buffer; demosaic, camera matrix and
  white balance are applied in linear space; gamma is applied only at display/export time.
- The RAW metadata page remains the **entry point for RAW** and keeps every panel it has today. It
  gains a "转到修图" affordance that hands the already-decoded source to `PhotoEditorPage` so the file
  is not decoded twice. If the user opened the editor directly with an ordinary image, the RAW-only
  panels are simply absent — nothing else is removed.

### 2.2 Shared adjust pipeline

Create `app/src/main/java/com/pocketagent/app/imaging/pipeline/ImageAdjustPipeline.kt`:

- `data class AdjustParams(exposureEv, contrast, saturation, temperature, highlights, shadows, tint)`
  with existing ranges (`-2..2`, `-0.5..0.5`, `0..2`, `-1..1`) and new optional `highlights`,
  `shadows`, `tint` in `-1..1` defaulting to `0`.
- `fun buildMatrix(params: AdjustParams): ColorMatrix` — the current logic in `RawInfoPage.buildColorMatrix`,
  moved, with tone-curve terms added for highlights/shadows when non-zero.
- `fun render(bitmap: Bitmap, params: AdjustParams): Bitmap` — currently `renderWithMatrix`, moved.
- RAW calls the same functions on its tone-mapped output; nothing RAW-specific is duplicated.
- `RawInfoPage` must import from the pipeline and delete its local copies (import swap only — the
  panels and their behavior are unchanged).

### 2.3 AI panel contract

Structured output, applied to `AdjustParams`:

```json
{"exposureEv":0.35,"contrast":0.12,"saturation":1.05,"temperature":0.08,
 "highlights":-0.18,"shadows":0.14,"tint":-0.02,
 "notes":"<=200 字中文判断"}
```

Behavior:

- **Apply**: snapshot current `AdjustParams` into `appliedSnapshot`, then write AI values into the
  sliders. Button becomes "已应用 · 取消".
- **Cancel**: restore `appliedSnapshot`, clear applied state. Restoration must be exact.
- **Follow-up**: a text field under the suggestion. Sends previous suggestion JSON + user comment +
  the same data package to the model, asking for a revised JSON. Replaces the suggestion in place;
  the previous applied snapshot is not overwritten until Apply is pressed again.
- **Fallback**: if JSON parsing fails, show prose only: no Apply button, follow-up field stays enabled,
  and follow-up re-runs the analysis with the prose as prior context.
- Ordinary images use `type: "ordinary"` in the data package and omit camera/ISO/shutter fields;
  histogram and color statistics are computed from the loaded bitmap with the same
  `buildStats`-equivalent routine so the prompt shape stays identical.
- Clamp every returned value into the slider range before use. Never trust the model.

## 3. Format-classified media picker

### 3.1 Repository

New `app/src/main/java/com/pocketagent/app/media/MediaGalleryRepository.kt`:

```kotlin
data class MediaItem(val uri: Uri, val displayName: String, val format: ImageFormat,
                     val sizeBytes: Long, val dateAddedMs: Long)
enum class ImageFormat { JPG, PNG, WEBP, HEIC, GIF, BMP, AVIF, DNG, CR2, CR3, NEF, ARW, RAF, ORF, RW2, PEF, SRW, OTHER_RAW, UNKNOWN }
enum class MediaGroup { ALL, BITMAP, RAW_CANON, RAW_NIKON, RAW_SONY, RAW_FUJI, RAW_OLYMPUS, RAW_PANASONIC, RAW_PENTAX, RAW_OTHER }
```

- Bitmap query: `MediaStore.Images` (volume external), columns `_ID, DISPLAY_NAME, DATE_ADDED, SIZE, MIME_TYPE`.
- RAW query: `MediaStore.Files` with `MEDIA_TYPE = MEDIA_TYPE_NONE` and an `extension IN (...)` filter,
  or `DISPLAY_NAME LIKE '%.dng'` style selection. Camera RAW is generally not indexed under Images.
- Format from extension first, MIME second. Unknown extension + `image/*` MIME → bitmap bucket.
- Thumbnails: `ContentResolver.loadThumbnail` on Q+; legacy fallback uses sampled `BitmapFactory`.
  RAW items have no system thumbnail — render a container with the format badge instead of decoding.
- Keep a `LruCache<String, Bitmap>` for thumbnails, keyed by uri + size bucket.
- Reuse this repository from the chat picker (`ImImagePicker`) with `mode = BITMAP_ONLY`.

### 3.2 Picker UI

New `app/src/main/java/com/pocketagent/app/ui/screens/media/MediaPickerPage.kt`:

- Top: horizontally scrollable group strip (`LazyRow`), items: 全部 / 位图 / 佳能 / 尼康 / 索尼 / 富士 /
  奥林巴斯 / 松下 / 宾得 / 其他 RAW, each with a count. Selecting a group filters the grid in place; no
  navigation, no page change. Scroll position of the strip is preserved.
- Body: `LazyVerticalGrid` with `GridCells.Fixed(4)` (adaptive on wide screens). Each cell shows the
  thumbnail plus a small format badge (`RAW`, `DNG`, `JPG`, `HEIC`…). Multi-select for bitmap
  return; single-select for entering the editor.
- Empty group state, loading state, permission-denied state with a link to app settings.
- Permission: `READ_MEDIA_IMAGES` on API 33+, `READ_EXTERNAL_STORAGE` below. The RAW query on
  `MediaStore.Files` needs no extra permission on API 29+ for files the app can read through the
  media store; if it returns nothing, offer a "从文件选择" fallback that opens `ACTION_OPEN_DOCUMENT`.
- Pull-to-refresh re-runs the query.

### 3.3 Entry points

- Editor: "选择图片" opens `MediaPickerPage` with all groups.
- RAW page: keep the existing `*/*` document picker for exotic files, and add "从媒体库选" opening the
  picker filtered to RAW groups.
- Chat: unchanged behavior, now backed by the shared repository.

## 4. Implementation order

1. `ImageAdjustPipeline.kt` extraction; `RawInfoPage` switches to it with no visual change.
2. `MediaGalleryRepository.kt` + `MediaPickerPage.kt`.
3. `PhotoEditorPage` accepting `EditSource`; move `AdjustPanel` and `AiPanel` into it; RAW page keeps
   its info panels plus a "转到修图" hand-off.
4. Ordinary-image branch: load bitmap, compute stats, enable AI + sliders + export.
5. Wire picker into editor and RAW page; switch chat picker to the repository.
6. Verify: built-in DNG no longer inverts; LibRaw CR2/NEF/ARW colors sane; JPG editing works;
   AI apply → cancel restores exact prior slider values; follow-up returns revised numbers.

## 5. Acceptance checklist

- [ ] No RAW information panel lost; file/EXIF/histogram/hue/CFA/black level all still visible.
- [ ] Built-in DNG decode renders correct red/blue channels (regression: sample_rggb.dng unit test
      extended to assert channel order, not only metadata).
- [ ] Ordinary JPG reaches the same sliders, AI panel and export path.
- [ ] AI suggestion applies numeric values, then Cancel restores the exact previous parameters.
- [ ] Follow-up message produces revised numbers against the same image without a new capture.
- [ ] Picker groups by format with counts, horizontal strip scrolls, grid filters in place.
- [ ] RAW files appear in the picker even though the system gallery hides them.
- [ ] Unit test `DngParseTest` still passes; Kotlin compile clean with `--no-build-cache`.