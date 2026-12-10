# 스토리 영어판 만들기: python3 tools/story_lang/build.py
# source.json(원문 목록, gen 스크립트로 다시 뽑을 수 있음) + en/<시작번호>.json(번역, 같은 순서) + 아래 EXTRA
# -> src/main/resources/rtshop_defaults/story_lang/en_us.json ("원문": "번역")
import json, glob, os, re, sys
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(os.path.dirname(here))
src = json.load(open(os.path.join(here, 'source.json'), encoding='utf-8'))
out = {"_help": "스토리 대사 영어판. 키 = 한국어 원문, 값 = 번역. 원문을 고치면 그 문장은 번역이 없어 한국어로 나간다. config/rtshop/story_lang/en_us.json 에 같은 형식으로 넣으면 덮어쓴다."}
n = 0
for f in sorted(glob.glob(os.path.join(here, 'en', '*.json')), key=lambda p: int(os.path.basename(p)[:-5])):
    start = int(os.path.basename(f)[:-5])
    tr = json.load(open(f, encoding='utf-8'))
    for i, t in enumerate(tr):
        out[src[start + i]] = t
        n += 1
ROLES = {"농작물 상인": "Crop Merchant", "잡화 상인": "General Merchant", "장비 상인": "Equipment Merchant", "레이드 상인": "Raid Merchant",
         "토지 상인": "Land Merchant", "출석 상점 주인": "Attendance Shopkeeper", "수산물 상인": "Fish Merchant", "티켓 판매원": "Ticket Seller",
         "식품 상인": "Food Merchant", "직업 안내인": "Job Guide", "식당 주인": "Restaurant Owner", "은행원": "Banker", "레이드 안내인": "Raid Guide"}
NAMES = {"한나": "Hanna", "오스카": "Oscar", "마르타": "Martha", "브람": "Bram", "피터": "Peter", "에드먼드": "Edmund", "세라": "Sera",
         "루시": "Lucy", "엘리": "Ellie", "그레고리": "Gregory", "알버트": "Albert", "발터": "Walter", "로렌초": "Lorenzo", "하루": "Haru"}
EXTRA = dict(ROLES)
for r, re_ in ROLES.items():
    for k, v in NAMES.items():
        EXTRA[r + " " + k] = re_ + " " + v
# 4.2.1: 전직 이름 (Promotion.NAMES — 직업 화면 · 가방의 직업 딱지 · 스킬 트리에 「블레이드 (검사)」 꼴로)
EXTRA.update({"블레이드": "Blade", "소드마스터": "Sword Master", "듀얼리스트": "Duelist", "파이터": "Fighter", "버서커": "Berserker", "디스트로이어": "Destroyer",
              "가디언": "Guardian", "팔라딘": "Paladin", "센티넬": "Sentinel", "헌터": "Hunter", "스나이퍼": "Sniper", "레인저": "Ranger",
              "소서러": "Sorcerer", "아크메이지": "Archmage", "세이지": "Sage"})
EXTRA.update({"장인": "Master"})   # 4.3.1: 생활 직업 Lv 30 = 「장인 농부」 (LifeMastery.displayName)
EXTRA.update({"행운 상인 럭키": "Lucky the Luck Merchant", "시청 서기 하루": "Haru the Town Clerk", "1장": "Chapter 1", "1장 중반": "mid Chapter 1",
              "2장": "Chapter 2", "3장": "Chapter 3", "4장": "Chapter 4"})
