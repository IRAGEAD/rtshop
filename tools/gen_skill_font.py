#!/usr/bin/env python3
"""4.1.1 매끈한 글꼴 (사용자 12-08 19:12 「글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」, 글꼴 답 「프리텐다드」).
python3 tools/gen_skill_font.py <프리텐다드 폴더>
  <폴더>: Pretendard-Regular.ttf · Pretendard-SemiBold.ttf · LICENSE.txt (npm pack pretendard@1.3.9 → package/dist/public/static/alternative/ · package/dist/LICENSE.txt)
결과 (src/main/resources/assets/rtshop/font/):
  rtshop_clean_regular.ttf · rtshop_clean_bold.ttf — 프리텐다드를 줄이고(쓰는 글자만) 이름을 바꾼 것 (SIL OFL 1.1: 고친 글꼴은 「Pretendard」 이름을 쓰지 않는다) · rtshop_clean_OFL.txt
  clean/<크기>_<r|b>_<배율>.json — 크기 big(9.5) · body(8) · small(6.5) em, 배율 1~6 (oversample = GUI 크기 → 화면 픽셀과 1:1 로 또렷하게).
    없는 글자는 마인크래프트 기본 글꼴로 (reference, 1.20 부터).
줄이는 글자: 라틴 · 문장 부호 · 화살표 · 도형 · 한글 자모 · KS X 1001 한글 2,350자 + 이 저장소의 글(언어 파일 · 이야기 · 퀘스트)에 나오는 모든 한글.
"""
import glob, json, os, sys
from fontTools import subset
from fontTools.ttLib import TTFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'rtshop', 'font')
# em, 아래로 민 칸. 마인크래프트는 ttf 의 shift 를 두 번 더하고 (글자 그림 상자 + 자리) 글자를 (줄 위 + 올림선 + 2 × shift − 3) 에 찍는다 (BakedGlyph 의 up − 3).
# 12-08 화면 시험 410_skill_tree 에서 잼: shift 0 이면 약 2.9 칸 위, shift 3 이면 약 3 칸 아래 → 1.5 로 바탕선이 줄 위에서 올림선 높이에.
# body 는 0.1 더 (게임 글꼴처럼 바탕선이 줄 위에서 7.8 칸).
SIZES = {'big': (9.5, 1.5), 'body': (8.0, 1.6), 'small': (6.5, 1.5)}
SCALES = range(1, 7)
FAMILY = 'RTShop Clean'


def wanted():
    cps = set(range(0x20, 0x7F)) | set(range(0xA0, 0x100)) | set(range(0x2010, 0x2028)) | set(range(0x2030, 0x2050))
    cps |= set(range(0x2190, 0x21FF)) | {0x2212, 0x221E, 0x2248, 0x2264, 0x2265} | set(range(0x2460, 0x24FF)) | set(range(0x25A0, 0x2600))
    cps |= set(range(0x2600, 0x27C0)) | set(range(0x3000, 0x3040)) | set(range(0x3130, 0x3190)) | set(range(0xFF01, 0xFF5F))
    for hi in range(0xB0, 0xC9):              # KS X 1001 한글 2,350자 (EUC-KR B0A1 ~ C8FE)
        for lo in range(0xA1, 0xFF):
            try:
                cps.add(ord(bytes([hi, lo]).decode('euc-kr')))
            except UnicodeDecodeError:
                pass
    res = os.path.join(ROOT, 'src', 'main', 'resources')
    for path in glob.glob(os.path.join(res, '**', '*.json'), recursive=True):
        try:
            text = open(path, encoding='utf-8').read()
        except (UnicodeDecodeError, OSError):
            continue
        cps |= {ord(ch) for ch in text if 0xAC00 <= ord(ch) <= 0xD7A3 or 0x3130 <= ord(ch) < 0x3190}
    return cps


def build(src, dst, weight_name, cps):
    font = TTFont(src)
    have = set(font.getBestCmap().keys())
    opts = subset.Options()
    opts.layout_features = []                 # 마인크래프트(STB)는 GSUB · GPOS 를 쓰지 않는다
    opts.hinting = False
    opts.drop_tables += ['GSUB', 'GPOS', 'GDEF', 'DSIG', 'STAT']
    opts.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]
    opts.notdef_outline = True
    sub = subset.Subsetter(opts)
    sub.populate(unicodes=sorted(cps & have))
    sub.subset(font)
    ps = FAMILY.replace(' ', '') + '-' + weight_name
    for rec in font['name'].names:
        if rec.nameID in (1, 16):
            rec.string = FAMILY
        elif rec.nameID in (2, 17):
            rec.string = weight_name
        elif rec.nameID == 3:
            rec.string = '1.0;' + ps
        elif rec.nameID == 4:
            rec.string = FAMILY + ' ' + weight_name
        elif rec.nameID == 6:
            rec.string = ps
        elif rec.nameID == 5:
            rec.string = 'Version 1.0 (subset of Pretendard 1.3.9 for RT Shop)'
    font.save(dst)
    return len(sub.unicodes_requested), os.path.getsize(dst)


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fonts/pick'
    os.makedirs(os.path.join(OUT, 'clean'), exist_ok=True)
    cps = wanted()
    for weight, name in (('Regular', 'regular'), ('SemiBold', 'bold')):
        n, size = build(os.path.join(src, 'Pretendard-%s.ttf' % weight), os.path.join(OUT, 'rtshop_clean_%s.ttf' % name), 'Bold' if name == 'bold' else 'Regular', cps)
        print(name, n, 'glyphs requested,', size, 'bytes')
    lic = open(os.path.join(src, 'LICENSE.txt'), encoding='utf-8').read()
    head = ('RTShop Clean (rtshop_clean_regular.ttf · rtshop_clean_bold.ttf) is a Modified Version of Pretendard 1.3.9\n'
            '(Regular · SemiBold): subset to the characters RT Shop shows and renamed, as the SIL Open Font License 1.1 asks.\n'
            'Thanks to Kil Hyung-jin and the Pretendard contributors.\n\n')
    open(os.path.join(OUT, 'rtshop_clean_OFL.txt'), 'w', encoding='utf-8').write(head + lic)
    probe = TTFont(os.path.join(OUT, 'rtshop_clean_regular.ttf'))
    asc, desc, upm = probe['hhea'].ascent, probe['hhea'].descent, probe['head'].unitsPerEm
    k = (asc - desc) / upm                    # 마인크래프트 size = 올림선 ~ 내림선 높이 (stbtt_ScaleForPixelHeight)
    for key, (em, dy) in SIZES.items():
        for wgt in ('r', 'b'):
            for s in SCALES:
                data = {'providers': [
                    {'type': 'ttf', 'file': 'rtshop:rtshop_clean_%s.ttf' % ('bold' if wgt == 'b' else 'regular'), 'size': round(em * k, 3), 'oversample': float(s), 'shift': [0.0, dy], 'skip': ''},
                    {'type': 'reference', 'id': 'minecraft:include/space'},
                    {'type': 'reference', 'id': 'minecraft:include/default'},
                    {'type': 'reference', 'id': 'minecraft:include/unifont'}]}
                json.dump(data, open(os.path.join(OUT, 'clean', '%s_%s_%d.json' % (key, wgt, s)), 'w', encoding='utf-8'), indent=1)
    print('fonts:', len(SIZES) * 2 * len(SCALES), 'k=%.4f' % k)


if __name__ == '__main__':
    main()
