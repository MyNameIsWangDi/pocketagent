"""生成一个最小合法 DNG（未压缩 RGGB），给单测当夹具用。"""
import numpy as np
import tifffile

W, H = 128, 96
yy, xx = np.mgrid[0:H, 0:W]
data = ((xx * 7 + yy * 13) % 60000).astype(np.uint16)

extratags = [
    (254, "H", 1, 0),          # NewSubfileType: full resolution
    (262, "H", 1, 32803),      # PhotometricInterpretation: CFA
    (277, "H", 1, 1),          # SamplesPerPixel
    (278, "H", 1, H),          # RowsPerStrip
    (33421, "H", 2, (2, 2)),   # CFARepeatPatternDim
    (33422, "B", 4, (0, 1, 1, 2)),   # RGGB
    (50714, "H", 1, 512),      # BlackLevel
    (50717, "H", 1, 65535),    # WhiteLevel
    (50728, "2I", 3, [(1, 1), (2, 1), (3, 2)]),  # AsShotNeutral
    (271, "s", 0, "TestMake"),
    (272, "s", 0, "TestModel X1"),
    (306, "s", 0, "2026:12:13 14:00:00"),
    (33434, "2I", 1, [(1, 125)]),
    (33437, "2I", 1, [(28, 10)]),
    (34855, "H", 1, 400),
    (37386, "2I", 1, [(50, 1)]),
    (42036, "s", 0, "TestLens 50mm"),
]

with tifffile.TiffWriter(r"F:\ruanjian\ai\app\src\test\resources\sample_rggb.dng") as tif:
    tif.write(
        data,
        photometric="cfa",
        compression=None,
        predictor=False,
        extratags=extratags,
        metadata=None,
    )

with tifffile.TiffFile(r"F:\ruanjian\ai\app\src\test\resources\sample_rggb.dng") as tif:
    page = tif.pages[0]
    print("size", page.imagewidth, page.imagelength)
    for tag in page.tags.values():
        if tag.code in (259, 262, 258, 273, 279, 278, 33421, 33422, 50714, 50717, 50728, 34855, 33434, 33437, 271, 272, 306, 37386, 42036):
            print(tag.code, tag.name, tag.value)