# 플레이어의 대답 (대화 상자의 선택지, "▷ " 로 시작)
REPLIES = {
    "셋째 줄은 왜 지워졌나요?": "Why was the third line erased?",
    "알겠어요. 장로님께 가져갈게요.": "All right. I'll take it to the Elder.",
    "회색 망토… 기억해 두겠습니다.": "A grey cloak… I'll remember that.",
    "뭐라고 쓰여 있죠?": "What does it say?",
    "세 끝… 모두 찾아보겠습니다.": "Three ends… I'll find every one of them.",
    "제가 정할게요.": "I'll decide.",
    "(마지막 줄을 소리 내어 읽는다)": "(You read the last line aloud.)",
    "이번엔 아무도 잃지 않을 거예요.": "This time, we won't lose anyone.",
    "약속할게요. 반드시 돌아올게요.": "I promise. I'll come back, no matter what.",
    "엘릭을 꼭 찾아 드릴게요.": "I'll find Elric for you.",
    "그 망토, 반드시 찾아내겠습니다.": "I will find that cloak, whatever it takes.",
    "…제가 정하겠습니다.": "…I'll make the choice.",
    "맡겨 주세요. 봉인은 저희가 살피겠습니다.": "Leave it to us. We'll look after the seals.",
    "대답은… 곧 들려 드리죠.": "My answer… you'll hear it soon.",
    "가요, 대장님.": "Let's go, Captain.",
    "때가 되면, 놓아준다…": "When the time comes, let go…",
    "엘릭도 분명 웃고 있을 거예요.": "I'm sure Elric is smiling too.",
    "언제든 불러 주세요, 대장님.": "Call me anytime, Captain.",
    "괜찮아요. 말해 줘서 고마워요.": "It's all right. Thank you for telling me.",
}
for k, v in REPLIES.items():
    EXTRA["▷ " + k] = "▷ " + v
# 4판(대개편)으로 다시 쓴 장: 퀘스트 ID 별 번역 (ch01_en.py) 을 story.json 의 원문과 짝짓는다. 원문이 같아도 새 번역이 이긴다.
import importlib.util
story = json.load(open(os.path.join(root, 'src/main/resources/rtshop_defaults/quests/story.json'), encoding='utf-8'))
byid = {x["id"]: x for x in story["quests"]}
PREFIX = {"ch01_en": ("story_0_", "story_1_"), "ch02_en": ("story_2_",), "scylla_en": ("hidden_scylla_",), "ch03_en": ("story_3_",), "ch04_en": ("story_4_",), "ch05_en": ("story_5_", "hidden_purple_ink", "hidden_illusioner_"),
          "hidden_jobs_en": ("hidden_jobs_", "hidden_forger_", "hidden_inspector_"), "first_flame_en": ("hidden_flame_",)}
for mod in ("ch01_en", "ch02_en", "ch03_en", "ch04_en", "ch05_en", "scylla_en", "hidden_jobs_en", "first_flame_en"):
    spec = importlib.util.spec_from_file_location(mod, os.path.join(here, mod + ".py"))
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    for qid, tr in m.EN.items():
        qd = byid[qid]
        for ko, en in zip((qd["title"], qd["intro"], qd["progress"], qd["done"]), tr):
            out[ko] = en
    missing = [i for i in byid if i.startswith(PREFIX[mod]) and i not in m.EN]
    if missing: print("번역 없는 퀘스트:", missing); sys.exit(1)
EXTRA.update({"지도 제작자 펠릭스": "Felix the Mapmaker", "대장장이 브람": "Bram the Smith", "서장 폭풍 뒤의 부두": "Prologue: The Dock After the Storm",
              "1장 잿불의 서약": "Chapter 1: The Ember Oath", "1장 곁이야기": "Chapter 1: Side Story", "2장 녹슨 맹세": "Chapter 2: The Rusted Vow", "3장 얼어붙은 바다의 항해일지": "Chapter 3: Logbook of the Frozen Sea", "어부 오스카": "Oscar the Fisherman", "4장 일곱 봉인": "Chapter 4: The Seven Seals", "종장 연대기의 마지막 장": "Finale: The Last Page of the Chronicle", "심지를 간다": "Change the wick", "이름표를 건다": "Hang the name tag", "배를 띄운다": "Launch the boat", "꽃을 놓는다": "Lay flowers", "얹는다": "Lay it on", "등불을 든다": "Hold up the lantern", "빵을 놓고 앉는다": "Set down the bread and sit", "등을 단다": "Hang the lamp", "탁본을 뜬다": "Take a rubbing", "이 층은 이야기가 부를 때만 열립니다. 무한 모드는 언제든 들어갈 수 있습니다.": "This floor opens only when the story calls for it. The endless mode is always open.", "불의 제단이 당신을 밀어낸다. 여섯 눈이 감기기 전에는 이 문이 열리지 않는다.": "The altar of fire pushes you away. This door will not open until six eyes have closed.", "숨은 이야기 거울 속의 연대기": "Hidden Story: The Chronicle in the Mirror", "숨은 이야기 마중 나간 사람": "Hidden Story: The One Who Went to Welcome",
              "숨은 이야기 고쳐 쓰는 손": "Hidden Story: The Hand That Rewrites", "숨은 이야기 지키는 눈": "Hidden Story: The Eye That Keeps", "숨은 이야기 덧쓴 줄": "Hidden Story: The Added Line",
              "은행원 그레고리": "Gregory the Banker", "숨은 이야기 최초의 불꽃": "Hidden Story: The First Flame"})
# 대화·읽을 물건·안내서·NPC 인사 (extract2.py 가 모은 source2.json 과 en2/p<시작번호>.py 의 번역을 같은 순서로 짝짓는다)
src2 = json.load(open(os.path.join(here, 'source2.json'), encoding='utf-8'))
n2 = 0
for f in sorted(glob.glob(os.path.join(here, 'en2', 'p*.py'))):
    spec = importlib.util.spec_from_file_location(os.path.basename(f)[:-3], f)
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    for i, tr in enumerate(m.EN):
        out.setdefault(src2[m.START + i], tr)
        n2 += 1
if n2 != len(src2):
    print("source2 의 번역 수가 원문과 다릅니다:", n2, len(src2)); sys.exit(1)
# 스토리의 남은 글 (extract3.py 가 모은 source3.json 과 en3/p<시작번호>.py). 번역이 끝난 데까지만 들어가고, 나머지는 한국어로 나간다.
p3 = os.path.join(here, 'source3.json')
src3 = json.load(open(p3, encoding='utf-8')) if os.path.exists(p3) else []
n3 = 0
for f in sorted(glob.glob(os.path.join(here, 'en3', 'p*.py'))):
    spec = importlib.util.spec_from_file_location(os.path.basename(f)[:-3], f)
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    if m.START != n3:
        print("en3 의 번역이 이어지지 않습니다:", os.path.basename(f), "START", m.START, "앞의 끝", n3); sys.exit(1)
    for i, tr in enumerate(m.EN):
        out.setdefault(src3[m.START + i], tr)
        n3 += 1
print("story lines (source3): %d / %d translated" % (n3, len(src3)))
# 설정 기본 문구 (extract4.py 가 자바 코드에서 모은 source4.json 과 en4/p<시작번호>.py): 레이드·주간 보상·보스 소개·결계·스킬라 단서·직업·무기 종류·세계 규칙
p4 = os.path.join(here, 'source4.json')
src4 = json.load(open(p4, encoding='utf-8')) if os.path.exists(p4) else []
n4 = 0
for f in sorted(glob.glob(os.path.join(here, 'en4', 'p*.py'))):
    spec = importlib.util.spec_from_file_location('en4_' + os.path.basename(f)[:-3], f)
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    if m.START != n4:
        print("en4 의 번역이 이어지지 않습니다:", os.path.basename(f), "START", m.START, "앞의 끝", n4); sys.exit(1)
    for i, tr in enumerate(m.EN):
        ko = src4[m.START + i]
        if ko.count('%s') != tr.count('%s'):
            print("en4: %s 의 수가 원문과 다릅니다:", ko, '=>', tr); sys.exit(1)
        out.setdefault(ko, tr)
        n4 += 1
if n4 != len(src4):
    print("source4 의 번역 수가 원문과 다릅니다:", n4, len(src4)); sys.exit(1)
for k, v in EXTRA.items():
    out.setdefault(k, v)
for qd in story["quests"]:
    mm = re.match(r"^(.*) (\(\d+/\d+\))$", qd.get("chain", ""))
    if mm and qd["chain"] not in out and mm.group(1) in out:
        out[qd["chain"]] = out[mm.group(1)] + " " + mm.group(2)
if n != len(src):
    print("번역 수가 원문과 다릅니다:", n, len(src)); sys.exit(1)
dst = os.path.join(root, 'src/main/resources/rtshop_defaults/story_lang/en_us.json')
os.makedirs(os.path.dirname(dst), exist_ok=True)
json.dump(out, open(dst, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print("en_us:", len(out) - 1, "entries ->", dst)
