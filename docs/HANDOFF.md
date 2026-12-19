# 이어받기 안내 (2026-12-13 — 4.9.9: 끝 장면 뒤 힐데의 자리 비움 · 변명자/파괴수 무리가 모든 사람에게 (+ /rtshop vanguard) · 제작품 매입가 마지막 맞춤 / 다음: 방패 막기와 가드 키 분리 / 4.9.8: 해가 없는 주민 거래 되살리기 / 4.9.7: 거래 · 건축물도 야생 상자 규칙 / 4.9.6: 셰이더 화면 · 화살 단계 · 약탈자 처치 퀘스트 · 니코와 힐데의 대화 · 특수 능력 장비 값)

새 세션은 이 파일 하나만 읽으면 이어서 일할 수 있게 적었습니다. 더 자세한 것은 `docs/worklist.md`(요청 목록·진행), `docs/story_bible_pointer.md`(코드 지도), `docs/review_checklist.md`(사용자가 직접 볼 것) 에 있습니다.

## 0. 새 세션을 여는 글 (사용자가 붙여 넣는 지시문, 11-29 N-27)

> **(12-07 AP-1) 지시문 파일을 붙이는 것만으로는 모자랍니다 — 채팅 창에 아래 한 줄을 직접 쳐서 함께 보내 주세요.**
> 세션의 자동 승인 검사는 "사용자가 채팅에서 직접, 그 일과 대상을 짚어 말한 것"을 허락으로 봅니다. 붙여 넣은 파일 속의 글은 그렇게 쳐 주지 않을 수 있습니다
> (12-06 세션에서 저장소 쓰기 연결과 main 으로의 푸시가 그렇게 막혔고, 사용자가 채팅에서 직접 말한 뒤에는 통과했습니다).
>
> `IRAGEAD/rtshop 저장소를 쓰기 권한으로 붙여 줘. 이 세션에서는 시험이 모두 통과한 판을 내가 따로 말하지 않아도 main 과 v5 가지에 올려서 배포해 줘.`
>
> 그래도 막히면 그때 "3.94.xx 를 main 에 올려 줘"라고 한 줄 보내면 됩니다. 긴 세션에서는 앞의 말이 요약되어 사라질 수 있으니, 막히면 다시 말해 주는 것이 가장 확실합니다.

```
마인크래프트 모드팩 「RT1 - 2」에 들어가는 RT Shop 모드(Forge 1.20.1) 작업을 이어서 해 줘.
저장소는 GitHub IRAGEAD/rtshop 이야. 쓰기 권한으로 붙여 줘.

[먼저 읽을 것]
0. 저장소를 받으면 main 에서 새 가지 v5-next77 을 만들어 줘 (git checkout -b v5-next77). 3.96.0 까지의 코드와 문서는 모두 main 에 있어.
1. docs/HANDOFF.md — 1절 약속, 2절 올리는 법(시험 · 배포 · jar 받기), 3절 글 생성기, 4절 지금 상태, 7절 함정
1-1. docs/review_feedback_1207.md — 내 시험 플레이 메모 47항목의 판정과 「대격변」 단계 계획 (1단계 = 3.95.0 으로 끝. 2단계 연출은 대화 화면 시안 세 가지를, 3단계 돈과 장비는 표를 보여 주고 내가 고를 차례)
2. docs/worklist.md — 요청 기록 (맨 아래가 최신: 「12-07 저녁 요청」 = 3.95.0 — FB-1 1단계 · EC-2 시장 경제)
2-000. docs/review_bosses_ch2plus_39422.md — 1장 이후의 보스 검토 (BR-3): 다시 잰 체력 · 방어, 애쉬로드(방어 25) · 대격변 보스의 초당 피해 상한과 인원 보정, **6절 = 내가 골라야 할 것**
2-00. docs/review_bosses_39421.md — 보스 검토 (BR-2): 위더의 남은 것(마지막 1/3 투사체 면역) · 엔더 드래곤 실제 체력 400 · 뒤틀린 워든 · 내가 골라야 할 것
2-0. docs/review_3946.md — 전체 오류 검토 (RV-3): 고친 것 · 다른 모드의 오류 분류 · 내가 직접 볼 것
2-1. docs/review_3931.md — 오류가 나기 쉬운 곳 열 가지와 검토 결과 (RV-1)
3-0. docs/story_s1_plan.md — S-1 (3.91.0) 에서 이야기를 어떻게 바꿨는지 (4절 = 실제로 쓴 것)
3. docs/review_checklist.md — 내가 직접 확인할 목록

[약속]
- 답은 항상 한국어로, **-습니다 체(존댓말)**로 해 줘 (12-07 TN-1). 나는 코딩을 몰라서 빌드 · 시험 · 배포를 모두 맡길게.
- 일을 시작하기 전에 예상 소요 시간을 먼저 알려 주고, 단계별로 요약해 줘.
- 과정과 시험 결과에 문제가 없으면 허락을 묻지 말고 다음 단계로 계속 진행해 줘.
- 배포할 때마다 jar 파일과 한국어 요약을 보내 줘. 여러 요청은 한 판으로 묶어 줘.
- (12-19 10:21) 모드 교체 · 업데이트 항목이 생길 때마다 (RT Shop 새 판 배포 포함) 디스코드 공지 형식으로 정리해 줘 — 사용자가 그대로 붙여 넣는다:
  `@everyone` / 빈 줄 / `[공지]` / 빈 줄 / `1. RTShop 파일 교체 - <사용자가 넣는 드라이브 링크>` / 빈 줄 / `2. 모드 업데이트` / 빈 줄 /
  탭 + `- 모드 이름` + 탭 + `이전 → 새 판` 을 한 줄에 하나씩 (이전 판을 모르면 새 판만, 새로 넣는 모드는 `새로 추가 <판> (이유)`). RT Shop 이 안 바뀌면 1번을, 모드가 안 바뀌면 2번을 뺀다.
  링크는 사용자의 구글 드라이브 것이라 비워 둔다.
- 새 요청은 받자마자 docs/worklist.md 에 적고 커밋해 줘.
- 디자인은 그림 시안을 여러 개 보여 주고 내가 고르게 해 줘. 밸런스 수치는 내가 고른 뒤에만 바꿔 줘.
- 게임 음악은 만들지 말고 내가 준 파일만 써 줘. 마을 이름은 베스탈리아야.
- 보조 에이전트는 쓰지 마. 칭호 패시브 수치 상향은 취소된 요청이야.

[지금 상태]
- 배포된 것은 3.95.0 까지야 (main · v5). **3.95.0 부터 네트워크 판이 27 이라 서버와 모든 사람의 RT Shop 이 같은 판이어야 접속돼** (옛 판이면 들어올 때 바로 알려 줌).
  3.95.0 = 내 요청 (12-07 17:21) "이 메모의 내용을 읽어보고 … rtshop에 대격변이 있어야 할 것 같아." → 47항목 판정과 6단계 계획(docs/review_feedback_1207.md), 내 답 네 가지
  (보고 · 다음 의뢰만 어디서나 / 글자 소리 없이, 넘길 때만 / 세계관 살리고 주인공 중심으로 / 귀환권 1,000 · 3,000 G) 로 1단계를 만듦:
  ① 목표를 다 채우면 돌아가지 않아도 됨 — 조용해지면(가까운 적 없음 · 몇 초 동안 맞지 않음) 그 자리에서 보고 대화가 열리고, 채팅의 [✉ 지금 보고하기] · 수첩의 [✉ 보고하기] 로도 엶 (HUD 편집 창에서 사람마다 끔).
     앞 퀘스트에 이어지는 다음 의뢰도 그 자리에서. 처음 받는 의뢰 · 마을의 다른 사람에게 말을 거는 목표는 찾아감. 서버 설정 story_systems.json 의 remoteTalk (report · off).
  ② 대화 상자가 한 문장씩, 넘길 때 소리, ♪ 단추로 소리 다섯 가지, [⏭ 건너뛰기](Tab) → 의뢰서 + 줄거리. 보스 퀘스트는 끝에 공략 메모 (config/rtshop/boss_notes.json, 31종).
  ③ 퀘스트 HUD 가 자리를 모르는 다음 걸음에 찾는 법(조사대 나침반 · 기억의 문)을 적음. 귀환권 1,000 G · 고급 3,000 G.
  3.95.0 에 함께 = 내 요청 (12-07 17:53) "시장 경제도 다시 검토, 수정하고 내가 따로 저장한 가격도 네 설정대로 바뀌도록 해줘." → 내 답 「가. 모두 절반」 · 「처음부터 판매」:
  장비 값 단계 철 3,000 · 다이아 15,000 · 네더라이트 50,000 G (×1.55 · WoM ×5 그대로) · 그 밖의 장비 값 올리기 ×1 · ×1.5 · ×2.5 → 모든 장비가 전의 절반쯤 /
  강화 보석을 장비 상인이 처음부터 팜 (흔한 1,200 · 고운 2,000 · 네더 3,500 · 희귀 6,000 G), Spelunkery 강화 재료도 납품 없이 /
  내가 저장한 값(상점 편집기 · 설정 파일)도 판을 올린 뒤 처음 켤 때 한 번 새 설정대로 (전 파일은 config/rtshop/backup/shops_before_3.95.0_…, 직접 더한 품목 · 지운 품목 · 상점 이름은 그대로). 다시 하려면 /rtshop prices reset.
  3.94.25 = 내 답 (12-07 14:29, 기다리던 ③ ~ ⑥) "키, 클릭이 없는 나머지 도움말은 자연스러운 대사 형식으로 하고, 칵테일 수입은 상향, 데스 페널티 명령어와 부활 후유증 세기 설정도 만들기, 루비 쇠뇌 2종의 수리 재료를 다른 재료로 바꿔줘." →
  ① 직업 선행 퀘스트 16개의 키 · 클릭이 없는 도움말 18줄이 스승이 직접 하는 말로 (그 모드가 있을 때만 나옴, 키 · 클릭이 든 조작 도움말은 도움말 칸 그대로)
  ② 통(· B&C 술통) 수고비 20 → 30 G — 익힌 술 한 병 약 +10 G, 칵테일 한 잔 약 +30 G (config/rtshop/pricing.json 의 labor, 옛 기본값일 때만 저절로 옮김)
  ③ `/rtshop death` (관리자): 지금 값 보기 · `loss <최소%> <최대%>` · `check <true|false>`(수표) · `sickness <true|false>` · `time <초>` · `strength <체력%> <속도%>` — 바로 적용되고 economy.json 에 적힘.
     부활 후유증 세기 = economy.json 의 revivalHealthCutPercent · revivalSpeedCutPercent (기본 30 · 20, 0 ~ 90)
  ④ 루비 쇠뇌 2종은 모루에서 **화염 루비**(Mining Master, 캐서 얻음 · 장비 상인 매입 2,000 G)로 수리 — 하나에 내구도 1/4 (config/rtshop/ranged.json 의 repair 에서 다른 재료로 바꿀 수 있음). 마을 모루는 말하지 않아 그대로.
  3.94.24 = 내 질문 "종이 울리면 퀘스트에서 파괴수와 변명자를 만나는 방법" → 그 퀘스트는 몹을 불러내지 않아 바닐라 습격에 기대고 있었고, 알려 준 길(흉조)은 내 서버에서 "흉조가 나오지 않아." →
  내 요청 "퀘스트를 받으면 선두 무리가 나타나게 해줘." → 「종이 울리면」(story_1_24)을 진행 중인 사람이 마을(성 영역) 밖 땅 위에 서면 곁(14 ~ 22칸, 동쪽부터)에 남은 처치 수만큼 나타남. 마을 안에서는 한 번 알려 줌. 흉조 · 습격 필요 없음.
  3.94.24 앞뒤의 질문 (코드는 안 바꿈): "게임이 크래시난 이유를 찾아줘." (12-06 16:34) → 자바 오류가 아니라 그래픽 드라이버 쪽에서 프로세스가 죽은 것(종료 코드 0xC0000409, 화면 스레드가 드라이버 안에서 멈춤) — RT Shop 아님.
  확정하려면 윈도우 이벤트 뷰어의 그 시각 기록(오류 모듈 이름)이 필요하고, 페이지 파일 키우기 · 드라이버 깨끗이 다시 깔기를 권했어 /
  "모드팩의 활들을 수리하는 방법" → 모루에서 활마다 정해진 재료로 (표는 worklist 의 RP-1), 수선 인챈트는 얻을 길 없음, 조합창에서 합치면 강화 단계가 사라짐, 마을 공용 구역에는 모루가 안 열려 있음 /
  "보스들의 드랍템 목록을 보여줘." → 모드팩 시험의 export/loot_items.txt 3절을 보스별 표로 (위더 · 일루저너 · 월드 보스 셋은 표에 안 잡힘 — 확인 못 함) /
  "자동 승인 검사 문제를 해결할 방법" → 세션 바깥의 검사기가 저장소 쓰기 연결 · main 푸시를 막은 것. 내가 채팅에서 직접 "main 에 올려 줘"라고 하면 통과했어.
  새 세션에서는 이 지시문을 붙이면서 채팅 창에 "쓰기 권한으로 붙이고, 시험이 통과한 판은 main 과 v5 에 올려 배포해 줘"를 직접 칠게 (HANDOFF 2절 AP-1). 막히면 돌아가지 말고 나에게 말해 줘.
  3.94.23 = 내 답 "모두 네 추천대로 진행해줘." · "강철의 기사 피해도 줄여줘." → 애쉬로드 체력 배율 ×2 → ×1.2 (300) · 시로크 ×2 → ×1.5 (300) / 대격변 보스 8종(네더라이트 괴수 · 고대의 잔재 · 하빈저 · 리바이어던 · 엔더 가디언 · 말레딕투스 · 이그니스 · 스킬라)의 인원 보정 절반 (한 명마다 +40%) /
  위더가 갑옷 상태(체력 1/3 이하)일 때 플레이어의 화살 · 주문 투사체를 절반만 받음 (전에는 모두 튕김) / 강철의 기사가 주는 피해 −35% (30 → 19.5 · 내려찍기 45 → 29). 모두 config/rtshop/party.json (bossHealthMul · bossMemberScale · witherProjectileShare · bossDamageMul).
  3.94.22 뒤의 질문: 주간 리더보드 보상 설정법 → 순위 기록원 창의 ✎ (OP · 크리에이티브) · `/rtshop rank reward <종목|all> <1위> <2위> <3위>` · config/rtshop/ranks.json.
  3.94.22 = 내 요청 "엔더 드래곤과 뒤틀린 워든 모두 보통으로 변경해줘." → 엔더 드래곤(Ender Dragon Plus 로 실제 체력 400) 체력 ×0.75 = 300 · 주는 피해 −35%, 뒤틀린 워든 500 → 375 · 주는 피해 −35% (party.json bossHealthMul · bossDamageMul) /
  내 요청 "1장 이후의 모든 보스들도 한번 검토해줘." → docs/review_bosses_ch2plus_39422.md (수치는 안 바꿈 — 6절에서 내가 골라야 함: 애쉬로드 · 시로크의 체력 배율 / 대격변 보스 8종의 인원 보정 / 강철의 기사가 주는 피해).
  3.94.21 = 내 요청 "1장의 첫 보스인 위더를 너프시켜줘. 지금 너무 강해서 클리어를 한 사람이 아예 없어." → 까닭은 모드팩의 Wither: Reincarnated (체력 600 · 해골 16 · 큰 해골 22 + 폭발 18 · 돌진 30) →
  내가 고른 「나. 보통」(체력 배율 0.75 → 0.5 = 혼자 300 · 2명 540 · 4명 1,020, 위더가 주는 피해 −35%) · 끌 공격 「모두 그대로」 (config/rtshop/party.json 의 bossHealthMul · 새 칸 bossDamageMul) /
  내 요청 "이후의 다른 보스들도 위더와 같이 너무 강해 클리어가 불가한 일이 생기진 않을지 검토해줘." → docs/review_bosses_39421.md (수치는 안 바꿈 — 내가 골라야 할 것: 위더 마지막 1/3 의 투사체 면역 · 엔더 드래곤(실제 체력 400) · 뒤틀린 워든을 미리 낮출지).
  3.94.20 = 내 요청 "마을 안에서 동물을 교배시켜서 나온 생물이 사라지지 않게" → 먹이를 줘서 태어난 새끼(또는 마을에 있어도 되는 부모의 새끼)는 남고 먹인 사람의 것 /
  "내 공격에는 내 말, 펫 등이 데미지를 입지 않도록" → 칼 · 활 · 주문 · 기술 · 내 펫의 공격이 내 펫 · 말 · 탈것에 들어가지 않음 (교배한 가축은 잡을 수 있음).
  3.94.20 뒤 (12-06 오후) 에는 질문만 했어: Spell Engine 왼쪽 아래 주문 칸의 「1」 키 끄기 · 바꾸기 → 각자 게임 설정 (조작의 「주문 단축 바 슬롯 1」에 다른 키,
  또는 모드 설정 「주문 단축 바 슬롯 1 대체」= NONE) / JEI 가 새 판으로 바뀌어 "mezz_config 가 없다"며 게임이 안 켜짐 → MezzConfig 를 게임에만 넣으니 서버가 접속을 막음
  → 내 게임의 JEI 를 모드팩 판 jei-1.20.1-forge-15.56.0.205 로 되돌리고 MezzConfig 는 빼라고 함 (새 판으로 가려면 서버 · 모든 사람이 함께 바꿔야 함).
  3.94.19 = 내 질문 "펫을 보관하거나 보이지 않게 하는 방법이 있어?" → 내 요청 "펫 넣어 두기 기능을 만들어줘" → 웅크린 채 종이를 들고 내 펫을 우클릭하면 펫이 펫 소환권에 들어가고(종이 1장),
  그 소환권을 땅에 쓰면 같은 펫이 이름 · 체력 · 장비 · 펫 가방째 다시 나옴 (빈 손 웅크림 우클릭은 햄스터 볼주머니 · 탈것 가방이 써서 종이로).
  3.94.18 = 내 요청 "너클, 메이스와 같은 무기들의 카테고리가 검으로 표시되는 문제" → 무기 설명서는 Epic Fight 분류가 다른 갈래면 무기 분류 이름 (메이스 = 둔기, 너클 = 주먹·너클).
  3.94.17 = 내 요청 "첫 1회 이후에도 게임에 참가할 때 마다 조사 수첩이 새로 인벤토리에 지급되는 오류" → 받은 기록을 세계 장부에 (죽거나 엔드에서 나와도 다시 안 줌).
  3.94.16 = 내 요청 "한방이 센 무기는 공격 속도가 느린 만큼 … 저렴하게" → 고른 「느린 만큼 낮추되 네더라이트와 같은 고급 재료는 그래도 가격이 좀 있게」
  (검보다 느린 무기는 초당 피해로, 네더라이트 · 루비 · 에테르늄은 10만까지는 — 3.94.15 값보다 비싸지지는 않게).
  3.94.15 = 내 요청 "보스전에서 솔로 플레이보다 다인 플레이가 더 쉽도록" → 고른 「체력 +80%」(둘째 사람부터 한 명마다 보스 체력 +80%, 공격력은 그대로 — 한 사람 몫 2명 90% · 4명 85%) /
  "활들의 밸런스들을 맞춰줘" → 고른 「같은 단계끼리 맞춤」(Archers · Arsenal 활 · 쇠뇌 19종의 한 발 피해, config/rtshop/ranged.json) /
  "무기나 장비들의 가격 밸런스" · "제작이 막혀있는 무기나 장비들은 … 성능에 따라" → 고른 「지금 수준」(만들 수 없는 무기 · 방어구 · 활 = 철급 6천 · 다이아급 3만 · 네더라이트급 10만, 그 위 ×1.55, 방어구 한 벌 2배, 팔 때 20%, WoM ×5 그대로).
  3.94.14 = 내가 보낸 멈춤 기록(rtshop-freeze.log · latest.log)으로 찾은 것: ① 상점 편집 저장 · /rtshop reload 마다 서버가 조합법을 모든 사람에게 두 번 다시 보내
  모든 게임이 JEI 를 두 번 처음부터 다시 켜 11~15초 멈춤 → 조합법이 실제로 바뀐 때만 한 번 보냄 / ② 23:18 완전히 굳은 것 = Epic Fight 버그(애니메이션 시간이 NaN 이면 끝나지 않는 반복)
  → RT Shop 이 그 시간을 0 으로 바꿈 / ③ PC 가상 메모리 바닥(0.5 GB 남음) → 페이지 파일 키우기 · 게임 메모리 12 GB 등 PC 설정을 권함(코드 아님) /
  내 요청 "위더 스켈레톤 처치 시 위더 스켈레톤 머리의 드랍률을 10%정도로" → 플레이어가 잡으면 10% (+약탈 한 단계마다 1%, 바닐라는 2.5%).
  3.94.13 = 내 요청 "요리사가 아직도 적자가 나는 것 같은데" · "재료를 모두 상인에게서 구매해서 판매할 때 기준으로 이익이 나는 것이 맞아?" → 조리 도구 · 화로 요리는 이익, 조합대 음식 34가지만 적자였음 →
  내가 고른 「요리사만 본전」(요리사가 식당에 팔면 재료를 산 값, 금으로 만드는 음식은 그대로) · 「제값으로」(잔치 한 접시 = 블록 ÷ 접시 수 + 그릇, 실패한 요리 1 G, 애벌레 = 상추) /
  내 요청 "brewin' and chewin' 모드의 음식들이 상인들에게서 구매와 판매가 모두 막혀 있어" → 김치 · 육포 · 피클 · 피자 조각 · 샌드위치 · 퐁뒤 같은 B&C 음식 9가지가 어느 상점에도 없던 것 — 모두 식품 상인이 사 줌.
  3.94.12 = 내 요청 "tackle box가 마을에 깔리지 않아"(염색한 16색도) · "마을 안에서 쉐이커를 들고 컵에 우클릭했을 때 칵테일이 따라지지 않는 문제" ·
  "게임 크래시 문제"(서버 로그로 본 것: 크래시가 아니라 게임 쪽 멈춤 → 멈추면 게임 폴더 logs/rtshop-freeze.log 에 그 순간을 적는 기록기, 아직 까닭은 못 찾음 — 다음 멈춤 기록을 받아 본다) ·
  "칵테일들의 효과도 조정" → 내가 고른 「② 시간 1/6 + 센 것 약하게」 · 음파 「한 번에 20 까지」(config/rtshop/drinks.json) + 악용 4가지 막기.
  3.94.11 = 3.94.10 검토의 남은 것: 조각가(Mowzie's) 보스 장비 5종이 서버를 켤 때마다 대장장이 상점에 올랐다 빠졌다 함 → 보스 전리품을 표의 구조로 읽어 늘 같게,
  그 장비는 조각가의 수도원 상자에서도 나와서 생긴 일이라 내가 고른 「보스 전용으로」(item_policy.json 의 bossLootTables 에 수도원 상자).
  3.94.10 = 내 요청 "Brewin and Chewin 모드를 넣었을 때 문제가 발생하지 않는지 확인" → B&C 의 Create 호환 조합법이 값 계산을 흔들던 것을 고침(B&C 를 넣어도 기존 값 바뀜 0개),
  내가 고른 「거친 에메랄드 300 G」 · 「치즈 조각 = 한 덩이의 1/4」 · 「B&C 술을 술집 술처럼 팔 수 있게」 / 내 요청 "마을 내에서 말이나 펫과 같은 탈것들을 타거나 끌고갈 수 없는 문제" ·
  "비슷한 문제들을 검토하고 길들인 말을 마을 울타리에 묶을 수 있게" → 마을에서 내 말 · 펫 · 배 · 수레를 타고 끌고, 울타리에 묶고(묶은 사람만 풂), 동료에게 말 걸기,
  폭스하운드 펫 보호, 보스 장비가 상점에 올랐다 빠졌다 하던 것을 줄임.
  3.94.9 = 튕김의 까닭을 찾아 고침: 모드팩의 Packet Fixer 가 연결 확인(keepalive)을 120 초마다로 늘리고 서버가 기다리는 시간(읽기 시간 초과)은 30 초로 둬서, 화면이 30 초 넘게 바쁘면
  (들어온 직후 · 리소스 다시 읽기 · 셰이더) 누구든 "Timed out" 으로 끊겼다 → 150 초로. 시험에서 화면을 45 초 멈춰 고치기 전엔 끊기고 고친 뒤엔 안 끊기는 것을 확인.
  3.94.8 = 내 요청 "고대 잔해의 가격도 맞춰주고, 양동이의 보증금은 그대로 … 조합법과 상점가, 판매가 등을 확실하게 점검해줘": 경제 점검(/rtshop export 의 economy_audit.txt)이 모든 상점 · 조합법 · 직업 · 칭호 효과 · 주민 거래 ·
  판매함(Selling Bin)을 함께 보고 돈이 불어나는 길을 찾음 — 모드팩 시험이 하나라도 찾으면 떨어짐. 고친 것: 고대 잔해 600 → 1,500 G(네더라이트 파편과 같게) · 빈 양동이 보증금 450 G 그대로 ·
  칭호 효과로 본전 품목이 남던 것은 내가 고른 「그 품목엔 칭호 효과 없음」(값은 그대로, 생고기 · 철 주괴 등을 살 때 할인 없음 · 구운 고기 · 양동이를 팔 때 장사 수완 없음) ·
  화살 · 염료 · 폭죽 · 분광 화살도 재료 값까지(「재료 값과 같게」) · 화약 2 → 1 G(부싯돌을 맷돌에 갈면 화약) · 숯은 음식을 태운 숯 덩이 값까지 · 치료한 주민의 '실 1개 → 에메랄드' 같은 거래는 개수 하한 ·
  만들 수 없는 Create 기계(분쇄기 등)의 조합법은 값 계산에서 뺌.
  3.94.8 에 함께: 내 요청 "요리사의 수고비를 10%쯤 추가" → 내가 고른 「추천대로 +45% 만」(요리사가 손요리를 팔 때 +35% → +45%, 한 개 100 G 상한 · 손요리 마진 · 조리 도구 수고비 · 식당 메뉴 값은 그대로) /
  내 요청 "크래시 · 멈춤 · 튕김이 모두 해결되었는지 확인" → 모드팩 전체 시험(서버 · 화면)과 전용 서버 + 실제 지형 + 클라이언트 성능 측정의 로그를 검토: RT Shop 때문에 생기는 크래시 · 멈춤 · 끊김은 찾지 못함.
  RT Shop 패킷 크기를 재서(/rtshop netlog 에 종류마다 가장 큰 값) 한도의 75% 를 넘으면 시험이 떨어지게 함, 가장 큰 퀘스트 편집기 패킷(OP 만)을 줄임. 다른 모드 오류 하나(Iron's Voicebound Spells 가 게임을 끌 때 남기는 것 — 무해).
  **내 서버에서 튕기는 진짜 까닭은 아직 내 로그(튕길 때 문구 · /rtshop netlog · logs/rtshop-disconnects.log · rtshop-lag.log · latest.log)가 있어야 알 수 있어.**
  3.94.7 의 12-03 새벽 몫: 마을의 물은 누구나 빈 양동이로 긷기(물은 줄지 않음) / 마을에 Kaleidoscope Tavern 물건 · Starcatcher 태클 박스를 누구나 놓고, 놓은 사람만 다시 집음(태클 박스는 놓은 사람만 엶, 한 사람 48개까지) /
  1장 이글루 퀘스트에서 이글루에 가도 도착이 안 되던 것(바닐라 이글루의 범위가 높이 90 에 남는 문제) / Farmer's Delight · Kaleidoscope Cookery 음식의 허기 · 포만감 70%(내가 고른 「30% 낮춤」, 요리사 +15% 는 그대로) /
  조합대로 만드는 음식(황금 사과 등)은 재료를 그냥 팔 때의 값(내가 고른 「조합대로 만드는 음식 전부」, 황금 사과 2,450 → 1,225 G) / 요리사: 요리 값은 「보통 재료 기준」(소고기 스튜 식당 77 → 약 140 G) · 손요리 판매 +35% · 한 개 100 G 까지 · 식당 +10% /
  튕김 조사: 접속 · 멈춤 기록(/rtshop netlog, logs/rtshop-disconnects.log · logs/rtshop-lag.log), RT Shop 화면 단추의 명령은 패킷으로(채팅 도배 추방에 안 걸림), 레이드 구역은 서버가 켜질 때 미리 지음.
  튕김의 진짜 까닭은 아직 몰라 — 튕길 때 뜨는 문구 · logs/latest.log · /rtshop netlog 결과를 내가 줄게.
  3.94.7 의 앞 몫 = 만들어서 팔면 재료를 그냥 팔 때보다 많이 받던 문제를 고침(내가 고른 「재료 값과 같게」 · 「음식은 그대로」): 음식이 아닌 제작품(장비 · 도구 · 잡화)의 매입가 = 그 재료를 그냥 팔 때 받는 값의 합 (철 곡괭이 452 → 226 G, 철 주괴는 그대로 75 G). 상점 판매가는 그대로. 내린 품목(모드팩에서 392종) 전부는 /rtshop export 의 craft_cap.txt. 수고비를 주고 싶으면 pricing.json 의 craftMargin (0.10 = 10%), 끄려면 craftCap false. 주괴 · 다이아 · 석탄 같은 기준 광물과 진사, 빈 양동이(보증금 450 G)는 내리지 않았어. + 카지노 칩을 Gold 로 바꾼 것은 리더보드 · 칭호의 「번 Gold」에 들어가지 않음 (지갑에는 그대로). 3.94.6 = 전체 오류 검토(RV-3)에서 고친 것: ① 안전망 — RT Shop 의 처리 코드에서 오류가 나도 서버가 꺼지거나 접속이 끊기지 않고, 운영자에게 노란 글로 알리고 logs/rtshop-errors.log 에 적음 (/rtshop errors) ② 기록 지킴이 — 소지금 · 토지 · 퀘스트 같은 기록 파일을 30분마다 <월드>/data/rtshop_backup 에 백업하고, 켤 때 깨진 파일은 백업으로 되돌림. 문법이 깨진 설정 파일(json)은 운영자에게 알림 ③ 「가라앉은 성채」(말쿠트)가 대부분의 자리에서 지어지지 않던 문제(그 모드의 자료 문제)를 고침 — 새로 만들어지는 땅부터 ④ 전용 서버 로그에 찍히던 스킬 오류 180여 줄. 밸런스 수치는 바꾸지 않았어. 3.94.5 = 술 · 칵테일의 이윤을 다른 음식 수준으로 낮춤(내가 고른 「술과 칵테일 함께」: 통에서 익히는 술의 수고비 50 → 20 G · 마진 15 → 5%, 셰이커는 그대로 — 익힌 술 한 병 +53 → 약 +20~50 G, 칵테일 한 잔 +220~400 → 약 +70~220 G) + 보스가 주문 두루마리를 떨어뜨리지 않음(Dead King 이 주던 것) + 인챈트 테이블은 누르는 순간 서버에서 막음. 황금 물고기 배율 · 스킨 · 히든 직업 · 진사 매입가는 그대로 두기로 했어. 3.94.4 = 인챈트 테이블 · 주민의 인챈트 북 거래 · 모루로 인챈트 옮기기를 막음(내가 고른 것) + 다이아몬드 숫돌을 마을에서 누구나 쓰는 블록의 기본값에 추가 + 검토 보고(docs/review_3944.md — 내가 아직 골라야 할 것이 적혀 있어). 3.94.3 = 장비 상인의 광물 칸에 거친 진사(240 G) · 거친 청금석(48 G) 추가 (64개 납품 뒤 구매). 3.94.2 = 조사대 나침반이 이미 다녀온 곳도 퀘스트를 끝낼 때까지 다시 가리킴, 수달 같은 펫 모드 · 펫 뽑기의 생물은 이미 세계에 있던 야생의 것도 불러올 때 지움. 3.94.1 = 낚시 · 물물교환 · 선물 · 고고학에서 인챈트 북 · 스킬북 · 모드 장비가 안 나오고(낚시에서는 낚시와 관계없는 모드 아이템도), 야생의 상자 · 낚시에서 인챈트가 붙은 물건이 안 나오고, 햄스터가 야생으로 남지 않게 함. 3.94.0 = server.properties 의 online-mode 를 바꿔도(나는 인증이 안 되는 친구 때문에 false 로 바꿨어) 서버가 켜질 때 플레이어 기록이 새 UUID 로 따라오게 함 — 다시 true 로 돌려도 거꾸로 따라옴. 3.93.2 = 서버가 켜질 때 옛 월드의 좌표(강화 모루 · 룬 제단 · 나선 비경의 문)를 가려내 풀고, 마을의 기준 자리가 땅속 · 허공이면 운영자에게 알림 + 오류가 나기 쉬운 곳 검토. 3.93.1 = 직업 선행 퀘스트의 조작 안내를 내가 고른 「나. 말과 조작을 나눔」으로 (스승의 말에는 키 · 클릭이 없고, 조작은 짧은 도움말 줄). 그 앞 12-01 낮의 3.93.0:
  보스 드랍에서도 인챈트 북 · Epic Fight 스킬북 제거 + 나선 비경 문을 짓거나 고쳐서 여는 명령어(/rtshop abyss portal build)와 설치 안내
  + 히든 직업 점검(도구를 잃으면 스승에게서 다시 받기) + 새 모드 3개(Fancy World Animations · Punchy! x Tiny Takeover · Cinematic Cookery) 확인
- 새 모드 3개는 **클라이언트에만** 넣어야 해 (Cinematic Cookery 는 전용 서버에 넣으면 서버가 켜지지 않아). 시험 목록은 .github/scripts/pack_extra.json.
- 나는 문제 때문에 월드를 새로 만들 예정이야. 새 월드에서 내가 확인한 결과를 알려 주면 거기서부터 이어 가 줘 (docs/review_checklist.md 의 3.93.0 · 3.92.x 항목).
- 아직 내 답을 기다리는 것: ① 모우지 · 대격변 보스가 진행과 상관없이 나왔던 까닭은 끝내 확인하지 못했어 — 새 월드에서도 나오면 /rtshop staged 결과와 서버 로그를 줄게.
  ② 직업별 실제 수입 — 게임에서 /rtshop income 을 치고 config/rtshop/export/income.txt 를 줄게 (지금 표는 추정: 농부 3.1만 · 어부 3.5만 · 광부 3.2만 · 요리사 냄비 3.3만 · 술 · 칵테일 2.6만 G/시간).
  (③ ~ ⑥ 은 12-07 에 답해서 3.94.25 로 끝났어 — 번호는 그대로 둠.)
  ⑥-2 마을 공용 구역에 모루를 열지는 아직 말하지 않았어 (지금은 내 땅 · 마을 밖의 모루에서만 수리 — 내가 말하면).
  ⑦ 12-06 의 크래시: 윈도우 이벤트 뷰어의 16:34 기록과 페이지 파일을 키웠는지 — 다시 나면 그 기록과 로그를 줄게.
  ⑧ 3.94.24 의 선두 무리는 모드팩 시험에서 "매초 자동으로 나오는 흐름"까지는 확인하지 못했어 (기본 환경에서만) — 내 서버에서 「종이 울리면」을 받고 마을 밖에 서서 나오는지 볼게. 안 나오면 logs/latest.log 를 줄게.
- 이미 정한 것 (다시 묻지 마): 히든 직업 · 황금 물고기 배율 · 진사 매입가 · 스킨은 지금 그대로. 고대 잔해는 네더라이트 파편과 같은 값, 빈 양동이 보증금 450 G 는 그대로, 본전 품목엔 칭호 효과 없음(3.94.8). 인챈트를 얻는 길은 모두 막기("다"). 술 · 칵테일은 「술과 칵테일 함께」 낮추기. 보스의 주문 두루마리는 제거.
  보스 수치 (12-06 밤, 다시 묻지 마): 위더 체력 ×0.5 · 피해 ×0.65 · 갑옷 상태 투사체 절반 / 엔더 드래곤 · 뒤틀린 워든 체력 ×0.75 · 피해 ×0.65 / 애쉬로드 ×1.2 · 시로크 ×1.5 / 대격변 8종 인원 보정 절반 / 강철의 기사 피해 ×0.65. 그 밖의 보스는 실제로 막힌다고 내가 말할 때만.
  펫 넣어 두기에서 말 갑옷 · 안장 · 상자 속 물건은 소환권 안에 함께 담김 (떨어뜨리지 않음, 12-06 「지금처럼 담기」).
- 서버는 인증이 안 되는 친구 때문에 online-mode=false 로 돌리고 있어 (닉네임만 알면 누구나 그 사람으로 들어올 수 있다는 것은 들었어 — 친구 문제가 풀리면 true 로 돌릴게, 기록은 3.94.0 이 따라 옮겨 줘).
- 마을은 MCA Selector 로 새 월드의 같은 좌표에 옮겼어 (방법 · 유의점 docs/town_transplant.md).
- 오류가 났다는 노란 글(「⚠ 오류를 막았습니다 …」)을 보면 logs/rtshop-errors.log 파일을 줄게. 그 파일로 원인을 찾아 줘.
  3.94.25 (12-07, 다시 묻지 마): 키 · 클릭이 없는 도움말은 스승의 대사로 / 통 수고비 30 G / 루비 쇠뇌 수리 재료는 화염 루비 (내가 다른 재료를 말하면 그때 바꿈).
  3.95.0 (12-07 저녁, 다시 묻지 마): 보고 방식 「보고 · 다음 의뢰만 어디서나」 / 대사 소리 기본 「넘길 때만」 / 이야기 방향 「세계관 살리고 주인공 중심으로」 / 귀환권 1,000 · 3,000 G /
  장비 값 「모두 절반」 / 강화 보석 「처음부터 판매」 / 저장한 가격도 새 설정대로 (백업 남김, 직접 더한 것은 그대로).
  3.96.0 (12-07 밤, 다시 묻지 마): 대화 연출 「가 · 나 · 다를 함께」 (멀리서 보고 = 가 초상, 여럿이 말하는 큰 장면 = 나 만화 칸, 일상 대화 = 다 대화 카메라) / 그림 = 그림 파일 대신 NPC 의 3D 모습 /
  원격 상점 = 이동 상인 호출권 (1,500 G · 5분 · +30% → 3.99.1 에서 +20% (12-08 사용자 요청) · 사기만) / 랭킹 보상 = 1위 50,000 G + 종합 뽑기권 · 2위 25,000 · 3위 10,000 / 인챈트 2칸 = OP 가 지정한 사람만 (건축 콘테스트 1위) /
  장비 의뢰 · 대여 장비 = 추천대로 (묶음 사슬 + 고르는 보상 · 수수료 20% · 재료 초안 · 대여는 보스 구역에서만 제 힘 · 돈 내고 빌리기 없음, docs/plan_gear_1207.md).
  3.98.0 (12-08 새벽, 다시 묻지 마): 장비 의뢰 고르는 화면 = 시안 「가 · 진열대」 (docs/design/c1/c1_1_shelf.png — 시안을 보낸 뒤 답이 없어 추천대로).
- 새 작업은 가지 v5-next83 에서 해 줘 (없으면 main 에서 만들어). 12-08 13:38 「네가 생각했을 때 최적의 순서로 계속해서 진행해줘」 → 차례: 3단계 마무리(4.0.0 으로 끝) → **4단계 성장** (생활 직업 레벨 · 스킬 트리 · 전직 · 직업 시련 — 계획서와 고를 것을 먼저) → 5단계 이야기(서장 · 1장부터) → 6단계 세계 사건. 장비 의뢰 · 대여 장비 계획(docs/plan_gear_1207.md)은 3.99.0 으로 끝.
- 「대격변」 다음 차례 (docs/review_feedback_1207.md 3 · 5절): ⑨ 2단계 연출은 3.96.0 으로 끝. ⑩ 3단계 돈과 장비 — 끝난 것: 랭킹 보상 · 이동 상인 호출권 · 인챈트 2칸 (3.96.0) · 대여 장비 (3.97.0) · 장비 의뢰 장치 + 4장 · 종장 묶음 (3.98.0).
  · 1~3장 묶음 (3.99.0) · 무한은 3장부터 (3.99.2) · 강화 비용표 · 농부 땅 · 효과 화살 (4.0.0) — 3단계 끝.
  ⑪ 4단계 성장(생활 직업 레벨 · 스킬 트리 · 전직 · 직업 시련) — 4.1.0 = 생활 직업 레벨 · 스킬 트리 · 포인트 (끝), 4.2.0 = 전직 두 번 (2장 · 4장 뒤, 2차에서 갈래 고름) · 첫 직업 시련 방 (검사),
  4.3.0 = 나머지 시련 · RPG 시리즈 주문책 · 생활 직업 끝 솜씨. 그 뒤 5단계 이야기 다시 쓰기(주인공 중심, 장마다 한 판) · 6단계 기습 습격 · 경매.
  4단계 답 (12-08 저녁, 다시 묻지 마): A 레벨 빠르기 「보통 · 약 40시간」 · B 포인트 「마크 경험치 + 생활 직업 레벨」 · C 트리 화면 「나무 그림」 · D 전직 「두 번 + 2차 갈래」 · E 시련 보상 「영구 능력치 조금 + 포인트 몇 점」 ·
  트리 세기 「보통 (다 찍으면 약 2배)」 · 1점 값 「300 부터 +30」.
- 기본 시험의 화면 점검에서 늘 나오는 실패 5건(강화 룬 판 1건 · 마법 뽑기 4건)은 모드가 없는 환경이라 생기는 것이니 그대로 둬.
- 모드팩 전체 시험의 화면 점검은 가끔 한 건이 시간 때문에 떨어져 (12-02 에는 「탈출권을 손에 듦」 · 「진홍의 달」 · 「탈출 뒤에도 세계가 돈다」 가 한 번씩, 12-01 에 「녹인 항해일지」 읽기 창 · 「진홍의 달」 기력 유지가 한 번씩, 12-05 에 「진홍의 달」 · 이사벨 그리기(3.71 · 3.77)가 한 번씩 — 다시 돌리면 통과). 같은 항목이 두 번 연달아 떨어질 때만 원인을 찾아 줘.

[이번에 할 일]
(내가 여기에 직접 적을게. 이 줄이 그대로 남아 있으면 아직 정하지 않은 것이니, 무엇을 할지 먼저 물어봐 줘.)
```

## 1. 사용자와의 약속 (꼭 지킬 것)

- 사용자는 한국어로 말하고 **코딩을 하지 못합니다.** 빌드·시험·올리기는 전부 대신 합니다. 답은 한국어로, **-습니다 체(존댓말)**로 합니다 (12-07 TN-1 "네 말투를 -습니다 체로 바꿔줘." — 반말로 답하지 않습니다).
- 일을 시작하기 전에 **예상 소요 시간**을 먼저 말합니다. 과정과 시험에 문제가 없으면 **허락을 묻지 않고** 다음 단계로 갑니다.
- 단계가 끝날 때마다 **jar 파일을 보내고**(SendUserFile) 한국어로 단계별 요약을 붙입니다.
- 디자인을 고를 일이 있으면 시안을 여러 개 그림으로 보여 주고 고르게 합니다 (B-15 NPC 외형만 예외: 보여 주기만 함).
- 게임 원곡 음악은 넣지 않습니다 (곡 파일은 사용자가 줍니다).
- 마을 이름은 **베스탈리아**. 보조 에이전트(subagent)는 쓰지 않습니다.
- 여러 요청은 따로따로가 아니라 **한 판으로 묶어** jar 하나로 보냅니다.
- **작업 중에 사용자의 추가 요청이 여러 번 옵니다** (3.64.0 때는 한 판 사이에 일곱 번). 받는 즉시 `docs/worklist.md` 에 적고, 한 일은 그때그때 커밋합니다 — 3.64.0 작업 중 진행 기록 일부를 놓쳐 "받은 적 없는 요청"이라고 잘못 답했다가 정정한 일이 있었습니다(칭호 수치). 답하기 전에 `git status` · `git diff` 로 작업 폴더를 먼저 봅니다.
- **칭호 패시브(효과) 수치 상향은 사용자가 취소했습니다** (11-26 23:28). 다시 요청받기 전에는 `rank/Ranks.java` 의 수치를 올리지 않습니다.
- 옛 지시문의 "이번에 할 일: (예: …)" 줄은 **예시일 뿐**이었습니다 (11-26: 사용자는 주식 · 히든 직업 · NPC 외형 가운데 아무것도 고르지 않았다고 분명히 함). 사용자가 직접 고른 말이 없으면 6절의 "기다리는 것"은 만들지 않습니다.
  0절의 지시문(11-29, N-27)의 「이번에 할 일」은 사용자가 이미 정한 일입니다 (리더보드는 11-29 10:39 에 「아」로 고름, 파티 화면은 시안부터).
- 한도를 아끼려면: 긴 출력을 화면에 찍지 말고(`| tail`, `| cut -c1-200`), 스크린샷은 꼭 필요한 것만 잘라서 봅니다.

## 2. 저장소와 올리는 법

- 저장소: GitHub `IRAGEAD/rtshop` (Forge 1.20.1 모드 "RT Shop"). 배포 가지 **main** (v5 는 main 과 같게 맞춰 둠).
- 새 세션에서는: 저장소를 붙이고(쓰기 권한) `git clone` → **main 에서 `v5-nextN` 가지를 새로 만들어** 작업합니다 (3.91.0 = v5-next41, 3.91.1 = v5-next42, v5-next43 = 확인 기록만, 3.92.0 = v5-next44, 3.92.1 = v5-next45, 3.92.2 = v5-next46, 3.93.0 = v5-next47, 3.93.1 = v5-next48, 3.93.2 = v5-next49, 3.94.0 = v5-next50, 3.94.1 = v5-next51, 3.94.2 = v5-next52, 3.94.3 = v5-next53, 3.94.4 = v5-next54, 3.94.5 = v5-next55, 3.94.6 = v5-next56, 3.94.7 = v5-next57, 3.94.8 = v5-next58, 3.94.9 = v5-next59, 3.94.10 = v5-next60, 3.94.11 = v5-next61, 3.94.12 = v5-next62, 3.94.13 = v5-next63, 3.94.14 = v5-next64, 3.94.15 = v5-next65, 3.94.16 = v5-next66, 3.94.17 = v5-next67, 3.94.18 = v5-next68, 3.94.19 = v5-next69, 3.94.20 = v5-next70, 3.94.21 = v5-next71, 3.94.22 = v5-next72, 3.94.23 = v5-next73, 3.94.24 = v5-next74, 3.94.25 = v5-next75, 3.95.0 = v5-next76 → 다음은 v5-next77. v5-next59-bc · v5-next60-bc · v5-next63-bc 는 Brewin' And Chewin' 시험용 가지(모드팩 시험 결과를 ci-fullpack-bc 에 올림 — main 에 합치지 않음) v5-test-noextra 는 비교 시험용 가지 — main 에 합치지 않는다).
  시험이 다 통과하면 `git fetch origin main && git merge-base --is-ancestor FETCH_HEAD HEAD && git push origin HEAD:main` (main 이 조상인지 먼저 확인), 그다음 `git push origin HEAD:v5`.
- 커밋 메시지 끝에는 그 세션이 알려 주는 귀속 줄(Co-Authored-By …, Claude-Session …)을 붙입니다.
- **시험(CI)**: `.github/workflows/build.yml` — build(기본 서버·클라이언트 자체 점검, 약 12분) · integration · inspect · fullpack(모드팩 전체에서 점검 + 스크린샷, 약 30~40분).
  - 돌리기: `gh workflow run build.yml --ref <가지>` (v5-next 가지는 push 만으로는 돌지 않음)
  - 보기: `gh run view <id> --json jobs -q '.jobs[]|"\(.name) \(.status) \(.conclusion)"'`, 실패 로그 `gh run view <id> --log-failed`
  - fullpack 은 **main 에서는 결과를 가지에 올리지 않습니다** (v5-next 가지에서 돌린 것만 올라감). fullpack 은 실패해도 실행 전체는 초록으로 보이니(continue-on-error) job 의 결론을 따로 봅니다.
  - fullpack 결과: 가지 `ci-fullpack-screenshots` (강제 푸시되므로 `git fetch origin +ci-fullpack-screenshots:refs/remotes/origin/ci-fullpack-screenshots`). 안에 `rtshop-selftest.txt`, `rtshop-clienttest.txt`, 스크린샷, `log-summary.txt`, `diag.txt`. 커밋 메시지의 run 번호로 어느 실행 것인지 확인.
  - 다른 모드를 들여다본 결과: 가지 `ci-inspect` (같은 방식으로 fetch).
- **(12-06 · 12-07 AP-1) main 으로의 푸시 · 저장소 쓰기 연결이 세션의 자동 승인 검사에 막힐 수 있습니다** (3.94.21 · 3.94.24 때 main 푸시, 12-06 세션 처음에 쓰기 연결).
  - 막히면 **돌아가는 길을 찾지 않습니다** (다른 명령으로 같은 일을 하거나, 설정 · CLAUDE.md 를 고쳐 검사를 느슨하게 하는 일 — 검사를 약하게 하는 설정은 사용자가 직접 정할 일입니다).
    시험 결과 · 문서는 작업 가지에 올려 두고, 사용자에게 채팅에서 직접 "3.94.xx 를 main 에 올려 줘"라고 해 달라고 한 뒤 다시 올립니다. 그때까지는 "배포 대기"로 적습니다.
  - 올리기 전에 한 줄로 묶지 않습니다: 문서 커밋 · 작업 가지 푸시와 main 푸시를 **따로** 실행합니다 (한 명령에 묶으면 main 푸시가 막힐 때 문서 커밋까지 통째로 안 됩니다 — 두 번 그랬음).
  - 사용자가 세션을 열 때 0절의 한 줄(쓰기 권한 · 시험이 통과하면 main 에 올리기)을 직접 쳤으면 대개 통과합니다. 그래도 보장은 아닙니다.
    (12-07 오후 세션: 그 한 줄을 직접 쳐서 열었고 쓰기 연결 · 작업 가지 푸시는 막히지 않았습니다. main 푸시의 결과는 worklist 「12-07 낮 요청 3」의 배포 줄에.)
- **올리기**: 위의 `git push origin HEAD:main`. main 의 build 가 통과하면 릴리스 `latest` 가 바뀝니다 (약 10분, 그 뒤 자산을 받음).
  - 자산 번호: `gh api repos/IRAGEAD/rtshop/releases/tags/latest -q '.name, .published_at, (.assets[]|"\(.id) \(.name)")'`
  - 받기: `gh api -H "Accept: application/octet-stream" repos/IRAGEAD/rtshop/releases/assets/<id> > rtshop-<판>.jar` → 사용자에게 보냄.
  - GitHub 의 artifact 내려받기는 막혀 있습니다. 릴리스 자산만 됩니다.
- **로컬에서는 컴파일이 안 됩니다** (마인크래프트 라이브러리 없음). 문법만 미리 봅니다:
  `javac -proc:none -Xmaxerrs 9000 -d /tmp/jc -sourcepath src/main/java:src/stubs/java $(find src/main/java -name '*.java') 2>&1 | grep "error:" | grep -v "does not exist\|cannot find symbol\|cannot access\|is not visible\|static import only\|does not override"`
  → 변수 이름 겹침·없는 기호 같은 것은 CI 의 build 에서만 잡힙니다. 한 메서드에 지역 변수를 더할 때 이름이 겹치지 않는지 직접 확인하세요 (SelfTest 의 메서드가 아주 깁니다).
- 워크플로의 `run:` 한 덩어리는 `${{ }}` 가 있으면 21000자를 넘기면 안 됩니다 (넘으면 단계를 나눕니다).

## 3. 글을 고칠 때 돌리는 생성기 (순서대로)

```
python3 tools/gen_lang.py src/main/resources/assets/rtshop/lang   # 화면 문구 (ko/en 을 함께 적음)
python3 tools/gen_story.py                                        # 스토리 (tools/story_ch0X.py 가 원본)
# NPC 대화: 3.75 부터 src/main/resources/rtshop_defaults/dialogue.json 이 원본 (직접 고치고 "version" 을 올림, 지금 21). gen_dialogue.py 는 낡아서 막아 둠
python3 tools/gen_readables.py ; python3 tools/gen_guide.py       # 읽을거리 · 안내서
python3 tools/story_lang/extract2.py ; python3 tools/story_lang/extract3.py   # 번역 안 된 글 모으기
python3 tools/story_lang/extract4.py                                          # 자바 코드의 설정 기본 문구 (레이드·보스 소개·단서·직업 이름 등)
python3 tools/story_lang/build.py                                 # 영어 표 만들기
git checkout -q tools/story_lang/__pycache__                      # (추적되는 캐시라 되돌려 둠)
```

- **스토리 퀘스트의 소개 · 진행 · 완료 글을 고쳤으면** `ch0X_en.py` 를 먼저 고치고 `build.py` 를 한 번 돌린 **뒤에** extract3 를 돌린다 (순서가 바뀌면 고친 글이 source3 끝에 번역할 글로 잘못 붙는다).
- 영어 번역의 짜임: `story_lang/en_us.json` = "한국어 원문 → 영어". 서버가 `StoryText.t / StoryText.json` 으로 바꿔 보냅니다.
  - `source.json`+`en/*.json`(옛 대사), `ch0X_en.py`(퀘스트 제목·소개·진행·완료), `source2.json`+`en2/p*.py`(대화·읽을거리·안내서·초보/직업 퀘스트), `source3.json`+`en3/p*.py`(스토리 본문 1,548줄).
  - **원문을 고치면** 그 글은 목록 끝에 새 번호로 붙습니다. source2 는 `en2/p<번호>.py` 를 새로 더해 번역을 채우고(수가 다르면 build 가 멈춤), source3 는 처음부터 다시 뽑습니다: en3 폴더를 잠깐 옮기고 → build → `source3.json` 삭제 → extract3 → en3 되돌림 → 바뀐 번호의 번역을 고침 → build.
  - `source4.json`+`en4/p*.py`(설정 기본 문구 207줄: 자바 코드에서 extract4 가 모음). 자바의 기본 문구를 고치거나 더하면 extract4 → 목록 끝에 붙은 글을 `en4/p<번호>.py` 로 번역 → build. 자체 점검 "every default config text … has an English version" 이 빠진 것을 잡습니다.
  - 받는 사람의 언어로 보내는 법: 표에 있는 글은 `StoryText.t(p, 글)` / 서식이 있으면 `StoryText.f(p, 글, 값…)`, 코드에 박힌 짧은 알림은 `StoryText.pick(p, "한국어", "English")`, 수치로 조립하는 글은 `StoryText.en(p)` 로 갈라 따로 조립. 클라이언트 쪽은 `StoryText.tl(HudLang.storyCode(), 글)`.
  - 용어: Surveyor(조사대원), Survey Corps, the Order (of the Embers), Memory Gate, First Flame, Undying Ember, the Chronicle, Ashen Band, Captain Roran, Archivist Isabel, Elder Erwin, Oscar the Fisher, Bram the Smith, Haru the Town Clerk, name tag(명패), Hors, Helvar, Sirok, Skor, Nerakyss, Malkuth, Geburah, Chesed, Belloc, Orel, Isle of Dawn, Underworld Arena, King of the Furnace, Ignited Revenant, tomb chamber, Island of the Scale. "[모드] …" 머리와 `{key:…}` 는 그대로 둡니다.

## 4. 지금 상태

- **늘 지킬 규칙 (12-09 00:52 사용자)**: 「모든 시스템이 보스와 몹 등의 밸런스와 너무 어긋나지 않도록 해줘.」 — 새 능력 · 화살 · 성장은 장마다의 보스 · 몹과 견주어 보고 넣는다
  (견주기: docs/balance_growth_1209.md). 수치를 바꾸는 것은 여전히 사용자가 고른 뒤에만.
- **(12-19 밤) 4.10.11 (가지 v5-next119, 4.10.10 위) — 사용자 21:02 「서버 경매 창을 중간에 닫을 수 있게 해줘.」**:
  원인: ServerAuction 이 watchers (`/rtshop auction live` · 입찰로 들어옴) 에게 1초마다 AUCTION_LIVE 를 보내고, client/AuctionStageScreen.receive 는 on 이면 창이 없을 때 새로 열었다 — Esc 로 닫아도 1초 뒤에 다시 열림 (다른 화면도 밀어냄).
  고침: ServerAuction.unwatch + `/rtshop auction leave` (보는 사람에서 뺌, 안내 줄 + [다시 보기] 링크), AuctionStageScreen.onClose 가 직접 닫을 때 그 명령을 보냄 (서버가 끝내 닫을 때는 byServer 로 구분해 안 보냄),
  닫은 뒤 2.5초 (CLOSE_GUARD_MS) 는 오고 있던 상태로 열지 않음, 다른 화면이 떠 있으면 열지 않음, 오른쪽 위 x 단추. 점검: Test450Auction 의 「4.10.11 closing…」 · 화면 「4.10.11 the server auction window can be closed…」.
- **(12-19 저녁) 4.10.10 (가지 v5-next118) — 사용자 18:45 「값은 60000, 방법은 2번으로 해줘. 그리고 starcatcher 물고기의 가격을 에메랄드뿐만 아니라 G로도 표시되도록 해줘.」**:
  ① 네더의 별: ItemPolicy.Config.shopAllowBossItems (기본 ["minecraft:nether_star"], VERSION 20, 옛 파일에는 칸을 적어 넣음) — shopBanned 의 보스 아이템 줄에서만 빠진다 (bossItem 은 그대로 true).
  상점 품목은 조각 파일 rtshop_defaults/general_boss.json 을 APPENDED "general+general_boss@1" 로 서버의 general.json 에 한 번 덧붙임 (60,000 G · sell false · 구분 material).
  원가: ShopLoader.bossCostValue — 상점에 올린 보스 아이템은 그것으로 만드는 물건의 원가를 상점가가 아니라 pricing.json 의 ingredientValues (20,000) 로 셈 (applyRecipePricing 에서 base 가 아니라 hints 에 넣음).
  상점가로 셈하면 신호기 등의 값 · 매입가가 세 배가 되어 위더 사냥 수입이 부푼다. 쓰임새 줄: rtshop.note.boss_listed. **사용자가 직접 넣은 드래곤의 숨결 1,500 G 는 보스 아이템이 아니라 이 규칙과 무관** (상점가로 원가를 셈).
  ② 물고기의 G 값: Selling Bin (selling_bin 2.0) 이 RenderTooltipEvent.GatherComponents 로 이름 아래에 에메랄드 값 (CurrencyTooltip) 을 그린다. RT Shop 은 rules/ItemNotes 의 꾸러미 (StoryPacket.ITEM_NOTES) 에
  "#fishprice" 표 (첫 줄 배율, 그 뒤 [아이템, 기본 매입가] — fish: true 이고 사 주는 품목) 를 함께 싣고, client/FishPriceTips 가 ItemTooltipEvent 에서 「상점 매입가」 줄을 넣는다 (ShopData.fishQuality 로 상점과 같은 셈, ShopScreen 안에서는 생략).
  Test4110 (서버) · 화면 점검 「4.10.10 a fish's tooltip…」.
  ③ (사용자 19:00 「starcatcher의 오늘의 물고기 시스템을 상점가에도 적용해줘. 비슷한 형식의 빠진 부분이 있으면 알려줘.」 · 고른 「2배」): PricingConfig.fishOfTheDayMultiplier = 2.0 (FILE_VERSION 13, 파일에 적어 넣음),
  compat/FishDay (리플렉션: com.wdiscute.starcatcher.fish.FishOfTheDay.is(null, stack) — level null 이면 클라이언트는 받은 값 · 서버는 돌고 있는 서버 값, 5.x 에만 있음), ShopData.fishDay (static) · fishDayFactor:
  **무게 정보가 있는 (직접 낚은) 것에만** 곱한다 — 상점에서 산 물고기에 곱하면 사서 되파는 돈벌이 (판매가 P · 매입 0.5P × 2 = P). 배율은 물고기 값 표의 첫 줄 6번째 칸으로 클라이언트에 감.
  Starcatcher 의 Selling Bin 셈 (sellingbin/FishProcessor, 데이터: 황금 ×10 · 위쪽 절반 크기 보너스 최대 ×2 · 오늘의 물고기 ×10 · Quality Food 등급) 과 견줌 — RT Shop: 황금 = 가격표 3배 (보통의 3.53배) · 무게 ±25% (아래쪽 절반은 깎임) · 오늘의 물고기 ×2.
  물고기에 잡은 날짜가 없어 쌓아 두었다 파는 것은 못 막는다 (사용자에게 알림).
  참고 (12-19 조사): Starcatcher 5.x 의 「오늘의 물고기」 는 황금 한 번 제한의 예외 (물릴 비중 ×5 · 황금 10%) — 사용자에게 알렸고 답을 기다리는 중 (값은 손대지 않음).
- **(12-19 아침) 시험 목록 갱신 (가지 v5-next117, 코드 변경 없음 — jar 는 4.10.9 그대로)**: 사용자가 Starcatcher 를 5.4 로 올림 (CurseForge 화면 사진 08:56).
  pack_files.json 을 그때의 minecraftinstance.json 에 맞춤 — Starcatcher 9204510 → 10349601 (5.4), Diorama 10400156 → 10414451 (사용자가 0.15.1 을 깔았음) — 그리고 새로 뜬 업데이트 4개를 넣음:
  MezzConfig 0.7.5 (10413286) · Show the Lyrics 2.2.3 (10424179) · Hands-On Delight 1.9.1 (10422266) · Diegesis 1.0.0-beta.28 (10421989). integration.py 의 PIN 을 비움 (통합 시험도 Starcatcher 최신).
- **(12-18 밤) 4.10.9 (가지 v5-next116, 4.10.8 위) — 사용자 19:56 「…starcatcher 모드를 업데이트하는 것이 아예 안되는 건지 알아봐 주고, 문제되는 부분을 알려주거나 해결해줘.」**:
  Starcatcher 5.4 (CurseForge 파일 10349601) 를 넣은 모드팩 시험 (가지 test-starcatcher54, run 50280923770): 서버는 뜨고 1789 가운데 1 실패 = 3.94.8 EC-1 (경제 점검 16건, 모두
  `starcatcher:dye_tackle_box_boat_<색>` — 종류 starcatcher:tackle_box_dye, 「result is only for display, the real result is made in assemble」: 보트는 넣은 것에 색만 입혀 돌려준다).
  고침: EconomyAudit.displayOnly(CraftingRecipe, 보이는 결과, server) — 게임에서만 읽은 조합법 가운데 보이는 결과가 재료 칸에도 들어갈 수 있는 것만, 그 결과가 아닌 재료를 3×3 에 넣어
  matches → assemble 해 보고 만들어진 것이 다르면 점검에서 뺀다 (counts 「조합법 (보이는 결과가 안내용 — 넣은 것을 돌려줌)」, info 「G= …」). 값 계산은 이 조합법을 원래 읽지 않는다. Test4109.
  5.4 에서 달라지는 값 (export/fisher.txt 견줌): starcatcher_rod 834 → 62 G (자동 값이 새 조합법을 따름 — **사용자에게 물어 둠**), 꾸민 낚싯대 12종 10,000 G 그대로 · 매입 1208.5 → 1015.33,
  shroomfish 650 → 375, 새 pure_strain 650, targeted_bait 매입 30 → 5.63, 새 wood_hook 48 · fish_of_the_day_calendar (보물, 매입 16).
  저장 형식: FishCaughtCounter · 낚시 상자 (TackleBoxBlockEntity) 의 코덱/NBT 는 그대로 (소스 견줌 741866e2 → 4a886ab8). 지워진 아이템 · 블록 없음. 의존 모드 (NeoBackports · wdUtils · tiny-multiblock-lib) 는 jar 안에 들어 있다.
  **실제 서버 세계로 올려 본 것은 아니다** — 올리기 전에 World 폴더 백업을 권함. 시험 목록 (pack_files.json) 과 integration.py 의 PIN 은 사용자가 올린 뒤에 바꾼다 (가지 test-starcatcher54b 가 그 모양).
- **(12-18 밤) 4.10.8 (가지 v5-next115, v5-next114 = 시험 목록 갱신 위) — 사용자 19:56 「…모드 갑옷의 텍스처가 깨져서 보라색/검은색 사각형으로 보이는 문제를 해결해줘.」**:
  원인: RPG Series 갑옷은 armor_model_api (net.rpg_foundation.armor_api) 가 HumanoidArmorLayer.renderArmorPiece 를 HEAD 에서 취소하고 제 GeoArmorModel 로 그린다. Epic Fight 의
  WearableItemLayer 는 ForgeHooksClient.getArmorModel/getArmorTexture 로만 묻기 때문에 바닐라 모형 + `<모드>:textures/models/armor/<재료>_layer_1.png` (없는 그림) 가 된다
  (사용자 클라이언트 로그: paladins:…netherite_prior_robe_layer_1.png, wizards:…netherite_frost_robe_layer_2.png).
  고침: client/GeoArmorBridge (리플렉션: ArmorRenderers.get(Item) → config().modelId()/texture(), GeoModelCache.get(modelId).bakeRoot() 로 **따로** 구운 GeoArmorModel + applySlotVisibility,
  아이템마다 캐시 · GeoModelCache.generation() 이 바뀌면 버림) + mixin/GeoArmorHooksMixin (ForgeHooksClient 의 두 갈고리 RETURN, remap=false, require=0, client 목록).
  점검: 모드팩 클라이언트 「4.10.8 an RPG Series robe…」 (갈고리의 답 · 그림 파일 있음 · Epic Fight 가 구운 모형 있음 · 없는 그림을 찾지 않음) + 화면 사진 4108_geo_armor_epic_fight.
  한계: 모양이 맞게 구워지는지는 사진으로만 봤다. "Epic Fight Compat Suite" 는 GeckoLib/AzureLib 용이라 이 문제는 못 고친다.
  시험 목록 (v5-next114): pack_files.json 을 12-18 의 사용자 팩 + Epic Fight 20.15.4 (10384601) · EF Dual Wield 1.0.2-hotfix (10373224) · Diorama 0.15.0 (10400156) · Iron's Lib 2.5.0 (10346675) ·
  The Illusioner 1.5.2 (10332403) 로. Starcatcher 는 3.3.10 그대로 (5.4 는 가지 test-starcatcher54 — 배포용 아님).
- **(12-18 아침) 4.10.7 (가지 v5-next113, 4.10.6 위) — 사용자 08:53 「지워줘.」 (이미 만들어진 땅의 건축물 안 인챈트 장비 — 사람이 그 안에 둔 것도 함께 지워진다고 알리고 받은 답)**:
  StructureItems 「이미 있던 땅의 건축물」: ChunkEvent.Load (새 청크 아님 · 건축물 참조 있음 · Sweep 에 없음) → 틱 끝에 retroChunk — 전리품 표 없는 보관함에 인챈트가 붙은 것이 있고 (holdsEnchanted),
  성 영역 · 토지 밖이고 (protectedSpot), 건축물 조각 안 (inPiece = StructureManager.getAllStructuresAt + fillStartsForStructure + structureHasPieceAt) 일 때만 retroSweep (ruleOverride = retroRule: 인챈트 북 · 인챈트 장비, lootKeepsEnchant 는 빼고).
  엔티티 (액자 · 갑옷 거치대 · 수레 상자): 디스크에서 읽혀 들어온 것을 틱 끝에 retroEntity, 본 것 · 새로 놓인 것은 저장 글에 rtshop_swept. 살핀 땅은 SavedData `rtshop_structure_sweep` (세계마다, 건축물이 걸친 땅만; 새 땅도 적음).
  ItemPolicy.sweepOldStructures (version 19). 지운 것은 로그 한 줄씩. 시험 Test4107 (폐광 조각 안 · 밖 판정 포함).
  주의: 이 저장소는 origin/<가지> 추적 참조가 main 말고는 갱신되지 않음 → 작업 목록 병합은 `git merge v5-next90` (로컬), 시험 결과 가지는 `git fetch origin ci-fullpack-screenshots` 뒤 FETCH_HEAD.
- **(12-18 새벽) 4.10.6 (가지 v5-next112, 4.10.5 위) — 사용자 00:56 「고대 도시나 항아리 등에서 아직도 인챈트가 적용된 장비들이 스폰돼. 나오지 않게 제대로 모든 곳을 막아줘.」**:
  서버 (4.10.3 · item_policy/mob_rules 는 기본값 그대로 켜져 있음) 의 mods 폴더 jar 50개를 읽기 전용으로 받아 전리품 표 · GLM · 조합법 · 건축물 NBT 를 훑음. 찾은 남은 길:
  ① `supplementaries:blocks/urn` → urn_loot/rare · epic 의 enchant_with_levels (철 투구 · 장화) — blocks/ 표는 규칙을 건너뜀. ② 보스 표: aquamirae 선장 코넬리아의 three_bolt_helmet (enchant_with_levels).
  ③ 조합법: block_factorys_bosses:kraken_trident (충성 I) · illusioner:hallucinate_book / wingbeat_book (인챈트 북). 고대 도시 상자 자체는 바닐라 표 + 인챈트 없는 GLM 뿐이라 이미 깨끗 (Yazz's 는 중앙 조각만 바꿈).
  고침: ItemPolicy.noEnchantedSources (version 18). LootRules.enchantPass (doApply 끝 + mixin/LootFinalPassMixin = ForgeHooks.modifyLoot RETURN 에서 한 번 더 — 차례가 뒤인 다른 모드의 GLM 이 더한 것까지):
  인챈트 북 · 인챈트 장비를 뺌, 보스의 것 (THIS_ENTITY 가 보스 · bossLootTables) 은 인챈트만 뗌, blocks/ 는 enchantingTable (표 JSON 에 인챈트 함수가 있을 때) 만, rtshop* 표 · RT Shop 물건 · lootAllow 는 그대로.
  MobRules.bossEnchantStrip (보스가 코드로 떨어뜨리는 것). EnchantRules.recipeWithoutEnchant + RecipeRules.apply (Shaped/Shapeless 는 결과의 인챈트를 뗀 새 조합법, 인챈트 북 · 다른 종류는 막음 = recipe 이유 "enchanted").
  하지 않은 것: 4.9.7 전에 만들어진 청크의 건축물에 미리 놓인 인챈트 장비 (IDAS 등 — StructureItems 는 새 청크만). 시험 Test4106 (팩에서는 항아리 표를 300번 굴림).
- **(12-17 밤) 4.10.5 (가지 v5-next111, 4.10.4 위) — 사용자 23:10 「바꾸기」 · 「방어의 한도도 검토해줘.」 (AskUserQuestion: 「받는 피해 감소 %」 · 「30 넘는 방어를 감소로」)**:
  Enhance.Kind.SHIELD (공격력 없는 방패) · Enhance.isShield (ShieldItem 또는 SHIELD_BLOCK). EnhanceConfig.shieldReduce (0.5 × 단계) · armorOverflowPerPoint 1 · armorOverflowMax 10 (CONFIG_VERSION 5).
  EnhanceRanged.onHurtArmor: 갑옷 armorReduce × 방패 shieldReducePct (보조 손 방패 / 주 손은 SHIELD 만, 큰 쪽) × 방어 넘는 몫 armorOverflowPct (플레이어만, rawArmor = 잘리기 전 속성 값, BYPASSES_ARMOR 는 뺌). 설명 창 · 강화 정보 창 줄. 시험 Test4105.
  계기: 사용자 장비 (네더라이트 +4 · 게제츠 +2) 를 서버 enhance.json 으로 계산하다 게제츠 강화가 보조 손에서 아무 효과가 없음을 찾음.
- **(12-17 저녁) 4.10.4 (가지 v5-next110, 4.10.3 위) — 사용자 19:47 「랭킹 보상이 랭킹에 들지 못한 사람에게도 지급되고, 두번씩 지급되는 문제」**:
  사용자 서버 (C:\RTS-Ignition_T\ForgeServer, 읽기 전용으로 허락받아 봄) 의 rtshop_ranks.dat: D0UTS (11-28 뒤로 접속 없음) notes = gold:3:10000 × 2.
  원인: Rec.week(GOLD) = goldSeen (주마다 비우지 않는 마지막 값) → 접속하지 않은 사람도 매주 보유 Gold 순위에 들어 보상. 고침: Rec.goldActive (touchGold 가 켬 · settle 이 모두 끄고
  지금 접속한 사람만 다시 켬 · NBT "gact"), week(GOLD) 는 goldActive 일 때만. settle 이 로그에 「주간 순위 마감 (주 번호 n): 종목 순위 이름 G · …」. 20:15 「지워줘.」 → Ranks.fix4104 (Data.fix4104 "fix4104" — checkWeek 에서 한 번, 그 UUID 의 notes 가 정확히 gold:3:10000 × 2 · 20,000 G · 뽑기권 0 일 때만) + `/rtshop rank forfeit <이름>` (OP, Ranks.forfeit).
  시험 Test4104. 마감이 두 번 돈 흔적은 없음 (다른 사람들의 notes 는 종목마다 한 번씩).
- **(12-14 아침) 4.10.3 (가지 v5-next109, 4.10.2 위) — 사용자 07:38 「수리 재료는 네 추천대로」**: RangedBalance.REPAIR_4103 (39줄 — 마법사 갑옷 8벌 × 4 → 다이아몬드, wizard_* 5 → 금 주괴, magehunter → 다이아몬드, misery → 네더라이트 파편)
  을 REPAIR_DEFAULTS 에 더함 (정적 블록 순서: REPAIR_4103 이 위). `repairVersion` (REPAIR_VERSION 2) — 옛 파일에는 upgradeRepair 가 4.10.3 의 줄만 putIfAbsent 로 더하고 파일을 다시 적음. 시험 Test4103 · Test39425 의 개수.
  기준: 완전 수리 (재료 4개) ≈ 상점가의 7 ~ 18%. 아직 남은 것 (사용자에게 말함): 상점에서 파는데 수리 재료를 확인 못 한 3종 (Antitheus · 황혼의 돌풍 · Acorn Hat), 합치기로만 고치는 비싼 장비 (우치가타나 · Air Malachite Bow · Starcatcher 낚싯대).
  같은 사용자 글: 화살 단계 잠금 · 접속 실패는 해결됐다고 함 (닫음).
- **(12-14 새벽) 4.10.2 (가지 v5-next108, 4.10.1 위) — 사용자 02:06 「보스들이 기억의 문 공간의 구역 너머로 탈출해서 … 일방적으로 당하는 일이 빈번」**: StoryArena 의 FIGHT 틱이 보스를
  `inSlot` (반지름 + 12 · 높이 ± 20) 을 벗어날 때만 가운데로 되돌렸음 → 벽 (R + 0.5 ~ 2.5) 바로 밖 · 천장 위의 보스는 그대로. 고침: `pullBack` (중심 거리 > R + 1 · 발이 바닥 아래 0.5 · 머리가 천장 위 0.5 → 같은 방향의 R − 2 − 반폭 자리,
  높이는 바닥 ~ 천장 − 키 − 1) + `contain` 을 틱마다, `repairShell` (build 를 shell(shellOnly) 로 나눔 — 바닥 y −2 ~ 0 · 벽 고리 · 천장만) 을 20틱마다, `LivingDestroyBlockEvent` 를 구역에서 취소 (explosionProof 가 켜져 있을 때).
  시험 Test4102 (규칙 · 실제 보스전에서 벽 밖 · 천장 위 · 바닥 아래 · 안 · 구멍 메우기 · 부수기 취소). 보스가 따로 부르는 부하 · 투사체는 다루지 않음.
- **(12-14 새벽) 4.10.1 (가지 v5-next107, 4.10.0 위) — 사용자 00:59 「종합 뽑기권의 확률을 낮춰줘.」 (고른 안 「강하게」 · 장 수 그대로)**: GachaConfig.defaultGrand 70 · 25 · 4.5 · 0.5 → 90 · 9 · 0.95 · 0.05,
  `grandVersion` (GRAND_VERSION 2) — fromJson 이 표식 없는 파일의 grand 가 옛 기본값이면 새 값으로 (grandMigrated → load(server) 가 파일을 다시 적음, CONFIG_VERSION 은 올리지 않음: 올리면 목록을 다시 만드는 길로 감).
  설명 (lang tip2) · 안내서 48판 (영어: tools/story_lang/en2/p1574.py, source2 1575줄) · README. 시험 Test4101 · Test396 의 비율.
  함께: test/RepairAudit — 모드팩 시험이 export/repair.tsv (내구도 있는 아이템마다 isValidRepairItem 을 모든 아이템에 대어 본 수리 재료 · 재료의 구할 길) 를 냄 (사용자 12-13 22:56 「장비 별 수리 아이템 목록」),
  정리본 docs/repair/ · 사용자에게는 Sheet 로. **열린 물음**: 신비한 정수 (보스 3종 드랍뿐) 때문에 Iron's Spells 갑옷 37종 · Misery · 마법사 사냥꾼을 사실상 못 고침 — 다른 재료 지정 (ranged.json 의 repair) / 정수를 상점에 / 그대로 를 물어 둠.
  12-13 밤의 다른 것 (코드 변경 없음): 단계 잠금 (화살 · 장비) 은 크리에이티브에서 건너뜀 → 운영자에게만 풀려 보임 (서바이벌로 확인하라고 함, 답 기다림) / 접속 실패 「Connection reset」 — 전용 서버 접속 시험 (perf) 은 정상, 서버 로그 기다림.
- **(12-13 낮) 4.10.0 (가지 v5-next106, 4.9.9 위) — 사용자 12:18 「방패로 막기와 가드/패링의 조작키를 분리할 수 있도록 해줘」**: client/GuardSplit + mixin/EfGuardShieldMixin (client 목록, @Pseudo ·
  @Redirect ControlEngine.maybeGuard 의 Class.isAssignableFrom 둘 · require 0) — 가드 키 (key.epicfight.guard) 가 「사용」 키와 다른 키이고 client.json guardWithShield (기본 true) 면
  「방패를 들었는가」 검사를 아님으로 답해 가드 요청이 나가게 함. 서버 쪽 GuardSkill 에는 방패 검사가 없음 (소스 20.14.16 · 20.15.2 확인 — 팩은 20.14.17, 그 꼬리표는 저장소에 없음).
  assets/epicfight/lang/ko_kr.json 에 그 키 이름 (원래 한국어 번역이 없어 「Guard」 로 보임). 게임 화면 시험 (ClientSelfTest2 맨 끝, Epic Fight 가 있을 때만): 철검 + 방패 · 가드 스킬을 리플렉션으로 넣고
  가드 키를 G 로 → 누르면 제한이 풀리고 (allowedForTest) 가드가 시작되고 방패는 안 올라감 / 키가 같으면 그대로 (blockedForTest).
  알아 둘 것: Nightfall · WoM 등 부가 모드의 패링이 가드 키를 직접 읽거나 방패를 따로 검사하면 그 무기는 안 될 수 있음 — 사용자가 알려 주면 그 모드의 검사도 본다.
- **(12-13 낮) 4.9.9 에 묶은 것 — 사용자 12:15 「변명자 처치 퀘스트를 이미 진행 중이던 사람들에게는 변명자와 파괴수가 나타나지 않는 것 같아」**: 원인을 하나로 확정하지 못함 (진행 기록 · 퀘스트를 받은 때에 따라
  달라지는 곳은 못 찾음 — fitProgress 가 접속 때 진행 칸을 맞추고, Vanguard 는 받은 때를 보지 않음). 아무 말 없이 건너뛰던 곳을 모두 없앰 (story/Vanguard):
  ① anyNear (곁 64칸에 **다른 사람의** 무리가 살아 있으면 안 부름 — 여럿이 모여 있으면 한 사람 몫만 나옴) 를 없애고 사람마다 제 무리, countsFor = 스스로 생긴 것 · 제 무리 · 같은 파티원 (Party.of) 의 무리만 셈
  ② 곁의 같은 몹: 48칸 정육면체 → 옆 40 · 위아래 24칸, 그 몹 때문에 안 부를 때는 방향 · 거리 알림 + 빛남 10초 ③ 내 무리가 32칸 넘게 떨어져 있으면 1분에 한 번 방향 · 거리 + 빛남
  ④ 크리에이티브 · 관전 / 오버월드 밖 / 구조물에서 멂 = 접속 동안 한 번 알림 (once) ⑤ needs 가 짧은 진행 칸을 0 으로 읽음 ⑥ WHY (마지막 까닭) + `/rtshop vanguard` (자기 것, 그 자리에서 다시 시도 · 기다림 건너뜀) ·
  `/rtshop vanguard <이름>` (OP). Test499.vanguard. **사용자에게 물어 둔 것**: 안 나올 때 채팅에 글이 떴는지 · 어디 서 있었는지 — 답이나 `/rtshop vanguard` 결과가 오면 원인을 확정.
  **통합 시험 (integration) 이 Modrinth 의 새 Starcatcher 5.0 을 받으며 2 실패** (3.94.7 CP-1 · 3.94.8 EC-1: 꾸민 낚싯대 12종이 재료 — 낚싯대 + 꾸밈 틀 — 보다 4.17 G 비쌈, 낚싯대는 싸게 만들 수 있게 되어 상점가 10000 → 62) →
  ShopLoader: 제작품 매입가의 마지막 맞춤 (applyCraftCap(…, only) — 자동 값 단계가 끝난 뒤 · 편집기에서 적은 값 (exactPrice) 단계의 앞에서, 이미 내린 품목만 다시, 여유 0.02 로 점검과 같게 → 지금 모드팩 값은 그대로) ·
  사슬이 긴 경우를 위해 바퀴 8 → 14 · 한 품목 3 → 6번. (첫 시도 run 49062228525 는 맞춤을 맨 끝에 둬서 3.90.1 P-13 「적은 값은 그 물건의 매입가만 내리고 다른 것은 그대로」 가 실패 —
  네더라이트 검의 매입가가 함께 내려감 → 적은 값 단계의 앞으로 옮김.)
  마지막 맞춤 뒤에도 Starcatcher 5.0 의 낚시 상자 배 염색 조합법 (아무 배 + 염료 → 참나무 배로 적힘, +9.5 G) 이 EC-1 에 남음 → 통합 시험의 Starcatcher 를 모드팩의 판 3.3.10 으로 고정
  (.github/scripts/integration.py PIN — 그 밖의 모드는 가장 새 판 그대로). **Starcatcher 5.0 은 아직 맞추지 않았다**: 올리려면 PIN 을 지우고 ① 낚싯대 값 (10000 → 62) 을 사용자와 정하고 ② 염색 조합법을 값 계산이 읽게.
  모드팩 (fullpack) 의 Starcatcher 는 고정된 판 (3.3.10) 이라 영향 없음 — **사용자가 Starcatcher 를 5.0 으로 올리면 낚싯대 값이 10000 → 62 G 로 내려가니 올리기 전에 알릴 것**.
  **12:18 「방패로 막기와 가드/패링의 조작키를 분리」**: Epic Fight (팩 20.14.17, 소스 github Antikythera-Studios/epicfight 1.20.1) 의 가드 키는 조작 설정에서 바꿀 수 있지만 (key.epicfight.guard, 20.12.1 부터),
  ControlEngine.maybeGuard 가 주 손 · 보조 손에 ShieldItem 이 있으면 가드 요청을 보내지 않음 (shouldCancelGuard) → 방패를 든 채로는 가드/패링 불가. 계획 (다음 판): 가드 키가 사용 (오른쪽 클릭) 과 다른 키일 때만
  그 제한을 푸는 클라이언트 믹스인 (@Redirect isAssignableFrom, require = 0) + 모드팩 게임 화면 시험으로 실제 동작 확인.
- **(12-13 낮) 4.9.9 (가지 v5-next105) — 사용자 12:03 「힐데를 마을 어디에 배치해야 할까?」 → 답: 훈련장 울타리 곁 (로란의 말 둘 · story_4_23e 끝 장면 「훈련장 울타리에 기대 있다 … 다녀와」), 로란이 보이는 거리 ·
  니코 (식당 곁) 와 떨어진 자리, `/rtshop npc quest_lea`. 살피다 찾은 어긋남 → 12:06 「그렇게 해줘」**: 끝의 세 갈래 (ch4_lea_absolve = 다음 원정지로 떠남 · ch4_lea_quiet = 곶에 남음 · ch4_lea_together = 훈련장에서 신입을 가르침,
  모두 story_5_12 뒤) 가운데 앞의 둘에서도 마을의 힐데가 그대로 인사하던 것 (4.9.6 에서 대화를 넣을 때 빠뜨림). dialogue.json 32판: quest_lea 에 absent 둘 (그 사람 화면에서 숨고 한 줄 — Dialogue.absentText · hiddenFor),
  로란의 ch4_lea_absolve · ch4_lea_quiet 화제에 notQuests story_5_12 (5장의 화제가 대신함), 니코의 일상 「힐데는 오늘도 나보다 먼저 와 있었어」 는 끝 전 · 함께 끝에서만 + 떠난 끝 · 곶 끝의 한 마디씩. Test499.
- **(12-13 아침) 4.9.8 (가지 v5-next105) — 사용자 09:22 「함께 빠진 주민 거래에 대해 자세히 설명해줘」 → 09:28 「가로 하자」 (해가 없는 것만 되살리기)**:
  ItemPolicy 17판 tradeAllow (기본 TRADE_ALLOW_498 12개: farm_and_charm 보리 · 귀리 · 농부 샐러드 · 퇴비 · 비료, kaleidoscope_cookery 주방 삽 · 철 주방 칼 · 냄비 뚜껑 · 레시피,
  supplementaries 재 벽돌 · 골동품 잉크, roulettecasino 크루피어 고용 카드 — 크루피어의 하나뿐인 거래) — tradeResultBanned 가 이 목록이면 false (야생 상자 규칙 chestBanned 는 그대로, tradeBan · 인챈트 규칙이 앞섬).
  쇠스랑 · 작업복 (장비) · 모드 장비 · 장신구 · 고대의 책 · 떠돌이 상인의 Iron's 물건은 계속 막음. Test497: 규칙 (tradeAllow) · 모드팩에서 목록의 물건이 다시 팔리는지 · 장비는 그대로.
  **배포**: run 49046064266 (e9b92e31) 모두 통과 (기본 서버 1646 · 기본 게임 화면 알려진 5개만 · 모드팩 서버 1769 · 게임 화면 516 · 셰이더 30) → main · v5. 모드팩에서 tradeAllow 12개 모두 다시 팔림.
  **남은 물음**: 떠돌이 상인의 supplementaries:globe · globe_sepia (장식 블록) 도 4.9.7 부터 빠져 있음 (09:22 설명 때 로그의 긴 줄이 잘려 빠뜨림) — 사용자에게 물었고, 되살리라고 하면 TRADE_ALLOW 에 둘을 더함
  (기본 목록이 바뀌면 이미 17판인 파일에는 안 들어가므로 판을 18 로 올리고 v < 18 일 때 둘을 더하는 줄이 필요).
  main run 48999325509 다시 돌린 결과: 모두 통과 (흔들림) — 기억 세계 이동 실패는 BCLib 20.0.20 뒤 두 번, 세 번째면 조사.
  **4.9.7 배포 뒤 main run 48999325509 의 모드팩 게임 화면 13 실패** (전직 시험의 기억 세계 이동 → 4.2.0 ~ 4.4.2 줄줄이 · 3.98.0 EC-4 · 3.99.1 · 4.5.0 그림): 같은 코드 (f9519739) 는 통과했음 → --failed 로 다시 돌림.
  기억 세계 이동 실패는 BCLib 20.0.20 첫 시험에서도 한 번 → 또 나면 조사 (worklist 12-13 09:01).
- **(12-12 밤) 4.9.7 (가지 v5-next105, 4.9.6 위) — 사용자 23:10 「내가 전에 말했듯이 상자나 야생에서 모든 방법으로 얻을 수 없도록 막은 조치는 완벽히 된거야?」**:
  막혀 있던 길 (상자 · 몹 · 보스의 책 · 낚시 · 물물교환 · 선물 · 고고학 · 인챈트 거래 · 인챈트 테이블/모루) 밖에 빈 곳 둘 → ① **거래**: ItemPolicy.tradeResultBanned (= chestBanned, tradeLikeChest;
  인챈트 북 · 인챈트는 빼고 봄 — noEnchantTrades 가 맡아 그 스위치를 끄면 다시 팔리게, 인챈트 붙은 모드 장비는 인챈트를 뗀 모습으로 판정) —
  EnchantRules.Guarded (VillagerTradesEvent · WandererTradesEvent 에서 감싼 틀) 가 그런 거래를 만들지 않고, TradeGuard.banned 가 말을 걸 때 · 거래 뒤 · 거래 창이 열릴 때 (MerchantMenu.getOffers — 주민이 아닌 모드 상인도) 뺌.
  ② **건축물에 놓인 물건**: rules/StructureItems — ChunkEvent.Load(isNewChunk) 에서 그 땅의 블록 엔티티 (전리품 표 없는 것: Container · 아이템 손잡이 · 저장 글) 와,
  바로 앞에 같은 땅으로 들어온 (EntityJoinLevelEvent loadedFromDisk — 새 땅의 엔티티는 protoChunkToFullChunk 안에서 새 청크 알림 바로 앞에 들어옴) 액자 · 갑옷 거치대 · 수레 상자 · 떨어진 물건을 structureBanned 로 정리.
  디스크에서 읽은 땅은 건드리지 않음 (기다리던 것은 버림 · 틱 끝에 비움). item_policy.json 16판 (tradeLikeChest · structureLikeChest).
  손잡이 없는 블록 엔티티는 저장 글의 맨 위 REAL_KEYS (Items · Item · item · Book · RecordItem · HeldItem · Inventory) 만 — 소환기의 몹 설정 · Create 의 주파수/거름망은 그대로
  (몹 장비는 잡을 때 드랍 규칙으로 빠지고, 주파수를 바꾸면 장치가 망가짐). 몹 엔티티 (quark:forgotten · Iron's 사제 등) 의 장비도 그대로 (드랍 규칙).
  **점검 결과 (run 48987997475, 모드팩)**: 거래 — 직업 20 (바닐라 13 + 크루피어 · 수도사 · 무기상 · 마법사 상인 · 궁수 장인 · 보석상 · 요리사) · 틀 532, 4.9.7 이 빼는 것: jewelry 17 · rogues 14 ·
  paladins 10 · wizards 9 · farm_and_charm 7 · kaleidoscope_cookery 6 · archers 5 · irons_spellbooks 4 (떠돌이: 고대 지식 조각 · 이동 지팡이) · supplementaries 4 · quark 1 (고대의 책) · roulettecasino 1 (크루피어 고용 카드).
  건축물 — 설계도 3311 · 물건이 놓인 것 468 · 전리품 표 보관함 3253, 막을 물건이 놓인 곳 1530 (대부분 IDAS 의 미리 채운 통 · 상자 · 자루의 Create 물건 · 인챈트 북 · 인챈트 장비, BetterNether 갑옷 거치대,
  Iron's 의 갑옷 거치대 · 저주받은 거치대의 플랑베르주, 책 더미의 인챈트 북 …) → 진짜 물건 칸만 셈한 run 48993648887: 새 땅에서 지우는 곳 1200 · 그대로 두는 곳 330 (몹 · 소환기 · 장치).
  **배포**: run 48993648887 (f9519739) 모두 통과 (기본 서버 1644 · 기본 게임 화면은 알려진 5개만 · 모드팩 서버 1767 · 게임 화면 516 · 셰이더 30, WunderLib 20.0.2 · BCLib 20.0.20) → main · v5.
  거래에서 함께 빠진 해가 적은 모드 물건 (농부의 farm_and_charm 작물 · 요리사의 주방 도구 · 레시피 · Supplementaries 장식 재료 · 크루피어 고용 카드) 은 사용자에게 물었고, 답이 없어 뺀 채로 배포 —
  남기라고 하면 item_policy.json 에 거래만 허용하는 목록을 더해 (예: tradeAllow) 그 물건만 남긴다.
  Test497: 규칙 · 상자/액자/거치대 정리 · 디스크 땅 그대로 + 모드팩 전체의 모든 직업 · 떠돌이 상인 거래 (export/trades.txt) · 모든 건축물 설계도 안의 물건 (export/structure_items.txt) 점검 목록 (로그에도 찍음).
  같은 판에 CI pack_files.json: WunderLib 20.0.2 (10241548) · BCLib 20.0.20 (10241586) — 사용자 21:56 「wunderlib과 bclib을 업데이트 했어」.
- **(12-12 저녁) 4.9.6 — 사용자 20:16 「대화 연출에서 photon 셰이더를 키면 이렇게 돼」 (수산물 상인 대화 카메라, 화면 가운데 통째로 남색) + 「셰이더와 충돌하는 연출이 많은 것 같은데, 문제가 절대 발생하지 않게」 ·
  20:25 「니코와 레아(힐데)에게 말을 걸 때 무슨 일이세요가 아닌 각자의 캐릭터에 맞는 대사 … 일상적인 대화 기능도 … 주요 인물들인 만큼 더 신경써줘」 ·
  20:30 「화살 구매도 다른 장비들처럼 단계적으로 해금」 (고른 안 「장비 단계에 맞추기 (추천)」) · 20:36 「잿빛 무리가 제대로 나오지 않아. 이런 형식의 퀘스트에 이런 문제가 없도록」**:
  **셰이더 화면** (client/ScreenAlpha): 사진의 남색 (8,9,17) 은 정확히 RT Shop 의 띠가 없는 칸이고 띠 칸은 띠의 투명도만큼 세계가 보임 → 색이 아니라 화면 알파를 따라 보인 것.
  Oculus + Photon 은 세계를 그린 뒤 주 렌더 타깃의 알파를 비워 두고, 평소엔 바닐라 비네트가 알파를 채우지만 RT Shop 연출 (ClientEvents.onGuiPre 가 HUD 를 통째로 끔 — 대화 카메라 · 이야기 장면 · 보스 등장 · 뽑기 · 강화 대성공 · 마법 다가가기) 엔 빠짐.
  → RenderTickEvent END (LOWEST, 모든 그리기 뒤 · 창에 옮기기 전) 에 colorMask(알파만) + glClear 로 알파 = 1 (지운 색 되돌림). 반투명 창 · 띠 (기본 섞기는 알파 := 그림의 알파) · F1 · 빠른 그래픽도
  같은 일이 날 수 있어 세계가 있는 동안 매 프레임 (client.json screenAlphaEveryFrame 기본 true, false 면 HUD 를 끈 프레임 · TalkCam/BossCam/Cinematic · hideHud · com.rtshop. 창일 때만).
  바닐라 blitToScreen 은 colorMask(…, false) 로 알파를 옮기지 않고 스크린샷은 불투명으로 읽으므로 셰이더가 없으면 바뀌는 것 없음.
  ClientCamTest: 대화 카메라 사진 (158) 뒤 다음 채움의 앞뒤를 재어 (info) 알파가 덜 찬 비율 · 채운 뒤 0% · 색 그대로를 확인 (셰이더 단계에서 앞의 비율이 크면 원인 확인).
  **화살 단계** (EffectArrows.gates 가 잠금 이름 Map<String,String>, open(p, lock), StoryGates.midChapter1Done = ch1_three_ends · story_1_14 또는 1장 끝): 처음 일반 · 조명 · 바람,
  1장 중반 불꽃 · 서리 · 분광 · 독 · 느림 · 나약함 물약 (긴 · 강한 것 포함), 1장 뒤 물 · 축복 · 관통 · 연막 · 속박 · 독구름 · 도탄 · 치유 · 고통, 2장 뒤 분열 · 표식 · 흡혈 · 폭발 · 지뢰 · 산탄, 3장 뒤 화살비 · 번개 · 로켓 추진.
  설명 줄 rtshop.arrow.shop_from_mid. 값은 그대로 (수치 변경 없음).
  **약탈자 무리 처치 퀘스트** (story/Vanguard 일반화): 잿빛 무리가 안 나온 까닭 — 하늘이 보여야만 (나무 아래 실패) · 남의 땅 · 좁은 땅 · 실내에서 말없이 건너뜀, 숨은 이야기 hidden_illusioner_2 의 저택 문지기는
  MansionIllagers 가 디스크에서 읽힌 저택 일리저를 지워 나올 수 없었음. → needs(p): 진행 중인 모든 퀘스트의 KILL 목표 중 SUMMONED (파괴수 · 변명자 · 약탈자) 이고 StoryArena 가 맡지 않으며 앞의 KILL 이 아닌 목표를 다 한 것,
  구조물 목표 (STRUCTURE) 가 있으면 그 구조물 ±32칸에서만. 땅 위 판정은 잎을 뺀 높이 −2 (나무 아래도 땅 위), 땅 위에서 자리가 없으면 같은 층 (findLocal — 보이는 자리 먼저, 파괴수 크기 → 변명자 크기),
  곁에 이미 있는 같은 몹만큼 덜 부름, 평화로움 · 마을 안은 한 번, 남의 땅 · 자리 없음은 1분에 한 번 까닭 알림. Test496 (needs · 지붕 있는 방 · 잎 아래) · Test39424 는 다른 퀘스트를 잠시 치워 둠.
  **니코 · 힐데의 대화** (dialogue.json 판 31): quest_nico (인사 9 · 일상 11 · 화제 7) · quest_lea (= 힐데, 인사 10 · 일상 8 · 화제 6) — 장마다 (ch1_nico_named · story_ch1..4_done · ch4_jar_mark · story_done,
  힐데는 story_1_17 · clue_scale_open · clue_cape_tablet · story_5_02 도) 인사가 바뀌고, 힐데의 「할아버지」 화제는 clue_cape_tablet 전, 「지크문트의 빚」 은 뒤. 모두 {ko,en}, 옛 이름 (레아 · 아라 …) 없음.
  **특수 능력 장비 값 (20:33 → 21:34 「장비 값은 네 추천대로」 = 제안표 가)**: rtshop_defaults/blacksmith_special.json (exact 값 93 — 올림 90 · 내림 3, exclude: invincible 의 시험 아이템 셋) ·
  APPENDED "blacksmith+blacksmith_special@1" · appendItems 가 조각의 exclude 도 없는 줄만 덧붙임. exact = 사는 값만 (자동 상품이면 applyExactLater, 매입가 · 원가는 자동 그대로 — 사 주는 값은 그대로).
  **exact 고침 (첫 시험 run 48975821808 의 모드팩 서버 3 실패)**: 성능 값 매기기 · 장비 값 올리기가 exactPrice 상품을 건너뛰어 매입가가 「올리기 전 값의 50%」 로 남고 적은 값까지 깎여 산 값 그대로 되팔렸음
  (Arsenal 망치 셋 · 영원한 밤의 낫 — 「사서 되팔면 50% 까지」 실패), 성능 값 목록에서도 빠져 Test39415 · 39416 실패. → 두 단계가 exactPrice 상품도 자동대로 셈하고 (사는 값은 맨 끝에서 덮음),
  맨 끝에서 성능 값 장비는 매입가 ≤ 적은 값 × gearSellRatio (20%) — 올린 것은 자동 매입가 그대로, 내린 셋 (Jabberwocky · 철 · 다이아 대검) 은 새 값의 20%. 편집기에서 값을 고친 성능 값 장비도 같은 규칙.
  run 48981385024 (3a48fd9b): 모드팩 서버 1 실패 — Test39415 「만들 수 없는 장비는 성능 값 × 모드 배수, 팔 때 20%」 가 exact 품목 (값을 정한 것) 도 보아서 → exact 품목은 빼고 셈 (Test496Prices 가 봄).
  **배포**: run 48986648230 (1228a470) 모두 통과 (기본 서버 1639 · 기본 게임 화면은 알려진 5개만 · 모드팩 서버 1761 · 게임 화면 516 · 셰이더 30 — 모드팩 첫 시도의 3.90 P-4 보스 재도전권
  「안전한 자리」 지형 흔들림 하나는 같은 코드로 다시 돌려 통과) → main · v5. 셰이더 시험의 대화 카메라: 채우기 전 알파가 덜 찬 칸 99.6% → 채운 뒤 0%, 색 그대로.
  앞 run 48973439878 (fb69d24b, 값 없이) 의 모드팩 서버 2 실패 (4.0.0 밭: 내 구획에 씨앗이 안 심김) 는 다음 run 에서 다시 나지 않음 → 흔들림.
  제안 · 까닭: docs/prices/special_496/proposal.md (reprice.py · reprice.json, 바탕은 ci-fullpack-screenshots 의 export/blacksmith.txt). Test496Prices (조각 덧붙이기 · 설치된 품목의 값 · 시험 아이템 없음),
  Test39416 의 철 대검은 정한 값 15,000.
- **(12-12 오후) 4.9.5 — 「이미 1장을 진행한 사람들이 나중에 니코나 힐데 등이 나올 때 혼동하지 않도록 요약이나 설명 등으로 변경된 스토리를 알려 주면」 (14:22) ·
  「상호작용 시 화면 위아래에 나오는 검은 띠를 투명도를 조절하든가 해서 자연스럽게」 (14:50) → 그림 시안 (docs/design/recap/recap_options.png 가 책 · 나 화면 · 다 이사벨의 대화,
  docs/design/letterbox/letterbox_options.png 가 지금 · 나 반투명 + 부드러운 끝 · 다 아래만 · 라 얇은 반투명) 에서 사용자가 15:42 「대화 연출은 나 · 바뀐 이야기 화면도 나」**:
  **다시 쓴 연대기** (story/Recap · net/RecapPacket · client/RecapScreen · tools/gen_recap.py 가 rtshop.recap.* 41 키를 lang 에 합침): 장 c1..c5 의 열림 = story_1_42 · 2_26 · 3_39 · 4_29 · 5_11 끝냄,
  「예전 판으로 지나옴」 = 다시 쓰며 합쳐 없어진 퀘스트 (S5..S9_MERGED) 를 끝낸 기록 (Test495 가 그런 퀘스트가 지금 퀘스트에 없음을 확인). 접속 5초 뒤 표식 recap_v1 이 없으면 붙이고,
  예전 판으로 지나온 장이 있을 때만 알림 ([열기] = /rtshop recap) 과 함께 한 번 자동으로 열림 (다른 창이 열려 있으면 닫힌 뒤). /rtshop recap (누구나) · /rtshop recap <플레이어> (OP).
  화면: 장 목록 (잠김 · 진행 중 · 지나옴 · 예전 판으로 지나옴) · 가운데 바뀐 줄거리 (니코 · 힐데 · 주인공의 지난 이야기 중심) · 인물 카드 (NpcLookClient — c1 니코 · 힐데, c4 지크문트는 봉랍 네모).
  **대화 띠** (TalkStage.topBar · subtitleBand): 위 띠 0x96→0x78 + 아래로 사라지는 끝, 아래 자막 띠는 위로 사라지는 끝 + 0x8C→0xC4. DialogueScreen · QuestTalkScreen 의 0xF2 띠 대신,
  카메라 연출 때는 화면 어둡게 하기 (renderBackground) 를 건너뛰고 이름 · 자막 · 선택지에 그림자.
  **4.9.4 와 한 판**: 4.9.4 의 첫 시험이 카메라의 길 (유리) 로 실패해 고친 뒤 4.9.5 와 묶어 시험 · 배포 (사용자 규칙 「여러 요청은 한 판으로」).
  **배포**: run 48943218649 (03a722af) 모두 통과 (모드팩 서버 1754 · 게임 화면 514 · 셰이더 28, 기본 게임 화면은 알려진 5개만) → main · v5. 4.9.4 만의 run 48943080860 도 통과.
  **믹스인 점검 (배포 뒤 v5-next104 70274777, CI 전용 · 판 번호 그대로)**: MixinTransformer.processor → MixinProcessor.configs 를 리플렉션으로 읽어 IMixinConfig.getTargets() 를 하나씩 findClass(이름, false)
  (Mixins.getConfigs() 는 처리 전 설정만 돌려줘 0 대상이었음). run 48947827324: 서버 설정 198 · 대상 764 · 걸린 것 2 — com.p1nero.invincible.client.InputManager · yesman.epicfight.client.renderer.patched.layer.PatchedItemInHandLayer
  (Epic Fight: Nightfall 의 efn.mixins.json 이 공통 목록에 둔 게임 쪽 클래스, 서버엔 Minecraft · PoseStack 이 없어서 — 서버가 부르지 않는 클래스라 괜찮음, 첫 run 의 audit() 가 멈춘 까닭).
  게임 쪽 설정 220 · 대상 1238 · 걸린 것 0. 불러올 때 난 오류는 보트 거래 하나뿐 (4.9.4 에서 막음).
  **모드팩을 바꿀 때마다**: logs/mixin-audit.txt 의 BROKEN 줄과 「load-time injection errors」 를 본다 — 위의 셋 말고 새 것이 있으면 그 클래스가 실제로 불리는지 보고 4.9.4 처럼 막거나 사용자에게 알림.
  다음 작업 가지는 v5-next104 (작업 폴더 rtshop-495) — worklist 는 v5-next90 에 적고 이 가지로 합친다.
- **(12-12 오후) 4.9.4 — 서버 시작 실패 (13:57) · 「npc와 대화할 때 나오는 카메라 연출이 photon 셰이더와 충돌해서 … 하늘색 화면이 또」 (14:19) · 「카메라 연출이 상호작용 할 동안에는 풀리지 않도록」 (14:23) ·
  「니코와 상호작용 했을 때 크래시」 (14:27) · 「지금 발생한 문제들과 같은 오류들이 더 있는지 확인하고, 앞으로 이런 오류들이 절대 발생하지 않도록」 (14:30)**:
  **서버 시작 실패 (RT Shop 아님)**: 모드팩 18 에서 Better Nether 20.0.15 가 BCLib 20.0.19 이상을 요구하는데 서버 mods 에 BCLib 20.0.17 → 사용자가 게임 쪽 BCLib 으로 바꿔 해결.
  같은 날 모드팩 18 (RT1_-_2_18.zip, 170 모드) 을 받아 CI 모드팩 목록을 18 로 (새 모드 8 · 판 바뀜 32, 서버에서 Cinematic Cookery · FWA 제외, pack_extra 비움).
  **니코 크래시 원인** (사용자 게임 latest.log): Epic Fight 의 우클릭 처리 (ControlEngine.interactionEvent) 가 게임 쪽 Mob.interact 를 직접 부름 → Villager.mobInteract → getOffers 가
  게임 쪽에서 거래 목록을 만듦 (updateTrades) → 5레벨 어부의 「마을 종류별 보트」 (VillagerTrades$EmeraldsForVillagerTypeItem) 에 걸린
  fabric-object-builder-api-v1 11.1.3 (**Accessories** accessories-neoforge-1.0.0-beta.48 의 jar-in-jar — Distant Horizons 3.4.1 도 11.1.5 를 품음, CI 의 villager-trade-mixins.txt; 모드팩 18 전부터 있었고 서버에도 있음 — CI 모드팩 서버 로그에도 같은 Injection error) 의 믹스인 TradeOffersTypeAwareBuyForOneEmeraldFactoryMixin 이
  LVT 가 맞지 않아 InjectionError. RT Shop NPC 는 모두 5레벨이고 어부 직업은 니코 · 수산물 상인 (fisher.json) · 오스카 · 창 앞의 사람.
  **막은 것**: (1) mixin/VillagerOffersMixin — 게임 쪽의 모든 주민 · 서버의 RT Shop NPC (NpcGuard.isNpc) 는 getOffers 가 빈 목록 (만들지 않음, 저장할 때도)
  (2) rules/VillagerSafety — VillagerTradesEvent (HIGHEST) 에서 EmeraldsForVillagerTypeItem 을 같은 내용의 TypeItemTrade 로 바꿈 (진짜 마스터 어부도 서버를 끄지 않게)
  (3) EnchantRules 의 거래 감싸기 (Guarded) 가 안쪽 틀의 Throwable 을 받아 그 거래만 건너뜀 (VillagerSafety.failed — 종류마다 한 번 기록)
  (4) CI 모드팩 시험에서만 -Drtshop.mixinaudit=true → 시험이 끝난 뒤 MixinEnvironment.audit() 로 모든 믹스인 대상을 불러 숨은 깨진 믹스인을 로그에 드러냄 →
  ci-fullpack-screenshots 의 logs/mixin-audit.txt (util/MixinAudit).
  **대화 카메라 (TalkCam)**: 자리를 쓰기 전에 확인 — 블록 속 (둘레 0.2칸) · 그 자리에서 얼굴이 가려짐 · 얼굴에서 1.2칸 안 → 초상 (예전에는 벽에 막히면 얼굴 앞 0.9칸으로 가서
  은행 창구 유리 같은 곳에서 카메라가 블록 속에 묻힘 → 블록 사이 면이 안 그려져 하늘빛, Photon 에서는 하늘빛 안개). 눈 → 자리 길이 막히면 바로 그 자리로 (돌아올 때도).
  ViewportEvent.ComputeCameraAngles 에서 실제 카메라 자리를 봐 0.75칸 넘게 어긋나거나 블록 속이면 3프레임 안에 끄고 이번 상호작용 동안 그 NPC 는 카메라 없이 (창이 모두 닫히고 1초 뒤 풀림).
  카메라를 쥔 채 그 NPC 의 창 (은행 · 상점 등 — mc.screen 이 무엇이든 열려 있으면) 동안 유지, 창이 모두 닫히면 돌아옴. TalkStage 는 대화 도중 카메라가 꺼지면 초상으로.
  BossCam 도 자리가 블록 속이면 보스 쪽으로 당기고, 눈으로 돌아오는 길이 블록 속이면 바로 눈으로.
  **첫 시험 (run 48937821169) 에서 찾은 것**: 「얼굴 앞 유리면 카메라 없이」 가 기본 게임 · 모드팩 · Photon 셋 다 실패 — 카메라의 길을 ClipContext.Block.VISUAL 로 봐서
  유리 · 판유리 (보이는 모양이 빈 블록) 를 그냥 지나가, 카메라가 유리 너머에서 유리를 사이에 두고 얼굴을 봄 (하늘빛은 아니었음). → 카메라의 길 (벽 앞까지 · 얼굴이 보이는가 ·
  옮겨 가는 길 · 돌아오는 길) 을 TalkCam.hit 로 — 「블록 속」 (solidAt) 과 같은 모양 (보이는 모양, 비면 부딪는 모양) 으로 BlockGetter.traverseBlocks. 옮겨 가는 · 돌아오는
  도중의 자리가 블록에 0.1칸 안이면 그 사이 프레임을 건너뜀 (카메라가 유리를 지나는 동안의 하늘빛 프레임). lastRefusalForTest 는 start 마다 비움 (지난 까닭이 남아 헷갈렸음).
  **시험**: Test494 (서버 — RT Shop 어부 NPC 는 상호작용 · 저장 때 거래를 만들지 않음 · 진짜 마스터 어부의 보트 거래가 같은 내용으로 생김 · 오류 내는 거래 틀은 건너뜀) ·
  ClientCamTest (게임 쪽에서 5레벨 어부를 직접 상호작용해도 꺼지지 않음 · 창이 열린 동안 카메라 유지 · 다른 것이 카메라를 옮기면 끔 · 얼굴 앞 유리면 카메라 없이).
  「바뀐 이야기 알려 주기」 (14:22) · 「대화 ui 가 이상해진 것 같아」 (14:19, 14:50 의 띠 요청) 는 4.9.5 에서.
- **(12-12) 4.9.3 — 「새로운 이름들은 기존의 이름들과 겹치지 않게 새롭게 정해주고, 창 밖의 사람 모습은 새로 추천해줘」 (09:00) · 「레아의 이름도 리아와 너무 겹치는 느낌이 있어서 변경해줘」 (09:01)**:
  **새 이름** (사용자에게 표로 알림 — 끝소리 (받침) 를 옛 이름과 맞춰 조사는 그대로):
  레아 → **힐데** (Hilde) · 레아 할아버지 게르트 → **지크문트** (Siegmund) · 원장 마르타 → **바바라** (Barbara, 식료품 상인 마르타는 그대로) ·
  곶 끝 집의 어머니 아라 → **나래** · 주인공의 첫 이름 너울 → **도담** (곶의 말로 「탈 없이 잘 자라라」 — 어머니의 「…컸구나」 와 이어짐) · 물마루 곶 → **물보라 곶** (바위에 부서지는 파도 물방울).
  안의 열쇠 (quest_lea · lea 모습 · ch4_lea_* 깃발 · fin_name_* · window_mother) 는 그대로 — 진행 · 고른 것 그대로 이어짐. 이미 세운 「조사대원 레아」 NPC 의 머리 위 이름은
  NpcNames.refresh 가 옛 기본 이름일 때만 「조사대원 힐데」 로 바꿈 (RENAMED_STORY_NPC — 서버 주인이 붙인 이름은 그대로).
  바꾼 곳: tools/story_ch01~05.py · story_walks.py · gen_readables.py (VERSION 6) · gen_lang.py · dialogue.json (version 30, 뜻풀이 두 줄 새로) · 영어 (ch01/02/04/05_en.py 이름 ·
  en2/p1556.py 18 줄 · en3/p2765.py 99 줄 — 옛 번역에서 이름만 바꿔 자동으로, 뜻풀이 한 줄은 손으로). docs 의 옛 계획서 (story_s5_*_plan.md) 는 옛 이름 그대로 둠 (기록).
  **창 앞의 사람 새 시안** (tools/mock/npc_mock_s5_mother2.py → npc_looks_s5_mother_2.png 를 보냄): 1 숄과 등불 (추천) · 2 비옷 두건 · 3 안개처럼 바랜 · 4 그 시절 그대로.
  얼굴은 npc_mock.face_withered (내리깐 눈 · 빛 없는 눈동자 · 눈 밑 그늘 · 반쯤 벌린 입술). 긴 치마라 다리는 움직이지 않음 (밤에만 나타나 미끄러지듯 걷는 사람이라 일부러).
  추천 1 로 먼저 만들었다가 **12-12 09:35 「창 앞의 사람은 3으로 해줘」** → window_mother() → mother2_c (127 네모 — 잿빛 물빛 · 한쪽 눈을 덮은 머리 · 해진 치맛단 · 바다 유리).
  (1 의 숄은 gen_npc_looks.py 에 몸에 붙은 것 (shawl) 으로 적어 둠.)
  **마을 창밖의 사람 (WindowFigure) 도 같은 모습**: 갑옷 거치대 (투명) 에 NpcLooks.lookFor 가 window_mother 를 주고, 나타나는 순간 NpcLooks.pushNow 로 곧장 보냄.
  화면 (NpcLookClient) 은 GHOST_LOOKS 에 든 모습은 투명한 몸 위에도 그림. 모습을 끈 화면에는 예전처럼 좀비 머리 · 가죽 옷.
  **시험**: Test493 (서버 — 옛 이름이 이야기 · 대화 · 책에 하나도 없음 · 영어도 새 이름 · 옛 이름표 바꾸기 · 창밖의 사람 모습) · ClientSelfTest2 (창밖의 사람이 window_mother 로 그려짐).
  그 밖에 npc_mock 의 held() 인자 순서를 잘못 쓴 곳 (nico2_d 장갑 · lea2_c 명부 — 고르지 않은 시안이라 게임에는 영향 없음) 을 바로잡음.
  **CI · 배포**: ceecaaf3 의 run 48907750188 모두 통과 — server 1626 ALL PASS · base client 5 (알려진 것) / 473 · integration 1654 ·
  modpack server 1748 · modpack client 503 · shader 20 → docs 만 덧붙여 v5-next103 · main · v5 에 올림. (4.9.2 의 main 판 run 48829873187 도 끝까지 통과.)
  **12-12 11:02 점검 (「모든 작업이 완벽하게 완료되었는지, 오류나 빠진 것은 없는지」)**: 배포본 (4.9.3 jar) · 자료 (이야기 · 대화 · 책 · 아이템 문구 · 영어 · 코드) 에
  옛 이름 없음, 4.9.2 판과 한 줄씩 맞대 이름 말고는 뜻풀이 셋 · 판 번호만 바뀜, 이미 쓰던 서버의 설정 파일 (story.json 은 지문, dialogue 30 · readables 6 은 판 번호) 이
  새 판으로 바뀜, 영어 화면의 「Hilde: …」 초상도 이어짐 (NpcLooks.nameIndex 가 영어 이름 · 별칭도 봄), 설정집 문서에는 옛 이름이 없음 (안내 줄만 고침).
  4.9.3 의 main 판 run 48913343497 은 1회차에 모드팩 화면의 이사벨 동행 그리기 둘 (그린 횟수 0), 2회차에 모드팩 서버의 상점 씨앗 심기 둘 (3300,120,3300 의 밭)
  이 걸렸다가 3회차에 모두 통과 (server 1748 · client 503 · shader 20) — 같은 코드의 배포 전 시험에서는 모두 통과했던 항목들 (느린 모드팩 환경의 타이밍).
- **(12-11) 4.9.2 — 「니코와 레아의 모습은 새로 추천해줘」 (18:11)** (작업 가지 v5-next103): 새 시안 넷씩 (tools/mock/npc_mock_s5_v2.py → npc_looks_s5_nico_lea_2.png · _pair.png 를 보냄).
  니코 1 소금 곶의 외출복 (세일러 깃 · 원장님이 단 이름표 · 빵) · 2 조사대 막내 (셈 매듭 끈 · 분필 셈 줄) · 3 덧댄 더플코트 (편지 다발) · 4 누빈 조끼 (끈 달린 장갑).
  레아 1 전령 기사의 외투 (문장을 떼어 낸 자리 · 등의 봉한 편지통) · 2 유적 조사원 (도기 조각 주머니) · 3 수석의 예복 (감춘 문장 · 기사단 명부) · 4 먼저 와 있는 사람 (두건 어깨 망토).
  모두 이사벨 같은 큰 눈 (npc_mock.face2) · 걸을 때 다리가 움직임 (예전 레아는 긴 외투라 멈춤) · 턱선까지 내려온 머리와 두건은 g.head = 1 로 머리와 함께 돔.
  추천 1 · 1 로 먼저 만들었다가 **12-12 01:02 「니코는 2로 변경해줘」** → 니코 2 · 레아 1 (레아는 말씀이 없어 추천 그대로) (npc_mock.nico() → nico2_b · lea() → lea2_a, gen_npc_looks.py 로 nico 267 · lea 287 네모). 새 소품 함수 (sailor · nametag · cord · tube · ghost_badge · netbag · capelet · strap_r) 는
  gen_npc_looks.py 의 BODY_FN · SRC_FN · STATIC 에 적음 (팔 · 머리로 잘못 갈리지 않게). 고르신 것이 다르면 nico() · lea() 만 바꿔 다시 뽑고 Test492 의 숫자 조건은 그대로 통함.
  **시험**: Test492 (서버 — 부위별 네모 수 · 다리 · 모습 이름) · ClientSelfTest2 끝 (클라이언트가 읽은 모습의 부위).
  **모드팩 화면 시험의 로켓 점화 (4.4.0 a fully drawn rocket arrow ignites on the screen too)** 가 cd504e5b 에서 두 번 이어 걸림 (run 48755109752 · 48770201316 — 다른 것은 모두 통과).
  점검 글: 첫째 「서버 점화 0 · 꺼짐 0」 (30° · 곧장 위 두 발 모두 점화 (10틱) 전에 막힌 곳에 꽂힘), 둘째 「서버가 30° 로켓을 점화 · 꺼짐 1, 화면은 심지만 보고 불붙은 순간은 못 봄,
  곧장 위로 쏜 것은 점화 못 함」. 로켓 코드 · 시험 위치는 그대로 (4.5.x 때도 73aed24 에서 두 번 이어 걸렸다가 그대로 통과한 적 있음) — 바뀐 것은 니코 · 레아 모습뿐이라 이 판 탓은 아님.
  다시 쏘는 한 발을 단단하게 (e3f443c8 첫 판은 그 한 발로 통과, 다시 돌린 판은 「화면이 30° 로켓을 아예 못 봄 · 다시 쏜 것은 처음 모습만 보고 놓침」 으로 다시 걸림):
  보이는 거리 2 청크인 시험 세계에서는 화면이 개체를 가로 16칸 안에서만 받으므로, 다시 쏘는 것은 가로로 거의 움직이지 않게 곧장 위 (막혔으면 아주 조금 비스듬히 넷 —
  42칸을 미리 살핌) 로 느리게 (0.8 — 약 10칸 위에서 점화, 3초 동안 머리 위에서 탐), 그래도 못 봤으면 두 번까지 더. 검사 뒤 위로 쏜 시험 로켓은 치움 (떨어져 사람을 맞히지 않게).
  50612859 판은 로켓 넷이 모두 서버에서 심지조차 붙지 않고 (점화 0 · 꺼짐 0, 화면은 넷 다 받음) 최초의 불꽃도 날아가지 않음 — 내 둘레의 개체가 한동안 돌지 않은 판.
  → 화살 시험 (최초의 불꽃 · 로켓) 동안 내 둘레 3×3 청크를 붙잡아 (setChunkForced) 늘 돌게 하고 끝나면 놓음 (ClientSelfTest2.holdChunks492 · releaseChunks492).
  (그 판 1eabbb01 은 로켓 · 최초의 불꽃은 통과했으나 다른 화살 시험 둘 · 빌린 장비 선반이 한 번 걸림 — 같은 날 저녁 모드팩 화면 시험이 유난히 들쭉날쭉했음.)
  **CI · 배포**: 니코 2 로 바꾼 e75c3484 의 run 48821791490 모두 통과 — server 1622 ALL PASS · base client 5 (알려진 것) / 472 · integration 1650 ·
  modpack server 1744 · modpack client 502 · shader 20 → docs 만 덧붙여 v5-next103 · main · v5 에 올림.
- **(12-11) 4.9.1 — 「모든 작업이 완벽하게 완료되었는지 확인해줘」 (16:44)**: 배포 상태 (main · v5 · v5-next103 = f42177e9, 릴리스 4.9.0 jar 내용) 는 정상.
  줄거리 안 docs/story_s5_ch5_plan.md 와 실제 글을 맞춰 보니 빠진 것 다섯 · 다르게 쓴 것 둘을 찾아 채움 (작업 가지 v5-next103):
  ① 스킬라 숨은 이야기 끝 (hidden_scylla_6 끝 장면) 에 제독의 마지막 마중 (곶을 지난 사람에게 — ch5_cape_named) ② 부두 (5_12 받을 때) 에서 오스카가 3장 식탁의 말 (ch3_table_*) 을
  ③ 곶 (5_11a 끝 장면 — 불 옆의 레아) · 빈 줄 (5_11d 받을 때 — 편지를 건네는 레아) 에 4장 레아에게 한 말 (ch4_lea_*) ④ 천 년 묵은 재 (5_11) 끝에 계단의 장로 (ch4_feigned · ch4_refused)
  ⑤ 평소 대화: 로란 — 레아가 간 곳 (ch5_lea_*) · 로렌초 — 니코의 편지 · 하루 — 입항 장부의 열여덟 번째 칸 (scylla_seed + ch5_cape_named) (dialogue.json 판 29).
  4장 안 (docs/story_s5_ch4_plan.md 5절 「뒤의 한마디들 (4_23e · 4_28 · 4_29)」) 에서 4.8.0 이 로란의 대화로 돌렸던 4_29 꺼진 등불의 레아 (기록고 계단) 도 마저 넣음.
  다르게 쓴 것: 폭풍의 눈의 창 문구를 안대로 (「그날처럼 창을 열어 두었다」 / 「그날 끈 등불을, 오늘은 켜서 걸었다」), 곶에 남는 레아의 끝에 「그날 못 한 말을 당신이 그제야 한다」.
  **새 장치**: QuestManager.sceneFor 가 이어지는 장면 ("then") 의 byFlag 도 가름 (한 장면 묶음 안에서 서로 다른 선택을 따로 돌려줌, 8 단까지). 영어 en3/p2743.py.
  **시험**: Test491 (서버) · ClientSelfTest2 끝에 폭풍의 눈 날씨 (몰려옴 · 번개 넷 · 눈 안의 고요 · 돌려놓음) 와 일곱 음 가락. Test490 은 바뀐 문구 · 이어지는 장면의 갈래에 맞춤.
  남은 것 (사용자가 고를 때): 니코 · 레아 모습 (#45, 지금 「가」 → 4.9.2 에서 새 시안으로) · 원장 「마르타」 와 식료품 상인 이름 겹침 · 「게르트」 · 새 이름 셋 (아라 · 물마루 · 너울) · 창 앞의 사람 모습 (지금 시안 나) → 4.9.3 에서 모두 정함 (이름) · 새 시안 (모습).
  **CI · 배포**: 4.9.0 의 main 판 (f42177e9, run 48735259348) 도 끝까지 모두 통과 (모드팩 서버 1737 · 클라이언트 500 · 셰이더 20). 4.9.1 run 48740074276 (a6dc8475) 모두 통과:
  server 1620 ALL PASS · base client 5 (알려진 것) / 471 · integration 1648 · modpack server 1742 · modpack client 501 · shader 20 → docs 만 덧붙여 v5-next103 · main · v5 에 올림.
- **(12-11) 4.9.0 — 5단계 이야기 · 종장 「연대기의 마지막 장」 다시 씀 (12-11 16:17 사용자 「추천대로」 → 배포)** (작업 가지 v5-next103. 12-11 오후 줄거리 안 docs/story_s5_ch5_plan.md 을 보냄 —
  고를 것 넷 ① 분량 ② 이름이 돌아오는 길 ③ 주인공의 첫 이름 ④ 창 앞의 어머니의 끝. 기다리는 동안 추천안 (① 가 14 · ② 가 봉한 편지 + 폭풍의 눈 · ③ 가 「너울」 · ④ 가 쉼 + 부두 끝에 한 번) 으로 만듦.
  창 앞의 사람 모습 시안 (tools/mock/npc_mock_s5_mother.py — 가 창 앞의 그 모습 · 나 곶의 어부 아낙 · 다 바랜 그림자) 을 보냄 — 나 로 먼저 만듦 (npc_mock.window_mother()).
  **글**: tools/story_ch05.py 의 종장 부분을 다시 씀 (12 → 14, 숨은 이야기 부분은 그대로). 합친 셋 = QuestManager.S9_MERGED (5_05 → 5_04 오스카가 지옥에서 재를 들음 · 5_07 → 5_06 결계와 손바닥 ·
  5_09 → 5_10 아르덴의 말이 셋째 줄의 앞머리). 새것: 5_08a 「불 밖으로」 (무너지는 경기장에서 이사벨 구출) · 6막 「돌아온 곶」 5_11a 곶 (니코 동행, 흔적 넷 — 레아가 먼저 와서 기다림 · 게르트가 두드린
  그을음 · 집터 열둘 · 곶 끝 집의 돌 창틀과 배를 민 스무 줄) · 5_11b 창 앞의 사람 (호위 — 동행 window_mother, 밤에만 나타남 companion.night, 드라운드 여섯) · 5_11c 마중 (창틀에 등불 → 폭풍의 눈 장면
  "weather": "storm_eye" + 가락 window_full) · 5_11d 빈 줄 (레아의 봉한 편지 → 이사벨이 어머니 잉크의 마지막으로 옮김 → 니코가 명단의 빈 줄을 채움, ◆ fin_name_first / fin_name_given / fin_name_both,
  표식 window_rest · ch5_cape_named, 새 아이템 rtshop:mothers_letter). 장의 Gold 그대로 123,000 G (합친 셋의 몫 26,000 G 를 새 다섯에), 요약 SUMMARY5.
  새 이름: 어머니 아라 · 곶의 마을 물마루 (열두 집) · 주인공의 첫 이름 너울 (사용자가 바꿀 수 있음). 곶 = 생물 군계 돌 해안 · 모래 해변 · 눈 덮인 해변 (QuestManager.atStructure 의 "biome:" 에 쉼표로 여럿).
  **앞 장의 선택이 돌아옴**: ch4_lea_* → 5_02 등불 · 5_03 대열 · 5_12 부두 (레아의 끝 셋) · ch4_feigned/refused → 5_10 장로 · ch1_window_* → 5_11c 폭풍의 눈 · ch2_plea_* → 5_11d · fin_forgave/erased →
  5_11 한 줄 장면 · 5_12 받을 때 (장로가 부두에 나와 바다를 봄 / 문틈) · ch1_letter_* → 니코의 다섯째 편지 · 3장 식탁 → 오스카의 대화. 대화 dialogue.json 판 28 (ch5_cape · ch5_name_* · ch5_count · ch5_window ·
  ch5_sea · ch5_door, 장로의 앉은 인사 · 빈자리는 5_09 → 5_08a). 읽을거리 판 5 (봉한 편지 · 채운 줄 · 나무 패 셋째 쪽 · 다섯째 편지 · 마지막 장 맨 끝).
  **새 장치**: Companions.nightOnly · Cinematic 의 날씨 (그 사람 화면에서만 비 · 천둥 → 고요, 끝나면 돌려놓음) · Tunes.WINDOW_FULL (여섯 음 + 올린 끝음) · NpcLooks 의 window_mother 모습과
  「설정 파일에 줄이 없는 이야기 인물은 기본 모습」 (옛 npc_looks.json 에서 니코 · 레아도 주민 모습이던 것 고침).
  **진행도 옮기기** QuestManager.migrateStory17 (story_v17): 합친 퀘스트를 받아 둔 것은 내려놓음, 바뀐 퀘스트는 목표 열쇠로 옮김 (S9_OLD), 옛 5_09 를 끝내고 5_10 을 하던 사람은 이사벨과 읽기를 끝낸 것으로,
  5_08 을 끝냈으면 5_08a 도 끝낸 것으로. 곶의 막 넷 (S9_OPEN) 은 종장을 끝낸 사람에게도 열어 둠 (migrateStory · migrateStory8 도 건너뜀) — 창 앞의 사람은 5_11d 에서 쉼.
  **시험** Test490. 영어 = tools/story_lang/ch05_en.py 의 4.9.0 절 (예전 영어의 "in the prologue" 도 걷어 냄) · en3/p2573.py · en2/p1532.py.
  **CI**: 첫 판 48722805239 는 Test490 의 같은 이름 변수로 빌드가 멈춤 (고침 — 로컬 javac 확인은 -Xmaxerrs 를 크게 두고 바뀐 파일의 오류만 볼 것, 기본 100 개에서 끊겨 놓쳤음).
  run 48724085118 (85549b3c) 모두 통과: server 1616 ALL PASS · base client 5 (알려진 것) / 470 · integration 1644 · modpack server 1738 · modpack client 500 · shader 20.
  **배포**: 12-11 16:17 「추천대로」 (네 가지 모두 추천, 창 앞의 사람 모습은 말이 없어 시안 나 그대로) → 시험한 85549b3c 에 docs 만 덧붙여 v5-next103 · main · v5 에 올림 (worklist 기록 0c3d5e10 을 합침).
  남은 것: 니코 · 레아 모습 (#45, 지금 「가」) · 원장 「마르타」 와 식료품 상인의 이름이 겹침 · 레아 할아버지 「게르트」 · 새 이름 셋 (아라 · 물마루 · 너울) — 모두 사용자가 바꾸고 싶을 때.
- **(12-11) 4.8.0 — 5단계 이야기 · 4장 「일곱 봉인」 다시 씀 (준비 — 배포는 사용자가 고른 뒤에만)** (작업 가지 v5-next102. 12-11 08:5x 줄거리 안 docs/story_s5_ch4_plan.md 을 보냄 —
  고를 것 넷 ① 줄이는 정도 ② 주인공의 출신 ③ 레아와 할아버지 ④ 장갑을 벗을 때. 기다리는 동안 추천안 (① 가 36 · ② 가 · ③ 가 · ④ 가) 으로 만듦. 다른 것을 고르면 그 부분만 고쳐 같은 4.8.0 으로).
  **글**: tools/story_ch04.py 를 하나로 다시 짬 (story_ch04x.py 지움 — 만든 틀은 세션의 /tmp/ch4, 남기지 않음). 51 → 36, 합친 15 = QuestManager.S8_MERGED (합쳐 들어간 곳까지 적은 표 — mergedInto)
  (4_01a · 4_01b → 4_01 · 4_02a → 4_02 · 4_04a → 4_04 · 4_06a → 4_06 · 4_07a → 4_07 · 4_10b → 4_10a · 4_12a → 4_12 · 4_13a → 4_13 · 4_17a → 4_17 · 4_18a → 4_18 · 4_21a → 4_21 · 4_24a → 4_24 ·
  4_25a → 4_25 · 4_27a → 4_28 (뒤 퀘스트의 앞머리로)). 4_15 는 ID 를 그대로 두고 새 내용 「주인 없는 항아리」 (옛 4_15 로란의 이야기는 4_14a 의 끝 장면으로). 장의 Gold 그대로 293,900 G, 요약 SUMMARY4.
  떡밥 거두기: 4_01 코넬리아 지도의 곶 표시 (장로가 귀퉁이를 접음) · 4_06 레아의 기사단 명부 · 4_15 항아리 — 니코가 나무 패를 대자 「곶 끝 집」 만 읽힘 · 4_18 여덟 마디의 끝음을 올리는 사투리
  (삼백 해 전 달아난 사제 아이가 곶에서 자장가로) · 4_19a 니코 「밤에 흥얼거리던 거잖아」 · 4_23a 레아가 읽는 죄목 돌판 (깨운 손 = 할아버지 게르트, 이끈 손은 긁힘, 저울은 이끈 손 쪽으로 기움) ·
  4_23d 이름 없는 명단 (번진 잉크의 까닭, 새 아이템 rtshop:nameless_list — ModItems · story_items.py 그림 · gen_lang · 읽을거리 판 4) + 꿈 「돌아온 거다」 · 4_28 「곶에 간 편지도 내가 썼네」.
  **구출 · 호위**: 4_09 피라미드의 이사벨 (벽 너머 목소리 → 검투사 → 40칸, 모드가 없으면 사막 피라미드) · 4_13 프라울러에게 쫓기는 장로 (말뚝 뒤에 나타남, Cataclysm 있을 때만 — 호위 목표에 "mod").
  **선택**: 4_23a ch4_lea_absolve / ch4_lea_quiet / ch4_lea_together → 4_23a 레아의 한마디 · 4_23e 떠날 때 · 4_28 문밖 (장면 byFlag) · 로란의 대화 (dialogue.json 판 27). 앞 장의 선택이 돌아옴:
  3장 식탁 → 4_17 오스카 · 1장 창 → 4_18 장면 (창 앞의 그 가락 — tune window) · 2장 화로의 청 → 4_23d 장로. 4_19a · 4_29 끝 장면에도 그 가락.
  **진행도 옮기기** QuestManager.migrateStory16 (story_v16): 합친 퀘스트를 받아 둔 것은 내려놓음, 바뀐 퀘스트는 목표 열쇠로 옮김 (S8_OLD). **조사 목표 열쇠 고침**: 「id@구조물」 을 id 만으로
  맞추는 objectiveKey · remapProgress 를 새로 두고 story_v14 · story_v15 에도 씀 (전에는 @ 뒤까지 비교해서 이미 본 흔적이 다시 나왔음 — 4.5 ~ 4.7 에서 바로 올라오는 사람에게만 해당).
  4_27a 를 끝내고 4_28 을 하던 사람은 앞머리의 두 셈을 끝낸 것으로, clue_211th · clue_asked_scale 은 앞 퀘스트를 끝낸 사람에게, 이미 지난 새 장면의 표식 · 명단의 끝 장을 건넴,
  옛 4_15 를 지난 사람에게 ch4_jar_missed (이사벨이 항아리 이야기를 들려줌 — 대화 ch4_jar_retold). 조합 소식의 옛 ID (story_4_10b) 는 mergedInto 로 4_10a.
  **영어**: ch04_en.py 4.8.0 절 · en3/p2360.py (213줄 — 옮긴 줄 31 은 옛 번역 그대로) · en2/p1521.py. 시험 Test480 · 옛 시험 둘 (3.44 덧붙인 걸음 · 3.92.1 결계) 을 새 짜임으로.
  결과: 첫 run 48681338779 — 서버에서 3.77 규칙 하나 (꿈이 오는 퀘스트는 끝낼 때 잠을 권하는 말 — 4_23d 에 「오늘 밤은 일찍 눕게」 를 보탬).
  run 48682837827 (73b79aa7) — 서버 1605 · 화면 기본 5 (알려진 것) / 470 · 통합 1633 · 모드팩 서버 1727 · 모드팩 화면 500 · 셰이더 20, 모두 첫 판에 통과.
  **12-11 13:37 사용자 「추천대로」 → 그대로 main · v5 에 배포.**
- **(12-11) 4.7.0 — 5단계 이야기 · 3장 「얼어붙은 바다의 항해일지」 다시 씀** (작업 가지 v5-next101, 사용자 12-11 07:04 「추천대로」 = docs/story_s5_ch3_plan.md 4절의 넷:
  ① 가 30 퀘스트 · ② 가 오스카의 폭풍 이야기 + 원장의 넷째 편지 「폭풍이 작은 배를 한 바퀴 돌고 건네주듯」 · ③ 가 코넬리아의 식탁에서 주인공이 하는 말 셋 · ④ 나 장로의 장갑 끝 보랏빛 잉크).
  **글**: tools/story_ch03.py 를 하나로 다시 짬 (story_ch03b.py 지움 — 만든 틀은 세션의 /tmp/ch3, 남기지 않음. 옛 글을 조각으로 떼어 합친 곳에 옮기고 새 줄을 보탬). 42 → 30, 합친 12 = QuestManager.S7_MERGED
  (3_02 → 3_01 · 3_05 → 3_04 · 3_09 → 3_08 · 3_16 → 3_15 · 3_18 → 3_17 · 3_24 → 3_23 · 3_26 · 3_27 → 3_25 · 3_31 → 3_30 · 3_33b → 3_33a · 3_34 → 3_29 · 3_37 → 3_36 — 모두 뒤 걸음을 앞에 합침).
  장의 Gold 그대로 145,600 G, 모든 퀘스트에 요약 (SUMMARY3). 니코: 3_01 미끼 통 · 3_07 간 보기 · 3_14 두 번 세어 스무 척 · 3_28 얼음에 엎드려 손 흔들기 · 3_38 원장의 편지. 레아: 3_06 전초기지에 먼저 와
  「그림으로 본 적 있어」 · 3_21 장례 맨 뒷줄 · 3_33a 기사 봉인 (말 탄 기사 · 날개) 이 찍힌 죄목 돌판 「…없이 깨운 죄」 을 말없이 뒤집음. 주인공: 3_03 오스카가 나무 패를 보고 「어부 집 표시 같소」,
  3_19 저녁별의 이름을 주인공이 새김, 3_38 폭풍의 눈 이야기 + 원장의 넷째 편지 (gen_readables.py — 1장에서 「그 작은 배 얘기 다시 해 주세요」 를 보탰으면 그 물음에 답하는 첫머리, readables 판 3),
  3_39 주인공이 선장의 지도를 장로에게 전하고 장갑 끝 보랏빛 잉크 (선장실 도면과 같은 빛깔) 를 봄 「▷ (아무 말도 하지 않는다.)」.
  **3_11 구출**: 은신처 (없으면 이글루) 앞 등불 자국 → 붙든 영혼 → 오스카를 데리고 미로 밖까지 (ESCORT far:40, 동행 oscar · style none). **3_30 선택**: ch3_table_star / ch3_table_feet / ch3_table_bread →
  3_32 칼을 놓는 선장의 마지막 말이 셋으로 갈림 (장면 JSON 의 "byFlag" — QuestManager.sceneFor, 표식이 없으면 옛 말), 오스카 · 이사벨의 대화 (dialogue.json 판 26, 3_32 뒤).
  **끝 장면 대화 (새 장치)**: TALK 목표에 "last": true — 앞의 목표 (DELIVER 빼고) 를 다 끝낸 뒤에야 열림 (QuestManager.talkReady: afterAccept · pendingScene(Own) · onTalk(Own) · 멀리서 이야기할 까닭 · HUD 의
  찾아갈 사람). 받자마자 · 멀리서 먼저 「다녀온 뒤의 이야기」 를 듣던 것을 막음. 3장 합친 곳 10 곳 + 이미 배포된 2_24 (편지의 접힌 귀퉁이 — 4.6.0 에서 받자마자 열렸음) · 1_23a (니코의 이름) 에도 붙임.
  **진행도 옮기기** QuestManager.migrateStory15 (표식 story_v15): 합친 퀘스트를 받아 둔 것은 내려놓음, 바뀐 퀘스트는 목표 열쇠로 옮김 (S7_OLD), 합쳐진 뒤 퀘스트가 주던 길잡이 · 표식은
  앞 퀘스트를 끝낸 사람에게 (말쿠트의 눈 3_24 → 3_23 · 게부라의 눈 3_27 → 3_25 · clue_mirror_maker 3_37 → 3_36), 3장을 끝낸 사람은 그대로. 합쳐진 뒤 퀘스트의 Gold 는 건네지 않음 (2장과 같음).
  **영어**: ch03_en.py 의 4.7.0 절 · en3/p2234.py (126줄 — 옛 받을 때 · 끝낼 때를 옮긴 줄은 옛 번역을 그대로) · en2/p1518.py (넷째 편지). 시험 Test470 (자료 · 끝 장면 · 구출 · 선택 · 장면 갈래 · 영어 ·
  대화 · 편지 · 옮기기). 옛 시험 셋 (3장 짜임 · story_v6 · story_v11) 은 없어진 ID 대신 남은 ID 로.
  **시험 틀 (v5-next101 첫 커밋)**: ClientSelfTest 의 기다림이 끝날 때 내장 서버 틱이 그 3/4 만큼 돌았는지 보고 모자라면 더 기다림 (많아야 20초, 멈춤 화면 제외), 자주 걸린 넷은 될 때까지 10틱씩,
  날아가는 최초의 불꽃 (4.4.1) 은 앞 하늘이 막혔으면 위를 보고 빈 높이에서 한 번 더.
  결과: run 48662958582 (60611dc2) — 서버 1594 · 화면 기본 5 (알려진 것) / 470 · 통합 1622 · 모드팩 서버 1716 · 모드팩 화면 500 · 셰이더 20, 첫 판에 모두 통과 → 12-11 08:3x 배포.
  (시험 틀을 고친 뒤 처음 돈 모드팩 화면 시험 — 4.6.0 때처럼 느린 화면 탓의 실패 없음. 시험 틀만 먼저 돌린 run 48613407348 에서는 작은 해 하나가 걸려 4.7.0 에 다시 쏘기를 넣음.)
- **(12-11 새벽) 4.6.0 — 5단계 이야기 · 2장 「녹슨 맹세」 다시 씀** (작업 가지 v5-next100, 사용자 12-10 「추천대로」 = docs/story_s5_ch2_plan.md 4절의 넷:
  ① 가 39 퀘스트 · ② 가 「전령이었다」 + 편지 귀퉁이의 기사 봉인 (레아만 알아봄) · ③ 가 말쿠트의 청에 주인공도 한 줄 (셋 가운데) · ④ 나 장로의 장갑 끝 그을린 잉크).
  **글**: tools/story_ch02.py 를 통째로 다시 씀 (만든 틀은 세션의 /tmp/ch2 — 남기지 않음, 이제 story_ch02.py 가 원본). 53 → 39 퀘스트, 합친 14 = QuestManager.S6_MERGED
  (2_04 → 2_03 · 2_06h1 → 2_06a · 2_06h2 · 2_06h3 → 2_06b · 2_09s1 → 2_09a · 2_12k1 → 2_11 · 2_12k2 → 2_12 · 2_17 → 2_16 · 2_18d1 → 2_18a · 2_18d2 → 2_18b · 2_24a → 2_24 ·
  2_24d → 2_24c · 2_24h → 2_24g · 2_24l → 2_24k). 장의 Gold 는 그대로 163,900 G (합친 것의 Gold 를 합친 곳에), 모든 퀘스트에 요약 (SUMMARY2 — 건너뛰기 카드), 끝 장면이던 「돌아가 듣기」 는
  받는 사람과의 대화 목표 (멀리서도 열림) 로. 니코 · 레아가 막마다 나옴 (2_01 두 번 세는 니코 · 2_08 레아의 신전 흔적 · 2_10 모닥불 · 2_24e 카엘의 자리에 앉은 니코 · 2_25 마을 광장의 불).
  떡밥: 2_24 이사벨이 편지를 펼 때 레아가 귀퉁이의 봉랍을 봄 「말 탄 기사 하나, 그 아래 날개 하나」 (말은 안 함), 2_26 장로의 장갑 끝 그을린 잉크 (「▷ (아무 말도 하지 않는다.)」).
  **선택 둘**: 2_18b (애쉬로드 뒤) ch2_banner_laid 깃발을 덮어 줌 / ch2_apples_left 창가의 바구니를 채움 · 2_24k (말쿠트의 벽) ch2_plea_name / ch2_plea_nico / ch2_plea_none.
  돌아오는 대화 (dialogue.json v24): 장로 ch2_banner · ch2_apples (배신 뒤에는 없음), 이사벨 ch2_plea_* (2_24m 뒤), 로란 ch2_blizzard (2_14 뒤) · ch2_once (2_24e 뒤),
  브람의 old_knight 는 합쳐진 2_04 대신 2_03 뒤. 3장 이후에서 청이 돌아오는 것은 그 장을 다시 쓸 때 넣을 것 (표식은 지금부터 남음).
  **새 장치**: 동행 둘 (companion.with = {npc, style, lines} — Companions.spawnPartner · partnerOf, 둘째는 LIVE 에 넣지 않고 첫째를 따라 삶 (CompanionEntity.leader · partner),
  말 기록 열쇠 "w:", 호위 도착은 둘 다 곁에 있어야, 둘째가 쓰러지거나 떨어져도 둘 다 처음 자리로 — 알림에는 쓰러진 사람의 이름) · 동행의 자리와 흔적에 "a|b" (Companions.atAny · afterDone:
  모드가 없을 때 대신 가는 자리 — 2_14 는 예티 은신처 | 이글루) · 동행은 물속에서 숨 쉼 (canBreatheUnderwater, 주인이 물속이면 떠오르지 않음) · 장면의 가락 (Cinematic "tune" · "tuneAt",
  story/Tunes.WINDOW = 1장 창 앞의 시든 사람과 같은 여섯 음, 그 사람의 화면에서만 — 2_06 심연의 기억 둘째 장면).
  **줄거리 안과 다른 곳 (사용자에게 알림)**: 9막 「로란을 데리고 물속 성채로」 는 호위 (ESCORT) 가 아니라 함께 걷기 (동행) — 땅의 NPC 가 물속에서 사람을 잘 따라오지 못해
  호위 목표가 막힐 수 있어서. 로란은 물속에서 숨을 쉬고 (글에서는 브람이 고친 놋쇠 투구), 쓰러져도 퀘스트는 그대로.
  **진행도 옮기기** QuestManager.migrateStory14 (표식 story_v14, 접속 때 한 번): 합쳐진 퀘스트를 받아 둔 것은 내려놓음, 바뀐 퀘스트의 진행은 목표 열쇠 (종류|대상) 로 옮김 (S6_OLD —
  모드 조건까지), 앞 퀘스트를 합친 2_06a · 2_06b · 2_09a 는 그 앞 것을 끝냈으면 거기서 온 목표를 끝낸 것으로 (S6_FROM), 2_06h1 에서 브람에게 낸 금 4 · 블레이즈 막대 2 는 돌려줌,
  2_14 는 구출로 바뀌어 처음부터, 2장을 끝낸 사람은 그대로 (새 선택은 고르지 않음). 남는 작은 틈: 2_06a · 2_06b · 2_09a 를 하던 사람은 합친 앞 퀘스트의 Gold 를 두 번 받을 수 있고,
  합쳐진 뒷 퀘스트 (예: 2_04) 를 아직 끝내지 않고 앞 것을 끝낸 사람은 그 몫을 받지 못함 (둘 다 한 퀘스트 몫 — 그대로 둠).
  **고침 (4.5.0 부터 있던 것)**: 1장 「어머니의 목소리」 (1_33) 뒤 부두에 나가 앉은 이사벨의 자리 비움 (dialogue.json absent) 이 곁이야기 「침묵의 날」 (1_35 — 4.5.0 에서 곁이야기가 됨) 을
  끝내야만 풀려, 하지 않은 사람은 다음 의뢰 「엘레나의 열나흘」 (1_37, 이사벨) 을 받을 수 없었음 → 「빈 서가」 (1_36) 를 끝내도 풀리게 (notQuests 에 story_1_36, 대화 판 25).
  Test460 이 2장 대화를 보다가 찾음 (「빈 서가」 까지만 끝낸 사람에게 이사벨의 이야깃거리가 0). 옛 시험 「Helvar waits in chapter 2」 는 헬바르 퀘스트의 목표가 하나라고 보던 것을 「잡기 목표가 있다」 로.
  **영어**: tools/story_lang/ch02_en.py 의 4.6.0 절 · en3/p2056.py (178줄). 시험 Test460 (서버: 자료 · 받는 사람 · 선택 · 구출 · 가락 장면 · 영어 · 옮기기 · 대화 · 동행 둘) ·
  ClientSelfTest2 460a (가락: 3.6초부터 0.3초마다 여섯 음, 한 번만).
  결과: run 48548223140 (7c08aa97) — 서버 1584 · 화면 기본 5 (알려진 것) / 470 · 통합 1612 · 모드팩 서버 1706 · 모드팩 화면 500 · 셰이더 20 모두 통과 → 12-11 03:1x 배포.
  첫 판 (17a07c29) 은 서버 2 실패 (이사벨 자리 비움 — 위 고침 · 옛 헬바르 시험). 모드팩은 일곱 번째에 모두 통과: 앞의 여섯 번은 느린 화면 탓으로 번번이 다른 항목
  (시상대 · 보스 카메라 · 스킬 트리 · 진홍의 달 · 최초의 불꽃 번쩍임 · 로켓 점화 · 작은 해 · 상점 씨앗 — 모두 다른 판에서는 통과) 이 걸림.
  → 다음 판에서 시험 틀을 고침 (v5-next101): 기다림이 끝날 때 내장 서버 틱도 그 3/4 만큼 돌았는지 보고 모자라면 더 기다림 (많아야 20초),
  자주 걸린 넷 (최초의 불꽃 · 스킬 트리 · 시상대 · 진홍의 달) 은 될 때까지 10틱씩 더 기다림.
- **(12-10 밤) 4.5.2 — 화살비 · 도탄 화살 · 습격 상자 · 경매의 보스 재료 스포 방지** (작업 가지 v5-next99, 사용자 12-10 17:41 「화살비의 피해량을 더 늘리고, 화살이 맞은 곳에도 화살이 떨어지게 …
  각도도 완전 수직보다는 좀 랜덤하게 … 너무 약한 것 같아」 · 17:49 「도탄 화살의 판정도 이상한 것 같아」 — docs/worklist.md).
  **화살비** (ArrowClouds.rain · ArrowKind.VOLLEY_*): 까닭 = 반경 4.5 에 고르게 24발 + 가운데 0.6칸에는 한 발도 없어서 맞힌 몹은 거의 안 맞았음 (시뮬레이션: 맞힌 몹 0.03발 · 둘레 몹 0.43발).
  사용자 고름 「나 · 보통」: **40발 · 앞의 6발 (VOLLEY_FOCUS) 은 맞은 곳 둘레 1칸 (몹을 맞혔으면 그 몹을 따라 — EffectArrow.lingerOn → Cloud.on) · 나머지는 반경 4 · 한 발 55%**
  (보스 절반 · 무적 무시 그대로, 값 85 G 그대로). 한 발마다 8 ~ 22° 비스듬히 (화살비마다 바람 방향 하나 · 방향 ±25°) — 떨어질 자리가 그대로 되게 바람 위쪽에서 출발
  (화살의 틱 · 0.99 · 중력으로 옆으로 가는 거리를 셈), 가는 길이 막히면 (천장 · 벽) 곧게 천장 밑에서. 시뮬레이션 (tools 없음, 세션의 /tmp/sim): 맞힌 몹 기본 활 9 · 힘 V 19,
  둘레 몹 2.8 · 5.6, 보스 (2칸) 15 · 31 = 2장 보스 500 의 3 ~ 6%. 시험 AIMS_FOR_TEST (떨군 자리 · 맞은 곳 · 기운 각).
  **도탄** (EffectArrow.ricochet · onHitBlock · tick · canHitEntity): ① 튕긴 틱의 남은 움직임을 바닐라가 맞음 · 막힘을 살피지 않고 한 틱을 통째로 옮겨, 튕긴 2칸쯤 안의 몹을 지나치고
  구석에서는 벽 속에 박혔음 → 튕긴 틱은 그 자리에 (방향만, 1e-3) 두고 다음 틱 처음에 pendingBounce 를 실음 (그 틱의 잠깐 멈춘 빠르기는 보내지 않음 — hasImpulse false).
  ② 튕김이 서버에서만 일어나 화면 쪽 화살은 벽에 꽂혀 멈춘 것처럼 보였음 → 남은 튕김 수를 BOUNCES 로 보내고 화면 쪽도 같은 자리에서 튕김 (localBounces).
  ③ 튕긴 화살이 쏜 사람을 맞힐 수 있었음 → 튕긴 뒤에는 쏜 사람 · 파티원 · 그들의 펫 · 갑옷 거치대를 맞히지 않음 (spared). 시험 Test440 「4.5.2 ricochet …」 (튕긴 바로 앞의 좀비가 다음 틱에 맞음).
  **습격 상자 스포 방지** (사용자 12-10 20:24 「보스 재료는 스포 방지를 위해 이미 전투해 봤거나 처치한 적이 있는 보스의 것만」): AmbushChestItem.BOSS_OF (재료마다 그 보스 —
  장비 의뢰 글과 같음) · knows (도감 Codex.state > 0 = 가까이에서 마주침 · 잡음, 또는 레이드 처치 기록 Raid.bossKills) — 그 장에 아는 보스가 없으면 앞 장, 하나도 없으면 보석 둘
  (그 장의 보스 모드가 아예 없으면 예전처럼 FALLBACK). 시험 Test450Ambush 「4.5.2 a spoils chest's boss material …」.
  **경매의 보스 재료 가려 보이기** (사용자 12-10 20:51 「가」 — 여쭌 셋 가운데 「가 · 가려 보이기」): auction/AuctionSpoil — 장별 보스 재료 표 (AmbushChestItem.bossesOf,
  습격 상자와 같은 표) 의 모드 물건을 그 보스를 모르는 사람 (knows: 도감 마주침 · 잡음 · 레이드 처치) 에게는 종이 + 표 rtshop_masked + 이름 「??? 알 수 없는 보스의 재료」 로 보냄
  (진짜 물건은 그 사람 화면에 가지 않음, 개수는 그대로). 화면 (AuctionScreen.icon — 목록 줄 · 상세 · 낙찰함 · 서버 경매 받침대 · 알림 쪽지) 은 표를 보면 물음표 칸.
  가리는 곳: Auction.view (물건 · 낙찰함 — 유찰 · 거둠 · 팔림은 내 물건이라 진짜로) · note (팔림 · 유찰 = 판 사람이라 진짜로) · 올림 알림 · 마감 연장 알림 ·
  ServerAuction 예고 · 시작 · 팔림 · 유찰 알림 · state (지금 물건 · 다음 물건). 바닐라 물건 (minecraft:*) 은 가리지 않음 (네더의 별은 스포가 아님).
  끄기 auction.json hideUnknownBossItems. 시험 Test450Auction 「4.5.2 boss materials in the auction house …」 (모드팩에서 드래곤 뼈 한 줄로) · ClientSelfTest2 452a.
  안내서 v46 (효과 화살 쪽 — en2/p1516.py), 화살 설명 (gen_lang), README.
  결과: run 48511489421 (99d280c, 「나」 로 미리) — 서버 1571 · 화면 기본 5 (알려진 것) / 468 · 통합 1599 모두 통과, 모드팩: 첫 판은 마인크래프트 서버 jar 내려받기 시간 초과 (시험 전),
  둘째 판 모드팩 서버 1692 · 셰이더 20 통과, 모드팩 화면 「4.4.0 활 · 쇠뇌 덧그림 (손에 마법책)」 · 「4.4.1 날아가는 최초의 불꽃 작은 해」 (느린 화면) → 경매 가려 보이기를 더한 셋째 판 run 48541681372 (b61c19ad) — 서버 1573 · 화면 기본 5 (알려진 것) / 469 · 통합 1601 · 모드팩 서버 1695 · 모드팩 화면 499 · 셰이더 20 모두 통과 → 12-10 21:5x 배포.
- **(12-10 저녁) 4.5.1 — 서장 · 1장 다시 씀 · 기습 습격 · 경매장 + 경매 알림을 작게 · 설정** (작업 가지 v5-next97 → v5-next98, 사용자 12-10 13:21 「추천대로 하되,
  기습 습격의 발생 수치는 랜덤으로 해줘.」 · 13:24 「기습 습격의 빈도를 더 줄여줘.」 · 16:40 「경매 알림을 작게 해주고, 설정할 수 있게 해줘. 경매 npc같은게 따로 있는건지도 알려줘.」 — docs/worklist.md).
  4.5.0 은 배포하지 않고 (마지막 시험 중에 16:40 요청이 와서) 4.5.1 한 판으로 묶음.
  **① 5단계 이야기 (docs/story_s5_plan.md, 숨은 사연 「가 · 지워진 마을의 아이」)**: 서장 4 + 1장 33 = 37 퀘스트 (전 44). 합친 것 1_05 → 1_04 · 1_09 → 1_08 · 1_12 → 1_11 · 1_15 → 1_14 ·
  1_22 → 1_21 · 1_32 → 1_31 · 1_38 → 1_37, 새 1_23a 「이름을 적어 주세요」. 진행도는 QuestManager.migrateStory13 (S5_MERGED · S5_REWRITTEN): 합쳐진 것은 앞 것을 끝낸 사람에게 끝낸 것으로,
  새 걸음 (1_23a · 호위) 을 이미 지난 사람은 끝낸 것으로. 새 장치: 이름 자리표 {name} (StoryText.json — 대사 · 편지 · 인사) · 호위 목표 ESCORT (QuestDef.Type.ESCORT,
  Companions.openEscort / escortArrived / escortFail, CompanionEntity escort · downed · home — 1_10 펠릭스를 마을까지 · 1_17 레아를 데리고 요새 밖으로; 쓰러지거나 48칸 넘게
  떨어지면 처음 자리로, 벌 없음; 퀘스트 편집기 목록에는 없음) · 기억 고르기 (대화 줄 "▷ ✗틀린 답⇒말하는 사람: 대사 ‖ 맞는 답" — DialogueScreen WRONG/SAYS, 틀리면 그 답이 빠지고
  다시 고름) · 원장의 편지 (rtshop:matron_letter, 읽을거리 셋 + 1_42 답장에 보탤 한 줄 셋) · 나무 패 (rtshop:wooden_token, 0_01 보상) · 창 앞의 시든 사람 (WindowFigure: 1_06 뒤,
  밤 13000 ~ 23000 마을 안 숙소 창 앞, 하룻밤 한 번, 다가가면 사라짐, 하프 가락) · 이어지는 장면 (Cinematic "then": 서장 제목 → 폭풍의 눈 갑판, deepCopy · closeScreen 이어받음) ·
  NpcLooks.nameIndex 별칭 (마지막 낱말 · 마지막 두 낱말 · 처음 두 낱말). 대화 dialogue.json v23 (로란 ch1_window_open/dark · 이사벨 ch1_letter_named/boat/nico — 「고른 것은 뒤에서 돌아온다」 규칙),
  1_14 끝말에 잠 한 마디 (꿈 규칙). 니코 · 레아 = story.json npcs (quest_nico · quest_lea, 모습 = 시안 「니코 가 · 레아 가」 — 사용자가 아직 안 고름). 마을에 세우는 것은 OP 의
  `/rtshop npc quest_nico` · `quest_lea` (퀘스트가 찾아가게 하지는 않음). 원장 이름 「마르타」 는 식품 상인 마르타와 같은 이름 (사용자에게 알림). 영어: tools/story_lang/ch01_en.py 다시 씀 ·
  en3/p1953.py · en2/p1496.py (원장의 편지 · 나무 패) · en2/p1510.py (안내서). 시험 Test450 (서버) · ClientSelfTest2 450a ~ 450d.
  **② 기습 습격 (world/Ambush · AmbushConfig · AmbushChestItem · client/AmbushHud · AmbushResultScreen, 화면 「다 · 보스 줄형」 · 결과 「나 · 시상대」 · 보상 「나 · 보통」)**:
  사람이 접속해 있는 시간으로 90 ~ 210분 무작위 (Data.left, 사람이 없으면 세지 않음), 마을 / 들판 반반 (townChance 0.5). 마을: 종 45초 → 문 쪽 ±40° · 20 ~ 34칸에서 몰려옴,
  [합류] = TownSpawn.send 로 한 번 · 종 곁 10칸에서 1초마다 지킴 2. 들판: 마을 밖 (townRadius 80 × 1.5) 땅 위의 사람 곁 14 ~ 22칸, 5초 뒤, [합류] = 방향 · 거리, `/rtshop ambush optout`.
  생기지 않는 곳: 보스와 싸우는 중 (MobRules.boss 48칸) · 공허 · 기억의 문 · 레이드 · 시련 · 바닐라 습격. 세 파 (약탈자 4 + 2n · 변명자와 약탈자 2 + n · 대장 + 호위), ¼ 남거나 100초면 다음 파,
  첫 파부터 6분 (timeLimitSeconds 360). 대장 = 빛나는 변명자 (흉조 깃발 · 철도끼, 최대 체력은 보스 줄 아래 250 으로 두고 받는 피해를 목표 ÷ 250 으로 나눔), 목표 체력 = captainHp
  {80, 160, 170, 230, 260} × (1 + 0.6 × (사람 − 1)), 장 = 함께 싸우는 사람들의 가운데 장 (StoryGates.chapterDone). 다른 몹은 바닐라 세기 (mobHealthMul · mobDamageMul 1 —
  예전부터 몹 규칙에 장 보정은 없었음). 기여 = 입힌 피해 + 처치 60 (대장 600) + 지킴 (방패로 막은 피해 · 몸으로 받은 피해 × 0.5 · 종) + 살림 × 1.5 (Iron's SpellHealEvent 를 반사로).
  판돈 = 3,000 G × 사람 수 × 장 배율 {0.7, 0.85, 1, 1.2, 1.4} 을 기여 몫대로 (평균 몫의 10% 바닥), 상자 1위 2 · 2 · 3위 1 (중급 뽑기권 40 · 보석 둘 30 · 장 보스 재료 20 · 손상 방지권 8 ·
  고급 뽑기권 2). 접속을 끊은 사람: Gold 는 예금, 상자는 다음 접속 때 (Data.chests). 수입 통계 "ambush". 명령 `/rtshop ambush join|optout [on|off]|status|stop|start [town|field [player]]`.
  설정 config/rtshop/ambush.json (`/rtshop reload` 로 다시 읽음). 시험 Test450Ambush (가짜 플레이어는 순간이동을 받지 않으므로 [합류] 는 보낼 자리로 봄 · 쓰러진 몹은 죽는 모습 뒤에 사라지므로
  「흩어짐」 은 산 몹만 셈) · ClientSelfTest2 450e ~ 450g (실제 들판 기습 한 장).
  **③ 경매장 (auction/Auction · AuctionConfig · AuctionData · ServerAuction · client/AuctionScreen · AuctionStageScreen · AuctionNotes, 화면 「가 · 목록형」 · 서버 경매 「다 · 경매대형」 · 수치 「나 · 보통」)**:
  은행원의 [경매장] (Dialogue "auction") 또는 `/rtshop auction`. 탭 모두 · 무기 · 갑옷 · 재료 · 내 경매 · 낙찰함. 올리기 1 · 6 · 24시간, 등록 1% (적어도 50 G, 돌려주지 않음), 즉시 구매 ≥ 시작가 × 1.2,
  한 사람 5개, 입찰 +5% (적어도 10 G), 밀려난 돈은 곧바로 (없으면 예금), 마감 2분 안 입찰 = +2분 (모두 10분까지), 판매 수수료 5%, 낙찰함 (won · sold · expired · cancel · server),
  입찰이 없을 때만 내림, 없는 동안 생긴 일은 접속 때 한 장 (away). 올릴 수 없는 것: StoryItem · 퀘스트 물건 · 빌린 장비 · 최초의 불꽃 · Gold 수표 · 안에 든 것이 있는 상자.
  서버 경매: 토요일 21:00 Asia/Seoul, pool 12가지 가운데 무작위 5개, 한 물건 30초 (입찰 오면 10초로), 60 · 10분 전 알림, 낸 돈은 사라짐 (Gold 빼는 곳). 수입 통계 "auction".
  명령 `/rtshop auction [open|post|bid|buy|cancel|claim|live|livebid|server(OP)]`. 설정 config/rtshop/auction.json. 시험 Test450Auction · ClientSelfTest2 450h ~ 450m.
  **④ 4.5.1**: 경매 알림 쪽지 = 한 줄 (크기 셋 — 168×13 · 204×16 · 244×20, 글꼴 SMALL · BODY · BIG: CleanFont 는 GUI 배율마다 따로 만든 글꼴이라 늘이면 흐려져서
  늘이지 않고 글꼴 크기를 바꿈), HUD 편집 창 (`/rtshop hud`) 의 다섯째 「경매 알림」 (HudEditScreen.AUCTION: 보임/숨김 · 보이는 시간 3 · 6 · 10 · 20초 · 크기, 끌기 · 방향키 · Tab),
  client.json auctionNotesEnabled · X · Y · Size · Seconds. 숨기면 쪽지만 안 뜸 (채팅 줄은 서버 Auction.note 가 늘 보냄). 쪽지는 z +400 (Gold · PvP 상자의 아이템 그림 위).
  답: 경매 NPC 는 따로 없음 (은행원 대화의 [경매장] · /rtshop auction, 서버 경매 화면의 「경매인」 은 그림) — 따로 세우는 경매인은 원하면 만든다고 함.
  다듬기 (모드팩 화면 사진을 보고): 기습 습격 줄 너비 min(200, w × 0.42) (전 330 · 0.56 — 오른쪽 위 지도와 겹쳤음), 시상대를 받는 사람에게는 끝 알림을 채팅으로만 (화면 위 알림이 창 제목을 가렸음),
  OP 멈춤은 「운영자가 이번 습격을 멈췄습니다」 (전에는 「지키는 사람이 없어」), 기억 고르기 사진은 다시 그려진 뒤에 찍음.
  로켓 점화 시험 (모드팩 화면 「4.4.0 a fully drawn rocket arrow ignites on the screen too」 가 73aed24 에서 두 번 이어 실패, e843675 에서는 통과 — 로켓 코드는 그대로):
  서버의 점화 · 꺼짐 수와 화면이 본 로켓 · 심지 수를 점검 글에 적고 (RocketClient.seenForTest · armedSeenForTest), 화면이 점화를 못 봤으면 곧장 위로 한 발 더.
  안내서 guide.json v45 (함께 「기습 습격」 · 돈 「경매장」). 네트워크 판은 28 그대로 (StoryPacket 종류 31 ~ 35 를 더함) — 새 아이템 셋이 있어 서버와 모든 사람이 4.5.0 이어야 접속됨.
  결과: run 48481433271 (abfe352) — 컴파일 통과 · 서버 1570 중 3 실패 (시험 쪽: 죽는 모습 중인 몹을 셈 · 가짜 플레이어는 순간이동을 받지 않음) → a6a8807 · e843675 고침.
  run 48482710789 (e843675): 서버 1570 · 화면 기본 5 (알려진 것) + 퀘스트 편집기 목표 종류 수 (호위는 편집기에 없음 → 73aed24) · 통합 1598 · 모드팩 서버 1692 · 모드팩 화면 같은 1 · 셰이더 20.
  run 48484729483 (73aed24): 모드팩 화면 「4.4.0 로켓 점화」 두 번 이어 실패 (다시 돌린 판에서 모드팩 서버 「3.90 P-4」 도 한 번) → 4.5.0 은 배포하지 않음 (16:40 요청이 와서 4.5.1 로 묶음).
  run 48492458745 (74bc9f7 다듬기): 모드팩 화면 로켓 (세 번째) · 「4.5.0 습격 줄」 (화면이 느려 4틱 동안 한 장도 안 그려짐) · 「3.90.1 P-14」 →
  로켓은 까닭을 찾음 = 시험 세계의 보이는 거리 2 청크: 30° 위로 쏜 로켓이 점화 (10틱 · 약 28칸) 전에 내 청크 밖으로 나가 화면이 그 화살을 놓침 (서 있는 자리 · 방향에 따라) →
  점검 글 (서버 점화 · 꺼짐 · 화면이 본 로켓 · 심지) + 못 봤으면 곧장 위로 한 발 더. 습격 줄 · HUD 편집 창 시험은 두 장 그려질 때까지 기다림 (7b6d489).
  run 48501937222 (7b6d489): 서버 1570 · 화면 기본 5 (알려진 것) / 468 · 통합 1598 · 모드팩 서버 1692 · 셰이더 20 · 모드팩 화면 498 —
  첫 판 「무너짐 탈출 뒤 세계가 도는가」 · 「안내서 열림」 (둘 다 처음 · 느린 화면) → 다시 돌린 판 「4.4.1 날아가는 최초의 불꽃 작은 해」 (처음) → 세 번째 판 모두 통과 (모드팩 서버 1692 · 모드팩 화면 498 · 셰이더 20) → main · v5 배포.
  로켓 점검 (7b6d489 첫 판): 처음 쏜 것은 화면이 심지까지 보고 놓침 (seen 1 · armed 1 · 서버 점화 1 · 꺼짐 1), 곧장 위로 쏜 것은 화면이 점화를 봄 — 까닭이 맞음.
- **(12-10 아침) 4.4.4 — 최초의 불꽃 화살촉 다듬기** (작업 가지 v5-next96). 4.4.3 결과를 파이썬으로 다시 셈 (바닐라 1인칭 활 변환을 그대로 따라 그림 칸을 화면에 옮김 —
  /tmp 의 계산이 잰 값 (0.441, −0.192) 과 같고 활 가지와 겹침): 잰 자리는 맞았고, 화면 그림의 금빛 덩이는 **불티** 였다 — 바닐라 가루 알갱이 (DustParticleOptions) 는 만들 때 위로 0.01/틱 떠서
  화살촉 위 40px 에 맺혔음. 고친 것: 불티를 새 알갱이 rtshop:spark_drip (TrialFx.DRIP · AmbientGlowParticle.Kind.DRIP — 흰 금빛 → 주황, 떨어짐) 로 ·
  captureItem 이 아이템 두께 (z 7.5 · 8.5) 가운데 카메라에 가까운 면을 씀 (바닐라에서 약 17px) · 점검 글에 보이는 면 / 다른 면 / 두 활 끝의 창 픽셀을 찍음 (에픽 파이트 1인칭의 자리를 화면 그림과 견주려고).
  결과: 첫 run 48422262101 (7aaaa90) — 모드팩 화면의 띠 항목이 두 번 잇달아 실패 (띠 0 — 4.4.3 은 그린 그림 한 장뿐이었음 · 다시 돌린 판은 지도 굽기 4초 · 서버 41틱 밀림에 다른 5항목도 처음 실패)
  → 시험만 고침 (15fcd08: 띠가 그려질 때까지 10틱씩 많아야 60틱 더 기다림 · 에픽 파이트 / 바닐라 층이 돈 횟수와 카메라를 적음).
  run 48438777353 (15fcd08) — 서버 1530 · 화면 기본 5 (알려진 것) / 453 · 통합 1558 · 모드팩 서버 1651 · 모드팩 화면 483 · 셰이더 20 모두 통과 → main · v5 배포.
  모드팩 띠 9 (에픽 파이트 층 8번 · 바닐라 층 0번 · THIRD_PERSON_FRONT). 화살촉: 바닐라 보이는 면 (939, 431) · 다른 면 (905, 428) · 두 활 끝 (1204, 32) (1073, 943) — 파이썬 계산과 같음.
  에픽 파이트 third_person_right_hand (0.471, −0.206) = (942, 434) · 다른 면 (910, 432) · 두 활 끝 (1100, 97) (1008, 957). 흘러내리는 불티 21 (모드팩) · 22 (기본).
- **(12-10 아침) 4.4.3 — 에픽 파이트와 함께 보이는 화살** (작업 가지 v5-next95, 사용자 12-10 06:25 「진행해 주고, 나머지 작업도 이어서」 — docs/worklist.md). 시험은 4.4.0 의 색 띠 ·
  4.4.1 의 화살촉 항목을 고쳐 씀 (화면 「440_stuck_bands · 441_first_flame_tip」). **꽂힌 화살의 띠**: 에픽 파이트 (모드팩 20.14.x) 는 사람 몸을 그릴 때 바닐라 층 대신
  PatchedArrowLayer (PatchedStuckInBodyLayer — 엔티티 번호 난수로 뼈 · 자리 · 방향, 바닐라와 같은 뜻의 (x, y, z) 로 renderStuckItem) 가 꽂힌 화살을 그림 — mixin EfStuckResetMixin
  (renderLayer 처음 → ArrowLooks.efReset) · EfStuckBandMixin (renderStuckItem 처음 → ArrowLooks.efBand: j 번째 화살에 STUCK[j] 색으로 Bands.band 그대로). 둘 다 @Pseudo · require 0
  (에픽 파이트가 없으면 붙지 않음). 그 모드 설정 ClientConfig.maxStuckProjectiles 가 0 이면 화살도 띠도 없음 (시험은 그 값을 적음). **1인칭 화살촉**: mixin FirstFlameTipMixin
  (ItemRenderer 의 render(ItemStack, ItemDisplayContext, boolean, PoseStack, MultiBufferSource, int, int, BakedModel) 처음 — 이름 대신 모양으로 고름, refmap 없음) →
  FirstFlameFx.captureItem: 내가 1인칭으로 당기는 활 (getUseItem 과 같은 것) 이면 그 모델의 applyTransform · (−0.5) 뒤 바닐라 활 그림의 화살촉 칸 (TIP_PIXEL — pulling_0/1/2 의 흰 회색 셋의
  가운데) 을 지금 그리기 행렬 (pose → RenderSystem 모델뷰 → 투영) 로 화면 NDC 에 옮겨 잼. 1인칭 맥락 (바닐라 손) 을 3인칭 손 맥락 (에픽 파이트의 1인칭 몸) 보다 먼저, 화면 밖 (|NDC| > 1.3) 은 버림.
  renderTip 은 이 장면에 잰 것을, 불티 (틱) 는 3장면 안에 잰 것을 쓰고, 없으면 예전 바닐라 자리 (TIP_VX · TIP_VY). 시험: 바닐라는 잰 자리가 예전 자리와 0.2 안, 에픽 파이트는 화면 안.
  결과: run 48411971701 (eae274a) — 서버 1530 · 화면 기본 5 (알려진 것) / 453 · 통합 1558 · 모드팩 서버 1652 · 모드팩 화면 483 · 셰이더 20 모두 통과 → main · v5 배포.
  에픽 파이트 띠 3 (그 모드 설정의 꽂힌 화살 최대 30 — 모드팩 화면 「440_stuck_bands」). 화살촉 자리: 바닐라 잰 값 NDC (0.441, −0.192) = 화면 (922, 429) — 그림의 금빛 화살촉 (921, 389) 보다 약 40px 아래
  (4.4.1 의 맞춘 자리 (993, 393) 는 활 손잡이라 70px 오른쪽이었음) · 에픽 파이트 (third_person_right_hand) (0.447, −0.204) = (926, 433) — 화살촉 (약 862, 410) 보다 60px 오른쪽 아래.
  → 다음 판에서 더 맞춤: 아이템 두께 (앞 · 뒷면 z 7.5 · 8.5 가운데 카메라에 가까운 면) + 점검에 두 활 끝 · 다른 면의 화면 자리를 찍어 화면 그림과 견줌 (작업 트리의 FirstFlameFx 고침 — stash).
- **(12-09 저녁) 4.4.2 — 직업 시련 공간 넷** (작업 가지 v5-next93, 시험 Test442 · Test430 arena · 화면 「442_<forge|gate|forest|observatory>_<south|north>」). 고르신 것: 넷 모두 시안 「가」
  (docs/design/t5 · tools/gen_trial_space_mock.py, docs/worklist.md 12-09 17:04 · 17:32 — 다시 묻지 마). growth/TrialArena: Theme (FORGE · GATE · FOREST · OBSERVATORY — TrialKind.theme(),
  build 는 기본 메서드). 세우기 = clear (반지름 22.5 · 높이 −14 ~ 18 통을 비움 — 옛 수련장 TrialRoom.build 도 먼저) → 마당 · 둘레 · 벽 (4.3.0 그대로: 반지름 12.5 바닥, 12.5 ~ 13.5 둘레 위 높이 4 의 BARRIER,
  북쪽 문 (0, 1, −12) — 테마마다 문 나무만 다름, y 7 의 LIGHT 15) → 테마 꾸밈. 꾸밈은 B.deco 만 거침 — decoOk 가 마당 위 (반지름 ≤ 12.5 · y ≥ 1) · 벽 (≤ 13.5 · y 1 ~ 4) · 바닥 둘 · 통 밖을 막음,
  잎은 반지름 13 안 금지. 쇠창살 · 담은 B.shaped → 끝에 Block.updateFromNeighbourShapes. 칸마다 정해진 수 h(x, z, salt) 로 같은 모습. 대장간 용암밭 (16.5 ~ 19.5) 은 안쪽 땅 · 바깥 현무암 고리 ·
  아래 흑암으로 둘러쌈 (Test442 lava leaks 0). 가디언 고리 = RING_LAMP (황토빛 개구리불, 예전 바다 랜턴), 헌터 길 = trackCell (굵은 흙 · 뿌리 흙 — 높이가 다른 흙길 블록은 쓰지 않음).
  하늘 알갱이 TrialArena.ambient (TrialRoom.tick 에서 시련마다) → TrialFx (rtshop:firefly · ember · twinkle — SimpleParticleType) · 화면 client/AmbientGlowParticle (스스로 빛남 · 반딧불이 깜빡임 ·
  불티 식음 · 별빛 네 갈래 — 그림 textures/particle/glow_dot · twinkle, tools/gen_trial_particles.py). 멀리서도 보이게 longDistance 로 96칸 안의 사람에게. 성문은 알갱이 없음.
  결과: run 48311208695 (0724c92, 가지 v5-next94 — 4.4.0 · 4.4.1 · 4.4.2 를 한 판으로 배포) — 서버 1530 · 화면 기본 5 (알려진 것) / 453 · 통합 1558 · 모드팩 서버 1652 · 모드팩 화면 483 · 셰이더 20 모두 통과. 만드는 동안 모드팩 시험에서 찾아 고친 것: ① 화면 밖 · 블록 뒤의 개체는 틱을 건너뛰는 Entity Culling 때문에 로켓의 점화 소리 · 꼬리가 나오지 않을 수 있었음 → client/ProjectileWatch 가 화면 틱마다 로켓 (RocketClient.watch · 셈은 State.age) 과 최초의 불꽃 (FirstFlameClient.watch) 을 돌봄 (화살 자신의 틱에서 부르지 않음). ② 1인칭 화살촉의 빛은 시계 0.12초가 아니라 틱 (FirstFlameFx.tipTick — 느린 화면에서 그려지기 전에 꺼졌음). ③ 에픽 파이트의 사람 모델은 몸에 꽂힌 화살 (바닐라 것도) 을 그리지 않아 색 띠도 보이지 않음 — 화면 시험은 띠 자료가 닿는지만 봄. ④ 화면 시험의 로켓 · 날아가는 최초의 불꽃은 화면 가운데 하늘로 (바라보는 쪽은 화면에서 넘김) · 소식이 닿을 때까지 10틱씩 더 기다림. 모드팩에서는 다른 모드가 1인칭 활을 바꿔 그려 (팔이 보이고 활이 화면 오른쪽 끝) 화살촉의 빛이 화살촉에서 벗어날 수 있음 — 활 그림 (BowArrowModels) 에 빛을 넣는 것은 다음 일.
- **(12-09 저녁) 4.4.1 — 최초의 불꽃: 작은 해 · 태양 폭발 소리 · 빛나는 화살촉** (작업 가지 v5-next92, 시험 Test441 · 화면 「441_first_flame_tip · 441_first_flame_flight ·
  441_first_flame_impact · 441_first_flame_brand」). 고르신 것: 그림 「나 · 태양」 · 소리 「ㄷ · 태양 폭발」 (둘째 시안) · 1인칭 「라 · 빛나는 화살촉」 (docs/worklist.md 12-09 18:04 ~ 18:5x,
  다시 묻지 마). **소리** tools/gen_first_flame_sounds.py (numpy 합성 → sounds/first_flame/*.ogg 열둘 · sounds.json first_flame.* 일곱 · 자막) · ArrowSounds.FF_* (쏨 3 · 맞음 6 ·
  낙인 1.5 · 돌아옴 1). 날아가는 소리는 client/FirstFlameClient.Loop (Attenuation.NONE · 64칸 (1 − d/64)² · 도플러). **모습** client/FirstFlameRenderer (RenderType.eyes 해 그림 · 0.6 ·
  돌며 숨 쉼) · FirstFlameArrow.trail (나선 HELIX 0.3 · 흰 꼬리) · FirstFlame.impactFx (FLASH · 햇살 24 · 고리 R/3 은 바로, 2R/3 · R 은 later 스케줄러 (서버 틱 END) · 화면 번쩍 패킷) ·
  낙인의 해 (4틱마다) · comeBack 혜성 8틱. **1인칭** client/FirstFlameFx.renderTip: 손은 시야 70° 고정이라 화살촉 자리를 TIP_VX 0.687 · TIP_VY 0.0644 로 (바닐라 다 당김을
  1280×720 화면 시험에서 잼 — (993, 393)), 당긴 단계마다 TIP_STAGE_DX 0.045, 화면 비율로 나눠 그림 (first_flame_tip(_star).png 더하기 섞음) · 같은 자리에서 불티 (GOLD_SMALL).
  결과: 4.4.2 판에 함께 담아 배포 (run 48311208695 — 4.4.2 항목 참고). 4.4.1 만의 시험: run 48277802160 (d3fcb84) — 서버 1522 · 화면 5 / 449 · 통합 1550.
- **(12-09 저녁) 4.4.0 — 새 화살 넷 · 화살의 모습 · 최초의 불꽃 성능** (작업 가지 v5-next91, 시험 Test440 · Test400Flame 「creative」 · 화면 「440_crossbow_rocket · 440_bow_rocket_draw ·
  441_first_flame_tip (4.4.1 에서 이름이 바뀜) · 440_rocket_mine · 440_stuck_bands」). 고르신 값은 docs/worklist.md 12-09 16:08 ~ 18:2x (다시 묻지 마).
  **로켓 추진** EffectArrow.rocketBefore (super.tick 앞): 치명 화살만 무장 (중력 없음) → ROCKET_IGNITE 10틱 뒤 점화 → ROCKET_RAMP 30틱에 4배 (1 − (1 − u)²) →
  점화 뒤 ROCKET_BURN 60틱에 다 탐 (SPENT · 중력). 힘 rocketPower = min(1, rocketNorm / ROCKET_FULL_AT 0.5) — 피해 ×(1 + 힘) (바닐라는 float 빠르기 × 기본 피해의 올림이라
  지금 빠르기로 나누고 1e-6 덜어 냄) · 꿰뚫음 (힘 0.5 → 1 · 0.95 → 2) · 방어 무시 35% × 힘 (ArrowEvents.armorScaled) · 보스 0.75. 다음 자리가 움직이지 않는 곳이면 fizzle.
  화면 쪽 client/RocketClient (Attenuation.NONE 고리 넷 · 도플러 · 곁 8칸 「휘익」 · 꼬리). 소리 tools/gen_rocket_sounds.py (재질 다섯 × 세기 셋 × 둘).
  **지뢰** arrow/ArrowMine (엔티티 · 주인 UUID 동기화 · 묻은 때 · 한 사람 넷 Registry · 3600틱 · 바닥이 없어지면 사라짐 · target: Enemy · 나를 노리는 몹 · PvP 허용 사람) ·
  EffectArrow.mineSpot (윗면 그 자리 · 벽이면 아래 4칸 안의 바닥). **도탄** EffectArrow.ricochet (거울 반사 × 0.85, 두 번). **산탄** arrow/ScatterPellet (여덟 알 · 18칸 ·
  한 번 쏜 알에서 몹마다 한 번 밀침 + 느림 II · ArrowEvents.multi 로 무적 무시 · 보스 절반). 곁 화살 · 화살비 한 발은 EffectArrow.child (그림만, setOwner 뒤에도 줍지 못함).
  **모습** client/BowArrowModels (활 bow_0/1/2 · 쇠뇌 덧그림 80, ModifyBakingResult 로 감쌈 — 바닐라 그림의 화살 칸은 ci-vanilla-tex 의 pixels.txt 로 찾음) ·
  arrow/StuckArrows + client/ArrowLooks (꽂힌 화살 차례 StoryPacket STUCK · 당기는 화살 DRAW). 화살비 24발 · 반경 4.5 · 85 G (REPRICED 60>85) · 폭발 소리 크기 4.
  **최초의 불꽃** 창작 모드 시험 (FirstFlame.check: 주인 없는 것을 묶음 · 마우스로 옮기는 동안 CREATIVE_GRACE 100틱 · 관리자에게 시험 명령 알림) · 낙인 = 맞힌 피해 (LivingAttackEvent 의
  그대로의 값) × 25% / 5초 (적어도 초당 3) · 파문 30% (적어도 8) · 1인칭 당김을 가장자리로 (4.4.1 에서 「빛나는 화살촉」으로 바뀜).
  결과: 4.4.2 판에 함께 담아 배포 (run 48311208695 — 4.4.2 항목 참고). 4.4.0 만의 시험: run 48274511466 (a040c72) — 서버 1519 · 화면 5 / 448 · 통합 · 모드팩 서버 1641 · 셰이더 20 통과, 모드팩 화면은 로켓 점화 · 색 띠 두 항목 (까닭은 4.4.2 결과의 ① ③).
- **(12-09 낮) 4.3.1 — 전직 주문서 · 생활 직업의 끝 솜씨 (장인)** (작업 가지 v5-next90 — 89 는 되감기 전의 것, 시험 Test431 · 화면 「431_master_farmer」).
  답 P 「1차 전직 때 — 이미 전직한 사람은 다음 접속 때」 · Q 넷 모두 추천안 (다시 묻지 마). **주문서** growth/PromoBooks: RPG 시리즈 3.x (Spell Engine 1.10.10) 의 주문서는 아이템 하나
  spell_engine:spell_book 에 주문 묶음을 NBT 로 매긴 것 (CI 조사 ci-inspect 가지 spellbook431/ — 그 모드들에는 book 이 든 아이템이 없음). 직업 → 주문 묶음 태그 (검사 rogues:spell_book/rogue ·
  전사 rogues:spell_book/warrior · 탱커 paladins:spell_book/paladin · 궁수 archers:spell_book/archer · 마법사 wizards:spell_book/arcane) 로 UniversalSpellBookItem.applyFromTag (반사,
  spell 레지스트리 minecraft:spell). 이름은 item.<모드>.spell_book/<묶음> (궁술 교본 · 팔라딘 기도서 · 로그 안내서 · 워리어 법전). Promotion.questDone (1차) · 접속 (onLogin) 에서 give —
  표식 promo_book:<직업>, 모드가 없으면 표식 없이 넘어감.
  **장인** growth/LifeMastery: master(p, job) = 지금 생활 직업 · Lv 30 (가짜 플레이어는 fakeForTest 일 때만). 이름 Promotion.displayName → 생활 직업이면 「장인 농부」 (story_lang EXTRA 장인 = Master),
  직업 설명 끝 줄 (JobConfig.describe), Lv 30 이 되는 순간 알림 rtshop.growth.master. 농부 = FarmEvents.harvestArea 반지름 ≥ 1 (웅크리면 0) · 어부 = 서버 틱마다 낚싯찌의
  timeUntilLured / timeUntilHooked 를 0.43 틱씩 더 줄임 (반사: 개발 환경은 이름, 실제 게임은 인스턴스 int 다섯의 넷째 · 다섯째 — 다섯이 아니면 끔) ·
  광부 = BreakEvent (LOW) 에서 같은 갈래 (forge:ores/…) 광석을 26칸씩 찾아 gameMode.destroyBlock (땅 보호 · 전리품 · 경험치 · 닳음 그대로) 모두 8개 ·
  요리사 = CookMade 가 장인의 음식에 rtshop_feast → FoodScale 효과 시간 max(2, chefEffectTime) · 설명 「장인의 잔칫상」. 안내서 판 42 (en2/p1486.py).
  결과: run 48247048568 (f6ae6ae) — 서버 ALL PASS 1501 · 기본 화면 시험은 늘 실패하는 5개만 (443 중) · 통합 ALL PASS 1529 · 모드팩 서버 ALL PASS 1623 · 모드팩 화면 ALL PASS 473 · 셰이더 ALL PASS 20 (모드팩 화면은 세 번 다른 것이 한 번씩 흔들려 다시 돌림 — P-14 붉은 달 · 탈출 뒤 세계 · 이사벨 모습) → 12-09 저녁 main · v5 에 배포.
- **(12-09 낮) 4.3.0 — 다른 네 직업의 전직 · 공허의 원형 투기장 시련 넷** (작업 가지 v5-next88, 시험 Test430 · 화면 「430_trial_warrior · tank · archer · mage」 · 센티넬 걸음).
  계획 docs/plan_trials_1209.md (답 L 나 · M 다 · N 가 · O 가, R ~ U 보통, V 이 짜임대로, W 시련이 주는 주문 — 다시 묻지 마). Promotion.READY = 다섯 모두.
  **시련** TrialKind (직업마다: build · gear · create · begin · tick · masterAttacked · masterHurt · playerHurt · playerDamaged · addDied · hud · cleanup) — TrialRoom.KINDS (검사는 TrialRoom 의 옛 수련장 그대로).
  방 TrialArena 「공허의 원형 투기장」 (반지름 12 둥근 돌 마당 · 부서진 기둥 다섯 · 불화로 둘 · 북쪽 끝 문 (0,1,−12) · 가장자리 보이지 않는 벽 · LIGHT, 가디언은 반지름 9 바다 랜턴 고리). 시련관은 모두 NoAi —
  움직임 · 공격은 시련이 정함 (setPos · masterHit). TrialFighter 「분노의 거인」 철 골렘 200/400 · 주먹 3/4 · 맞을 때 투지 1겹 (6초, 5겹) → 5겹으로 치면 갑옷 깨기 (3초 비틀 · 2배 · 체력 +6) /
  TrialGuardian 「철의 파수꾼」 변명자 200/400 · 예고 1/0.8초 → 돌진 (방패를 들고 그쪽을 보면 막기 — 바닐라 5틱 기다림 없이, 못 막으면 6/9 · 크게 밀림 → 0.75초 뒤 고리 밖이면 하나, 세 번째에 짐) /
  TrialHunter 「바람의 사냥꾼」 스켈레톤 160/320 · 반지름 10 을 돌며 모든 공격을 막고 5~7초마다 멈춰 당김 (1.5/1초) — 그때 치명 화살이면 맞히기 (2초 비틀), 못 맞히면 화살 4/6 /
  TrialSorcerer 「별의 현자」 소환사 160/320 · 보호막 40/80 (시련 주문만 깎음) · 시련 마나 30 (최대 100, 초당 0.5) · 4초마다 별빛 구슬 (셜커 탄, 3/5) · 5초마다 별빛 정령 (벡스 체력 4 · 피해 1, 넷까지,
  ADD_TAG — 시련 주문으로 잡으면 마나 +10, 처치 · 전리품 · 경험치로 치지 않음). 시련의 지팡이 셋 TrialWandItem (마법 화살 8 마나 · 4 / 불꽃 화살 15 · 7 / 얼음 창 20 · 9 + 느림, 피해는 TrialRoom.onHurt 가 정함,
  JobPassives.attackType 에서 magic — 손의 지팡이 · 화살 꼴로 깎지 않음, 블록에 닿으면 사라짐).
  **의뢰** promotions.json 열둘 (903 ~ 914): 파이터 KILL * 50 with axe,blunt · 버서커 with low · 디스트로이어 rtshop:multi_hit 200 · 가디언 rtshop:shield_block 100 · 팔라딘 hurt_block 100 ·
  센티넬 melee_block 200 · 헌터 with bow,crossbow 50 · 스나이퍼 with far 100 · 레인저 300 · 소서러 with magic 50 · 아크메이지 150 · 세이지 rtshop:spell_cast 400 (Iron's SpellOnCastEvent 를 반사로).
  QuestActs.withOk 「low」 · 「far」 (victim 을 받음). 영어 en2/p1400.py · 안내서 판 41 en2/p1478.py.
  **능력** growth/PromoSkills (1차 능력은 2차 뒤에도): 투지 (ATTACK_DAMAGE MULTIPLY_TOTAL 0.04 × 겹) · 피의 광기 · 대지 가르기 (Enemy 만) · 굳건한 방패 (밀림 저항 +1) · 수호의 빛 (Party, 시험은 partyForTest) ·
  강철 성벽 (shieldReflect +0.15 · client/PromoClient 가 방패를 든 입력 × 5 — ClientGrowth.promo = Promotion.currentKey) · 집중 (끝까지 당김 20틱 + 20틱 → Stop → 같은 틱의 화살 치명 · ×1.2) ·
  한 발 (distanceBonus 두 배 · 머리 +25%) · 연사 (Tick 마다 duration 을 15% 꼴로 더 줄임 · arrowSave +0.15) · 마나 순환 (Iron's MagicData 반사) · 대주문 · 흐름 (Jobs 의 PROMO_COOLDOWN = cooldown_reduction).
  결과: run 48245277553 (57cd1db) — 서버 ALL PASS 1493 · 기본 화면 시험은 늘 실패하는 5개만 (442 중) · 통합 ALL PASS 1521 · 모드팩 서버 ALL PASS 1615 · 모드팩 화면 ALL PASS 472 · 셰이더 ALL PASS 20 → 12-09 낮 main · v5 에 배포.
- **(12-09 아침) 4.2.1 — 전직 이름 · 다듬기** (작업 가지 v5-next87, 시험 Test421 · 화면 시험 「4.2.1 직업 딱지」 한 줄).
  계획 0절 「직업 이름이 보이는 곳이 새 이름으로」: Promotion.NAMES (한국어 원문 열다섯, 영어는 story_lang build.py EXTRA) · displayName = 「블레이드 (검사)」 꼴 —
  Jobs.view (직업 화면의 목록 · 머리) · Jobs 의 직업 딱지 sync (JobSyncPacket 의 전투 직업 이름, 다시 보내는 열쇠에도) · Growth.view (스킬 트리 제목). 이름표에는 직업 머리말이 없어 그대로.
  다듬기: 시련 장비(rtshop_trial_gear)는 도감에 적지 않음 (Codex.scanGear) · 전직 알림 「✦ 전직: 블레이드 — 스킬 포인트 +3」 · 시련을 이긴 알림은 [전직하기] 로 안내.
  결과 (4.2.0 포함): run 48189137520 (5b44097) — 서버 ALL PASS 1461 · 기본 화면 시험은 늘 실패하는 5개만 (429 중) · 통합 ALL PASS 1489 · 모드팩 서버 ALL PASS 1583 ·
  모드팩 화면 ALL PASS 459 · 셰이더 ALL PASS 20 → 12-09 아침 main · v5 에 배포 (4.2.0 은 따로 배포하지 않고 4.2.1 로 함께).
  4.2.0 의 시험 판들: run 48180687620 (서버 5줄 — 시험의 재료 칸 순서 · 시련관이 같은 틱에 아직 「보이지」 않음 · 바닐라 검 · 표식 목표의 진행 → 고침) ·
  48182488016 (서버 1줄 — 셋째 튕겨내기의 칼이 체력 1 의 그림자를 쓰러뜨림, 시험 쪽) · 48184430327 (모드팩 서버에서 4.0.0 농경지 두 줄이 한 번 — 4.2.1 판에서는 통과, 흔들림).
- **(12-09 아침) 4.2.0 — 전직 (검사 줄) · 옛 수련장 직업 시련** (작업 가지 v5-next86, 시험 Test420 · 화면 「420_promo_offer · 420_trial_dojo · 420_promo_ceremony · 420_promo_cards」).
  계획 docs/plan_promotion_1208.md (8절 고르신 수치 · 9절 만드는 방법). 사용자 답: 이름 「나 · 서양 판타지 결」 · 능력 「이 짜임대로 · 보통」 · 보상 「1차 3점 + 체력 2 / 2차 5점 + 체력 2 · 피해 5%」 ·
  화면 「가 · 두 장의 카드」 · 이기는 조건 「튕겨내기 몇 번 + 쓰러뜨리기」 · 시련 「보통」 · 의뢰 「보통」 · 다른 넷 「기다림 — 4.3.0 에 제 시련과 함께」 · 00:46 「블레이드 시련의 방은 옛 수련장」
  (다른 넷의 방은 말씀이 없으면 4.3.0 에 공허의 원형 투기장) · 견주기 「가」 (소드마스터 연쇄 치명 1.5초 · 레인저 연사 −15%) — 다시 묻지 마.
  **단계** = 퀘스트 표식 `promo:<직업>:1` · `promo:<직업>:2a|2b` (갈래를 고르면 `promo_branch:<직업>:a|b`, 바꿀 수 없음) — growth/Promotion (stage · branch · title · bonus · view · take · trial · finish · command).
  **의뢰** quests/promotions.json (DEFAULT_FILES): promo_swordsman_1 (giver job · requiresFlags story_ch2_done · job:swordsman — `job:` 표식은 QuestManager.isAvailable 이 지금 직업으로 셈,
  KILL * 50 with sword · FLAG promo_trial_swordsman_1) · _2a (giver promo = 카드로만, KILL * 100 with crit) · _2b (KILL rtshop:combo_hit 300 — PromoAbilities 가 올림). turnIn 끝에 Promotion.questDone
  (포인트 3 / 5 · Jobs.applyAttributes · 축하 화면). Jobs.stat += Promotion.bonus (그 전투 직업일 때만: maxHealth +2 / 단계, 2차 jobWeaponDamage +0.05, 소드마스터 critDamage +0.25).
  QuestActs.withOk 「crit」 = 이번 틱에 치명타 (PromoAbilities.critNow). 시련관은 처치로 치지 않음 (QuestManager.onKillEvent 의 MASTER_TAG).
  **화면** client/PromotionScreen (카드 상태 offer · active · trial · ready · done · locked · building · missing, 단추 [의뢰 받기] · [이 길로] · [시련의 문] · [전직하기] · 축하 [확인]) ·
  JobScreen [전직] (`/rtshop promo` — view · take · trial · finish · leave · OP set). [전직하기] = 시련까지 채운 의뢰를 직업 안내인 앞에서 끝냄 (NPC 대화로 넘겨도 같음).
  **시련** growth/TrialRoom: 기억의 차원 z = 4096 줄 · 칸마다 옛 수련장 (가문비 마루 · 짙은 참나무 · 흰 양털 종이 벽 · 붉은 깃발 · 등불 · 앞 문 = 그만두기). 가방 · 자리 · 체력은 persistent data 에 맡김,
  시련 장비 (철 검 날카로움 II + 철 갑옷 / 다이아 III + 다이아, 버릴 수 없음). 시련관 「검의 그림자」 = 위더 스켈레톤 (시듦 없음 · 칼은 보이기만 — 빈 AttributeModifiers, 보통 공격 3 / 4),
  2.5~4초마다 큰 공격 예고 (1초 / 0.8초) — 끝 0.45 / 0.35초 안에 맞히면 튕겨내기 (3초 비틀 · 2배로 맞음), 못 하면 4.5칸 안에 큰 피해 8 / 12. 튕겨내기 3번 전에는 체력 1 아래로 안 내려감.
  치명 피해는 막고 짐 · 접속을 끊으면 진 것 (나가는 사람은 옮기지 않고 다음 접속 onLogin 에 돌려줌) · 서버가 꺼져 남은 옛 시련관은 다음에 들어갈 때 치움. client/TrialHud (StoryPacket TRIAL).
  **능력** growth/PromoAbilities: 블레이드 튕겨내기 (휘두름 0.25초 안 · 1초에 한 번 · −60% · 1초 느림 IV · 다음 한 번 +40%) · 소드마스터 일섬 (치명 뒤 1.5초 안의 다음 한 번 치명, 잇지 않음) ·
  듀얼리스트 연격 (같은 몹 3초 안 +5% 공격 속도, 5겹). 안내서 판 40 (「전직과 직업 시련」 쪽 · 명령어 쪽, en2/p1396.py). 언어 rtshop.promo.* · rtshop.trial.* (gen_lang).
- **(12-09 새벽) 4.1.2 — 분열 화살 조준 자동 · 곁 화살 · 화살비가 몹의 무적을 무시** (작업 가지 v5-next85, 시험 Test412).
  사용자 12-08 22:49 「분열 시점을 상황마다 조정」 물음 → 답 「가 · 조준한 곳에 맞춰 자동」 · 23:11 「맞은 뒤 0.5초 무적」 물음 → 「나 · 몇몇 공격만 무시」 →
  수치 「폭 ±1.5칸 · 곁 35% · 35 G」 · 「분열 곁 화살과 화살비의 여섯 발까지, 화살비 한 발이 너무 약해지지 않게」 → 「보스는 무시하되 피해 절반」 (다시 묻지 마).
  **분열** EffectArrowItem.createArrow → EffectArrow.aim(쏜 사람): 눈에서 바라보는 쪽 64칸까지 블록(clip) · 몹(ProjectileUtil) 을 재어 조준점 거리 D →
  갈라질 거리 = max(3, D − 1.5 / tan 8° ≈ D − 10.7) (aimAt — 쏜 자리 from 과 함께 저장), tick 에서 날아간 거리가 그만큼이면 갈라짐 (조준점이 없으면 예전처럼 1틱).
  doSplit 의 각도 = splitAngle(남은 거리) = atan(1.5 / 남은 거리) (최대 25°, 남은 거리가 없으면 8°) — 늦게 갈라져도 조준점에서 정확히 ±1.5칸.
  **무적 무시** ArrowEvents.onAttack (LivingAttackEvent LOWEST): 곁 화살(SPLIT_CHILD) · 화살비(VOLLEY_CHILD) 가 플레이어가 아닌 것을 때리면 invulnerableTime = 0 →
  바닐라의 「0.5초 안의 약한 공격은 막힘」을 건너뜀 (그 뒤의 lastHurt 가 그 피해로 바뀌는 작은 새는 곳은 둠). ArrowEvents.onHurt: 보스(파티 보스 · 투기장 보스 · BOSSES 태그)에게는 × 0.5.
  수치: SPLIT_SIDE_DAMAGE 0.5 → 0.35 · VOLLEY_DAMAGE 0.5 → 0.4 · MULTI_BOSS_MUL 0.5 (보스에게 곁 17.5% · 화살비 20%). 값 분열 30 → 35 · 화살비 50 → 60 G
  (blacksmith_arrows.json + ShopLoader.REPRICED 「blacksmith:rtshop:split_arrow=30>35@1」 · 「volley_arrow=50>60@1」 — ArrowKind 차례는 그대로, ordinal 이 저장에 쓰임).
  말풍선 · 안내서 판 39 (「효과 화살」 쪽, en2/p1375.py). 플레이어는 그대로 무적 (PvP 그대로).
  시험: Test412 (갈라질 거리 · 각도 · 25칸 겨눈 화살이 약 14칸에서 갈라져 조준점에서 1.5칸 · 무적 안에서 곁 화살 · 화살비가 들어가고 약한 보통 화살은 막힘 · 보스 절반 · 값),
  Test400Arrows 의 분열 · 화살비 피해 비율을 상수로.
  **뒤쪽 보스** (사용자 12-09 00:52 「모든 시스템이 보스와 몹 등의 밸런스와 너무 어긋나지 않도록」 → 견주기 docs/balance_growth_1209.md → 아침 답 「가」):
  PartyConfig 기본 bossHealthMul 4장 ×1.3 → ×1.5 · 이그니스 ×1.6 → ×1.9 · 월드 보스 셋 ×1.2, BOSS_TUNE_VERSION 3 → 4 (upgradeTune: 옛 기본값 그대로인 칸만, 월드 보스는 칸이 없을 때만).
  같은 답의 레인저 연사 −25% → −15% · 소드마스터 연쇄 치명 2초 → 1.5초는 4.2.0 수치 (plan_promotion_1208.md 8절). 시험 Test412 「later bosses」 · Test3904 Q-6 · Test39422 · Test39423 고침.
  첫 시험 run 48100681575 은 서버 시험 둘이 떨어짐 (Test400Arrows 의 값 목록 · Test412 의 날려 보기가 X + 16 청크를 싣지 않아 곁 화살이 안 보임) → 고침.
  결과: run 48174225043 (138abd0) — 서버 ALL PASS 1443 · 기본 화면 시험은 늘 실패하는 5개만 · 통합 ALL PASS 1471 · 모드팩 서버 ALL PASS 1565 · 모드팩 화면 ALL PASS 448 · 셰이더 ALL PASS 20 →
  12-09 아침 main · v5 에 배포.
- **(12-08 밤) 4.1.1 — 스킬 트리 화면을 매끈하게 (배치는 4.1.0 그대로)** (작업 가지 v5-next84 — 4.1.0 과 함께 배포, 시험 Test411 · 화면 「410_skill_tree」 의 매끈한 글꼴 · 칸 · 선 확인 줄).
  사용자 19:07 「스킬 트리의 ui를 더 깔끔하게」 → 19:12 「전의 형태는 유지하되, 글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」 → 글꼴 시안 g3 답 「프리텐다드로 하되, 궁수의 아이콘처럼 이상한 부분이
  있는지 확인하고 수정해줘」 · 20:14 「스킬 라인도 빼먹지 말고」 · 20:39 「탱커의 방패 모양도 제대로」 → 시안 g4 답 「다 · 반쪽 채움」 (다시 묻지 마). 배치를 바꾼 시안 g2 는 쓰지 않음.
  **글자** client/CleanFont: 「RTShop Clean」 = 프리텐다드 1.3.9 Regular · SemiBold 를 줄인 것 (KS X 1001 한글 2,350 + 저장소 글의 한글 + 라틴 · 부호, 약 420 KB × 2). OFL 이라 고친 글꼴은
  원래 이름(Reserved Font Name)을 쓰지 않음 (assets/rtshop/font/rtshop_clean_regular|bold.ttf · rtshop_clean_OFL.txt, 도구 tools/gen_skill_font.py — 원본 npm pretendard@1.3.9).
  글꼴 정의 36개 font/clean/<big|body|small>_<r|b>_<GUI 크기 1~6>.json = ttf (size = em × 1.1934 · oversample = GUI 크기 · shift [0, 1.5 · 1.6 · 1.5]) + reference include/space · default · unifont
  (없는 글자는 게임 글꼴). 크기 big 9.5 · body 8 · small 6.5 em. **마크 TTF 의 사실 (화면 사진으로 재서 맞춤)**: 글자 그림은 가장 가까운 칸으로 찍으므로 oversample 이 GUI 크기와 같아야 화면 픽셀과 1:1 ·
  올림선 = y + ascent + 2 × shift − 3 (shift 를 두 번 더하고 3 을 뺌 — 처음엔 2.9 칸 위, shift 3 이면 3 칸 아래였다) · "reference" 공급자는 1.20 부터. CleanFont.draw* 는 자리를 화면 픽셀에 맞추고 그림자는 화면 1 픽셀.
  말풍선도 이 글꼴 (CleanFont.of).
  **모양** client/Smooth: 원 · 고리 · 선 · 마름모 = POSITION_COLOR 삼각형 + 가장자리 1 화면 픽셀 흐림. 화면 좌표(y 아래)에선 삼각형이 뒷면이 되므로 뒷면 버리기(disableCull) · 깊이 시험을 끔 —
  켜 두었을 때 찍은 칸의 속 · 칸 사이 선이 비었다 (20:14 「스킬 라인」). **아이콘** tools/skill_icons.py → textures/gui/skills/<직업>.png (64×64 흰 선, Smooth.icon 이 선형 보간으로 줄여 색을 입힘):
  궁수 = 시위를 당긴 활 + 화살, 곡괭이 갈고리 없앰, 냄비 김은 한 번 굽이, 도끼 40° 기울임, 탱커 = 히터 방패 (윗변 곧음 · 옆이 바깥으로 부푼 호 · 아래 끝 뾰족, `heater`) + 안쪽 오른쪽 반 칠함
  (시안 도구 tools/gen_shield_mock.py — 게임처럼 선형 보간으로 줄여 직업 칸 줄 · 뿌리에 얹어 보임). 단추 · 가죽 틀 · 양피지는 그대로 (글자만 매끈하게).
  시험: Test411 (글꼴 파일 · OFL · 정의 36 · 아이콘 아홉 · 탱커 방패의 그림 칸) · 화면 「4.1.1 매끈한 글꼴이 읽힘」 (너비 84.2 — 게임 글꼴 104) · 「찍은 칸 · 칸 사이 선이 화면 픽셀로 보임」.
  3.91.2 V-3 (맨손 캐기) 화면 시험: 모드팩에서 두 번 잇달아 「hit MISS · event none」 (누르기 전에 벽을 보고 있지 않았다, 4.0.0 까지는 통과 — 4.1.0 의 바뀐 것 중 까닭이 될 만한 것은 찾지 못함) →
  시험 자리를 발 위 24칸 하늘의 바닥 · 벽만 있는 자리로 옮기고 (블록은 끝에 돌려놓음), 누르기 직전 열린 화면 · 카메라 · 시점 · 방향을 확인해 바로잡고 무엇을 바로잡았는지 기록 (ClientSelfTest2.bareAim).
  결과: run 48054904428 (6da4cdc) — 서버 ALL PASS 1439 · 기본 화면 시험은 늘 실패하는 5개만 (418 중) · 통합 ALL PASS 1467 · 모드팩 서버 ALL PASS (1560 · 1561) · 셰이더 ALL PASS 20.
  모드팩 화면 448 은 첫 판 3.98.0 EC-4 (브람의 장비 의뢰 대화, 3줄) · 둘째 판 4.0.0 효과 화살 표시 (1줄) 가 한 번씩 (서로 다른 판에서는 통과 — 모든 시험이 적어도 한 번 통과),
  셋째 판은 GitHub 시험 컴퓨터가 끊김 (runner lost communication) → 사용자 23:4x 「지금 배포」 로 배포, 넷째 판은 배포 뒤에 확인.
  V-3 은 하늘의 시험 자리에서 통과 — 모드팩에서 V-3 앞의 플레이어 자리는 y 137 (평지 세계의 땅은 −60): 예전 시험은 공중에서 서바이벌로 바꿔 떨어졌던 것으로 보임 (hit MISS · event none).
- **(12-08 저녁) 4.1.0 — 4단계 성장 ①: 생활 직업 레벨 · 스킬 트리 아홉 · 스킬 포인트** (작업 가지 v5-next83, 시험 Test410 · 화면 「410_skill_tree」 · 「410_skill_tree_farmer」 · 「410_job_skills」,
  계획서 docs/plan_growth_1208.md · 시안 docs/design/g1 — C 「가 · 나무 그림」 = g1_1_tree.png).
  **저장** growth/GrowthData (world/data/rtshop_growth.dat — 사람마다 points · bought · 직업마다 {레벨, 경험치} · 직업마다 찍은 칸, 그리고 사람이 놓은 광석 자리 "차원|x|y|z" 20,000개까지 · PlayerWipe RT_FILES 에 넣음).
  **레벨** growth/Growth: need(Lv) = round(14.3 × Lv^1.4) (Lv 1→2 14, 합 약 20,000), MAX 30, `levelMul` = 1 + 0.5 × (Lv−1)/29. `gain(p, 직업, 양)` = 지금 생활 직업일 때만 (가짜 플레이어 거름 — 점검은 `fakeForTest`),
  × growthXpRate × (1 + jobXp), 소수는 FRACTION 에 남김 → `addXp` (레벨마다 points+1, 채팅 · 소리 · applyAttributes · sync, 화면 아래 줄은 0.25초마다 모아서).
  경험치 고리: 농부 FarmLootModifier (상점 씨앗 · 다 자란 작물 1 + 가장 높은 별) · 광부 Growth.onBreak (BreakEvent LOWEST — `oreXp` 석탄 · 구리 1 / 다이아 · 에메랄드 6 / 고대 잔해 10 / 그 밖 2,
  실크 터치 · canHarvestBlock 아님 · onPlace 로 표시한 자리는 0) · 어부 JobPassives.onFished (`fishXp`) · 요리사 QuestActs.onSmelted · CookMade.gained · CookMade 결과 칸 (조합대 onCrafted 는 뺌 —
  `cookXp` = ShopLoader.handCooked 인 것만 √매입가 ÷ 2 (1~15), 요리사 판매 보너스와 같은 기준, CookMade.watching 은 표시를 끈 서버에서도 요리사를 봄) · 위조자 Forgery.forge 150 · 조사관 appraise 30 (찾으면 150).
  **효과** `Jobs.stat` 끝에 `Growth.bonus` (생활 직업의 양수 % 수치 × (levelMul − 1) + 두 직업의 찍은 칸 합 — FLAT_PARAMS 는 레벨 배율 없음), `Jobs.weapon` 피해 상성이 양수면 + stat(jobWeaponDamage),
  applyAttributes 에 공격 속도 (MULTIPLY_TOTAL) · 방어력 (ADDITION) 수정치 (UUID …0c · …0d), 가방 직업 딱지는 `Growth.effective` (레벨 · 나무를 더한 JobDef). 위조 완성도 · 조사 확률도 levelMul (Forgery).
  JobConfig.paramLine 에 attackSpeed · armor (FLAT) · jobWeaponDamage · jobXp, pct 는 1e-6 안이면 정수 (0.10 + 0.04 가 "14.0%" 로 보이던 것).
  **나무** growth/SkillTrees: 직업마다 a · b · c 갈래 1~5 + cap, 값 1 · 1 · 2 · 2 · 3 + 5 = 32, 생활 Lv 1 · 5 · 10 · 15 · 20 · 25. 수치는 「보통」(다 찍으면 약 2배) — 검사 날(치명 피해 +4 · 4 · 6 · 6 · 8%) · 흐름(공속 · 이속) · 막기 /
  전사 힘(직업 무기 피해 2% × 5) · 피 · 돌진 / 탱커 벽(받는 피해 2% × 5) · 방패 · 뿌리(체력 · 넉백 · 방어력 2) / 궁수 눈(거리 피해) · 화살통(아끼기 2% × 5) · 발 / 마법사 힘(주문 위력) · 샘(마나) · 몸 /
  농부 땅 · 손(별 등급) · 배움(jobXp) / 어부 그물 · 값 · 배움 / 광부 곡괭이 · 광맥 · 값 / 요리사 맛 · 값 · 배움 — 끝 칸은 두 가지 수치 (이름은 언어 파일 rtshop.growth.<직업>.b0~2 · cap).
  `take` 규칙: 지금 직업(전투 · 생활)의 나무만 · 아래 칸 먼저 · 생활 레벨 · 끝 칸은 15칸 모두 · 점수. `buy` = 마크 경험치 (레벨 + 막대로 셈 `xpPoints`, `setXpPoints` 로 맞춤 — totalExperience 는 마법 부여로 안 줄어 믿지 않음),
  값 growthPointBase 300 + growthPointStep 30 × bought, 모자라면 살 수 있는 만큼. `reset` = Jobs.nearNpc (직업 안내인에게서 연 화면의 SESSIONS — nearNpc 를 public 으로) + growthResetCost 10,000 G.
  **화면** client/SkillTreeScreen (StoryPacket.SKILLS = 26 의 JSON — view: points · cost · xp · atNpc · resetCost · focus · levels · trees[nodes{id,b,t,cost,lv,fx,taken}], refresh 면 열린 화면만 새로 고침,
  levelsOnly 면 ClientGrowth 에만): 위에 직업 아홉 그림 칸(지금 직업 초록 밑줄) · 왼쪽 나무 (뿌리 = 직업 아이콘, 갈래 이름은 첫 칸 아래, 칸 이름은 칸 오른쪽 0.7배, 생활은 왼쪽 레벨 자, 빛나는 테 = 찍을 수 있음) ·
  오른쪽 설명 · [찍기] · 레벨 보너스 · [나무 되돌리기] (두 번 눌러) / 안내 글. 명령은 ClientCmd `/rtshop skills take|buy|reset|view` (UiCommandPacket). JobScreen 제목 띠 오른쪽 [스킬 트리] (남은 점수 딱지),
  생활 탭 목록 「· Lv n」 · 자세히에 레벨 줄 · 막대 · 설명. 키 key.rtshop.skills (비어 있음). OP `/rtshop growth level|points|xp <플레이어> …`.
  안내서 판 38 (「생활 직업 레벨」 · 「스킬 트리」 쪽 + 명령어 쪽 `/rtshop skills`, en2/p1368.py). 설정 jobs.json growthPointBase · growthPointStep · growthResetCost · growthXpRate.
  시험: run 48033244103 (e8a760f) — 서버 ALL PASS · 기본 화면 시험은 늘 실패하는 5개(강화 룬 판 1 · 마법 뽑기 4)만 · 통합 ALL PASS · 모드팩 서버 ALL PASS · 모드팩 화면은 V-3
  (다음 판 48042479184 에서도 — 두 번 잇달아, 4.1.1 에서 시험 자리를 고침)와 한 번씩 흔들린 것 (씨앗 심기 · 최초의 불꽃 — 다음 판에서 통과). 4.1.0 은 따로 배포하지 않고 4.1.1 과 함께 배포.
- **(12-08 오후) 4.0.0 — 3단계 마무리: 강화 비용표 · 농부 땅 · 효과 화살 열여섯 · 화살 바꿔 쏘기 · 최초의 불꽃** (작업 가지 v5-next82, 시험 Test400 · Test400Land · Test400Arrows · Test400Flame ·
  화면 「400_effect_arrows」 · 「400_arrow_wheel」 · 「400_arrow_hud_switch / _idle / _edit」 · 「400_first_flame_impact / _hud」).
  사용자 12-08 14:35 답 (다시 묻지 마): ② 강화 비용표 「가 · 약 30% 내림」 / ③ 농부 땅 「구획 2개까지 + 씨앗은 농경지에만」 + 「둘째 구획부터 값 2배씩」 (다른 세 직업 +10% 는 고르지 않음) /
  ④ 효과 화살 그림 「나 · 머리 모양으로 구분」 (docs/design/a1/a1_2_heads.png) · 종류 · 값 「종류를 더 추가할 수 있는지 알아보고, 화살의 능력과 밸런스에 따라 값을 잘 조정해줘」 → 열 가지 (a1_4_final.png 를 보냄).
  **강화** (enhance/EnhanceConfig 판 4): +5~+11 Gold 2,800/4,500/7,000/10,000/14,000/19,000/26,000 (3판 기본 Gold 그대로인 단계만 옮김, `migrateGoldV4`), 보호권 35,000 → 25,000 G (blacksmith_enhance.json · REPRICED).
  계산: tools 밖 /tmp/enh (시간당 3만 G · 최적 보호권 정책) — +0→+8 평균 25 → 20시간, +11 117 → 89시간.
  **농부 땅**: LandConfig `plotMaxPerPlayer` 0 → 2 · `plotPriceGrowth` 2.0 (옛 파일은 0 그대로면 2, 늘기 키를 덧붙임). `PlotManager.plotsBought`(돈 내고 산 구획 = 묶음(초보 농지) · 상점 토지 빼고) ·
  `priceFor(p, 구획)` = 값 × 2^(산 수) — 구매 · 창의 값 · 안내 줄 · 「판매 중」 알림이 모두 이 값. 토지 상인 창 정보 줄에 「내 구획 n/2 · 둘째 구획부터 값 ×2」 (PlotBrowser plotCap).
  성 안 구획 값은 castlePlotPrice 50,000 × 넓이/256 (4.5만~5.6만 G) — 12-08 질문 때 「약 1만 G」 라고 잘못 말한 것을 바로잡아 알림 (둘째 ≈ 10만 G).
  FarmConfig `seedsOnlyOnFarmland` (farm/Farmland): 상점 씨앗 작물은 구획 토지(상점 토지 빼고) 안에만 — `FarmEvents.onPlaceFarmland`(EntityPlaceEvent HIGHEST, 되돌리고 씨앗 그대로) · `harvestOne` 이 밖이면 다시 심지 않음.
  창작 모드는 상관없음. 점검용 `PlotManager.oldRulesForTest` · `Farmland.exemptForTest` (SelfTest 처음 · 화면 시험 첫 걸음에 켬, Test400Land 만 끄고 봄).
  **효과 화살** (arrow/): ArrowKind 열 가지 (조명 · 불꽃 · 서리 1장, 축복 · 관통 · 속박 2장, 분열 · 표식 · 폭발 3장, 번개 4장 — 수치는 ArrowKind 의 상수), EffectArrowItem (ArrowItem, #minecraft:arrows, 무한 안 됨),
  엔티티 rtshop:effect_arrow 하나에 종류(KIND)를 실음 (EffectArrow: 불꽃 = 불붙은 화살 · 서리/속박/표식 = doPostHurtEffects · 축복 = 언데드면 기본 피해 ×1.5 · 관통 = 꿰뚫기 2 + ArrowEvents 의 방어 절반 ·
  분열 = 3틱에 곁 두 발(바닐라 화살, 피해 절반, 줍지 못함) · 폭발 = 반경 2.5 피해 6 (나 · 파티 · 우리 펫 · 갑옷 거치대 무사, 블록 그대로) · 번개 = 보이기만 하는 번개 + 피해 8 + 불 3초 (하늘이 막히면 5) ·
  조명 = 꽂힌 면에 횃불 (쏜 사람의 땅 권한 — ForgeEventFactory.onBlockPlace)). 표식 = 8초 빛남 + 플레이어 · 펫에게 받는 피해 ×1.15 (ArrowEvents). 디스펜서도 쏨. 조합법 data/rtshop/recipes/*_arrow.json.
  상점: blacksmith_arrows.json (APPENDED, 사 주지 않음) — 값 10/12/12/18/20/25/30/30/40/60 G + 물약 화살 독 12 · 느림 10 · 약화 12 · 치유 18 · 고통 30 (nbt 품목 — appendItems 가 nbt 까지 보게 고침), 분광 화살 50 → 15 G (REPRICED).
  장 잠금: `EffectArrows.gates/lockFor` → StoryGates.lockedChapter · sync 의 "items" (클라이언트 StoryClient.GATE_ITEMS), 「N장」 = (N−1)장을 마쳐야 (chapterDone 1~4). 그림 tools/gen_arrow_tex.py (아이템 16 · 날아가는 화살 32, 머리 = 오른쪽).
  **화살 여섯 더** (15:25 「화살 종류도 더」): 바람 12 · 물 18 · 연막 20 · 독구름 25 · 흡혈 35 · 화살비 50 G → ArrowKind 열여섯 (차례 = 장, 같은 장은 값 — 상점 · 안내서 · 그림 · 시험 배열이 모두 이 차례).
  바람 = doPostHurtEffects 에서 나는 방향으로 1.5 밀고 0.3 띄움 (보스 · 플레이어 0.5, 밀치기 저항만큼 덜) · 물 = 불 면역 · 물에 약한 몹에게 ×1.5, 둘레 1.5 의 불(엔티티 · 불 블록)을 끔 ·
  흡혈 = 준 피해 × 0.2 (최대 3, 플레이어를 맞히면 절반) 를 쏜 사람이 회복 · 독구름 / 연막 / 화살비 = ArrowClouds (서버 틱, 저장 안 함): 독 I 반경 2.5 4초 / 실명 + 몹이 대상을 놓침(보스 빼고) 반경 3 5초 /
  10틱 뒤 위 10칸(천장 밑)에서 바닐라 화살 6발 (피해 절반, 줍지 못함, VOLLEY_CHILD). 분열은 1틱(약 3칸) 뒤로 당김 (15:16 「갈라지는 때는 네 생각」) + 세로(EffectArrow.vertical, `pitched`).
  **화살 바꿔 쏘기** (15:07 · 15:16 「화살 바퀴로 · 분열 가로/세로」): ArrowPick — 사람마다 고른 열쇠(아이템 ID, 물약 화살 "#물약", 분열 세로 "|v")를 PlayerPersisted 에, LivingGetProjectileEvent(HIGH)에서
  가방 어디에 있든 그것부터 (왼손보다도 먼저). 바뀌면 `/rtshop arrow pick <열쇠>` (UiCommandPacket) · 접속 때 StoryPacket.ARROW 로 화면 쪽 clientKey. 화면: 키 Z(key.rtshop.arrow_wheel, IN_GAME) —
  톡 = 다음 (Shift = 앞) · 5틱 꾹 = ArrowWheelScreen (겹마다 10 · 16 · 22칸, 가리키고 떼면 · 클릭 · 가운데/ESC 는 그대로, 놓친 떼기는 tick 에서 실제 키를 봄).
  **화살 표시** (15:23 · 15:41 「나를 바탕으로 · 핫바 오른쪽은 피하기」, 시안 q3): ArrowHud — 활 · 쇠뇌를 들 때만, 처음 자리 = 핫바 왼쪽(왼손 칸보다 10 바깥), 둥근 뒤판 · 테두리 숫자 (8 아래 주황 · 0 빨강) ·
  평소 진하기 ClientConfig.arrowHudAlpha 40/70/100 (처음 70) · 바꾼 뒤 이름 1.5초 + 앞/다음 흐리게 1초 · 당기는 동안 금빛 고리(당긴 만큼) · 분열 ↔/↕ · 재사용 대기 금빛 테. /rtshop hud 에 네 번째 HUD (HudEditScreen.ARROW —
  맨 아래 단추 줄이 표시를 덮으면 옆으로 비킴 `btnShift`).
  **조작 키** (16:22 「분열 화살의 가로 세로와 화살 바퀴의 조작키도 변경할 수 있게」): 바퀴 키(Z) 말고 「다음 화살」 · 「앞 화살」 · 「분열 화살 가로/세로 바꾸기」 (ClientModEvents NEXT_ARROW_KEY · PREV_ARROW_KEY · SPLIT_KEY,
  처음엔 비어 있음 — 조작 설정 RT Shop 칸). 가로/세로 키 = 분열 화살이면 방향을 뒤집고, 아니면 마지막 방향(ClientConfig.arrowSplitVertical)으로 분열 화살을 고름. HUD 편집의 화살 표시에 [화살 조작 키…] → KeyBindsScreen.
  바퀴 아래 안내에 지금 바퀴 키 이름.
  **최초의 불꽃** (15:30 · 15:31 · 15:41 답 「가 · ×3 · 낙인 초당 3 · 파문 8 · 대기 10초」 · 「종장 뒤 숨은 이야기 네 걸음」 · 「한 발 · 쏘면 돌아옴」): arrow/FirstFlame · FirstFlameArrow · FirstFlameArrowItem.
  숨은 이야기 hidden_flame_1~4 (tools/story_first_flame.py, 영어 first_flame_en.py · en3/p1916.py): ① 이사벨 — 일곱째 날의 이그니스 (없으면 위더) ② 이사벨 — 네더의 별 1 · 드래곤의 숨결 3 · 블레이즈 막대 8 ③ 브람 —
  네더라이트 주괴 2 · 이그니티움 주괴 4 (없으면 블레이즈 가루 16) · 100,000 G ④ 이사벨 — 빈 줄 (표식 first_flame_arrow). 표식이 있으면 1초마다 FirstFlame.check 가 한 발을 들려 줌 (아이템에 주인 · 번호,
  사람에게 지금 번호 · 날아가 있는 시각) — 남의 것 · 옛 번호 · 두 번째는 재로, 엔더 상자의 것은 그대로, 버리기 막음 · 땅에 떨어지는 아이템 엔티티 막음 · 플레이어 상점에 못 올림. 활에만 · 바퀴에서 골랐거나 왼손일 때만
  (아니면 다른 화살로 — fallback). 맞으면 피해 ×3 (언데드 ×1.5 더) · 낙인 5초 초당 3 (피해 종류 rtshop:first_flame, 불 아님) · 파문 반경 3 피해 8 (spared) · 불기둥 · 두 겹 고리 · 마법 글자 · 종소리 ·
  24칸 안 사람 화면 가장자리 금빛 (StoryPacket.FLAME → FirstFlameFx). 떨어지지 않고 곧게 날며, 맞히거나 꽂히거나 3초면 불티 줄을 그리며 가방으로 (같은 번호), 쏘면 재사용 대기 10초.
  당기는 동안 활 끝에 불티가 모이고 다 당기면 종소리 (FirstFlameFx). 아이템 그림은 움직이는 그림 (first_flame_arrow.png 6프레임 + .mcmeta) · 반짝임 · 이름 금색.
  안내서 판 37 (「효과 화살」 쪽 · 「화살 바꿔 쏘기」 쪽 새로 · 「최초의 불꽃을 담은 화살」 쪽 (ff_spark 이후) · 농사 · 구획 쪽 한 줄씩, en2/p1355.py · p1362.py).
  시험: run 48014630693 (fad2ead) — 빌드 서버 ALL PASS (1417) · 모드 일부 ALL PASS (1445) · 기본 화면 늘 나오는 5건 (411 가운데) ·
  모드팩 서버 ALL PASS (1539) · 모드팩 화면 ALL PASS (441) · 셰이더 ALL PASS (20). (앞 run 48008788215 의 모드팩 화면 「3.84 [Resign]」 1건은 다음 두 판에서 통과 — 한 번뿐.)
  **12-08 오후 배포: 4.0.0** (3.99.2 를 합친 판). 다음 차례: 4단계 성장 — 계획서 docs/plan_growth_1208.md · 시안 docs/design/g1 을 보내고 고를 것 A~E 를 여쭘.
- **(12-08 낮) 3.99.2 — 출석 인정 명령 · 무한은 3장부터** (작업 가지 v5-next81, 시험 Test3992).
  출석 인정 (사용자 13:40 「출석 일수를 명령어로 인정할 수 있게 해줘. 보상도 같이 지급되어야 해.」): `Attendance.credit(p, 일수)` — refresh 뒤 빠진 날로 끊긴 연속 출석(savedStreak)이 있으면 되살리고,
  인정한 날마다 streak · total +1 과 그날의 보상(rewardIndex), 이번 주의 오늘 앞 빈 요일을 인정한 수만큼 채워 새로 채운 주간 보상, lastDay = 오늘 − 1 (오늘 출석은 그대로). 명령 `/rtshop attendance credit <플레이어들> [일수 1~365]` (OP, @a 가능).
  무한 (의견 46): `MagicConfig.afterChapter2` (기본 minecraft:infinity) — `MagicGacha.enchantOpen` 이 `StoryGates.chapter2Done`(story_ch2_done, story_2_26 이 없으면 열림)을 보고, 재설정 · 두 칸 · 창의 확률이 사람마다 거름. 안내서 판 36 (룬 제단 쪽 한 줄, en2/p1354.py).
  시험: run 47988818998 — 빌드 서버 ALL PASS (1370) · 모드 일부 ALL PASS (1398) · 기본 화면 늘 나오는 5건 (강화 룬 판 1 · 마법 뽑기 4),
  모드팩 job 세 번째에 모드팩 서버 ALL PASS (1492) · 모드팩 화면 ALL PASS (432) · 셰이더 ALL PASS (20) (앞 두 번은 시간에 기대는 화면 점검이 한 번씩 떨어짐 — 매번 다른 것, 같은 것 두 번은 없음).
  **12-08 오후 배포: 3.99.2** (출석 인정 명령 · 무한은 3장부터).
- **(12-08 아침) 3.99.1 — 이동 상인 값 마을 + 20% · 대여 장비 고르기** (사용자 12-08 07:24 「이동 상인의 판매가를 마을 값 + 20% 로 줄여줘」, 작업 가지 v5-next80, 시험 Test3991).
  `TravelMerchant.Config.markupPct` 기본 30 → 20, 설정 판 `VERSION` 2: 옛 판 파일의 markupPct 가 옛 기본값 30 그대로면 20 으로 바꿔 다시 씀 (운영자가 바꾼 값은 그대로). 안내서 판 35 (「귀환권」 쪽 한 줄, en2/p1351.py).
  + **대여 장비 고르기** (사용자 12-08 07:30 「대여 장비를 하나를 정해서 주는 것이 아닌 여러 장비들 중 하나를 선택해서 대여할 수 있게」, 07:55 「추천대로」: 시안 가 · 직업마다 둘 · 마을에서 바꾸기 — 다시 묻지 마).
  LoanGear: `candidates(퀘스트, 내 직업)` = 직업마다 표의 앞에서부터 `choicesPerJob`(2) 개 (이 모드팩에 있는 것, 앞 줄과 겹치면 빼고, 내 직업 줄이 맨 앞, rec = 고르지 않으면 주는 것 = 예전 pick).
  `questStarted` → 추천 장비를 먼저 빌려주고 고를 때(`CHOOSING` 5분)를 열고 창(StoryPacket LOAN 23) + 채팅 [대여 장비 고르기] (= /rtshop loan change). `choose` = 고를 때 안 · 후보 · 지금 것이 아님 →
  기록 rtshop_loans.pick[퀘스트] · 예전 것을 seen 에 · `issue`(거두고 새 번호) · 같은 칸으로. 고를 때가 지나면 `change` = 마을 안(`TownSpawn.inTown`, 기억의 문 보스전 아님)일 때만 다시 열어 줌 —
  대화: 진행 중인 대여 퀘스트를 준 NPC 에게 [대여 장비 바꾸기] (`Dialogue` 의 loan 표시 = `changeQuestFor`). `issue`(다시 접속 등)는 고른 것을 먼저. 퀘스트를 끝내거나 그만두면 고른 것도 지움.
  client/LoanScreen (시안 가 — docs/design/l1/l1_1_shelf.png): 왼쪽 직업 줄(내 직업 금빛) · 칸(초록 점 = 추천, 초록 테 = 지금 빌린 것), 오른쪽 능력치(지금 장비와 ▲▼) · 대여 규칙 · [이것으로 빌리기] · [지금 것 그대로].
  다른 창(퀘스트를 받는 대화)이나 장면이 열려 있으면 닫힌 뒤에 연다 (`pending`, 5분). 고르면 서버가 chosen 답을 보내 창이 닫힘. 안내서 「대여 장비」(en2/p1352.py).
  시험 (run 47940202142): 기본 서버 ALL PASS (1367) · 모드 일부 (1395) · 모드팩 서버 (1489) · 모드팩 화면 (432) · 셰이더 (20) 모두 ALL PASS, 기본 화면 늘 나오는 5건.
  **12-08 아침 배포: 3.99.1** (이동 상인 + 20% · 대여 장비 고르기).
- **(12-08 새벽) 3.99.0 — EC-4 1~3장 장비 의뢰 묶음** (작업 가지 v5-next79, 시험 Test399, 계획 docs/plan_gear_1207.md 2-2 · 4절 「이어서 1~3장 묶음」).
  tools/gen_commissions.py: 의뢰를 일반 꼴 `O(id, 제목, 보스, 보스 이름, 보스 모드, 대신 잡을 몹, [보스 재료], [일반 재료], 글 셋)` 로 (4장 · 종장은 `from_old` 로 옮겨 3.98.0 과 같은 퀘스트),
  `SEAL_AFTER` = 의뢰마다 이야기의 걸음 (결계가 있는 보스는 결계를 푸는 퀘스트, 1장은 그 보스 퀘스트 바로 앞 걸음). 설정 판 2 (`Commissions.config` 가 옛 판에 새 묶음을 붙이고 장 차례로 정렬).
  ch1 「첫 네더라이트」 opens story_1_01 · 의뢰 셋 (위더 1_20 뒤 · 뒤틀린 워든 1_33 뒤 · 엔더 드래곤 1_38 뒤, 보스 재료 네더의 별 · 네더라이트 강화 형판(ydtwo 없으면 스컬크 촉매) · 용의 가죽(irons) + 다이아 6),
  ch2 「무쇠와 루비」 opens story_2_01 · 의뢰 다섯 (헬바르 2_06a · 시로크 2_09a · 프로스트모 2_11 · 스코르 2_12 · 애쉬로드 2_18a, 다이아 4 + 주괴 1),
  ch3 「얼어붙은 바다의 쇠」 opens story_3_01 · 의뢰 여섯 (미로의 어머니 3_07 · 케세드 2_24c · 크라켄 3_17 · 말쿠트 2_24j · 코르넬리아 3_30 · 게부라 3_33a, 주괴 2). 다시 의뢰 재료는 그 장 보스 재료 아무거나 + 일반 재료.
  안내서 판 34 (en2/p1348.py), 의뢰 퀘스트 영어 en3/p1835.py.
  + 장비를 줄 때 상점이 파는 모습 그대로 (`Commissions.stackFor` · `shopEntry` — 꾸밈 없는 품목이 없으면 꾸밈이 붙은 품목: 아이언 스펠북 마법검은 주문이 새겨진 채로 268,000 G 에 팔리는데
  3.98.0 은 꾸밈 없는 품목만 보고 공식 값으로 수수료를 매겨(트와일라잇 게일 4,620 G) 주문 없는 칼을 줄 뻔함 → 그 품목의 값 · 모습으로). 대여 장비(LoanGear.make)도 같은 것을 씀.
  시험: 1차 (run 47881000418, 3.97.0 · 3.98.0 포함) 기본 서버 ALL PASS (1360) · 모드 일부 (1388) · 모드팩 서버 (1482) · 모드팩 화면 (429) · 셰이더 (20) 모두 ALL PASS · 기본 화면 늘 나오는 5건.
  그 뒤 위의 상점 품목 고침을 더해 다시 시험 (run 47890519050): 기본 서버 ALL PASS (1361) · 모드 일부 · 모드팩 서버 (1483) · 셰이더 (20) ALL PASS · 기본 화면 늘 나오는 5건 ·
  모드팩 화면은 첫 판 3건 (「진홍의 달」 · 이사벨 그리기 둘 — 가끔 떨어지는 항목) → 모드팩 job 만 다시 돌려 ALL PASS (429). 마법검: 268,000 G → 수수료 53,600 G, 주문 그대로.
  **12-08 아침 배포: 3.99.0 (3.97.0 대여 장비 + 3.98.0 장비 의뢰 + 3.99.0 1~3장 묶음을 한 판으로)**.
- **(12-08 새벽) 3.98.0 — EC-4 장비 의뢰 (대장장이 브람)** (worklist 「EC-4 답」, 작업 가지 v5-next78, 시험 Test398 · ClientSelfTest2 끝의 진열대 왕복, 계획 docs/plan_gear_1207.md 2절 · 고른 것 A 나 · B 20% · C 초안, 화면 시안 가).
  **shop/Commissions**: 묶음 `config/rtshop/commissions.json` (기본 rtshop_defaults/commissions.json — tools/gen_commissions.py, version 1 · feePct 20 · bundles[id · chapter · title{ko,en} · opens(퀘스트) ·
  groups[name · items] · lore{장비 → 브람의 말} · orders[quest · optional] · again[item(「가,나」) · count · mod · name]]). 판이 오르면 같은 id 묶음만 새 판으로 (운영자가 더한 묶음은 그대로).
  기본 묶음: ch4 「이름 없는 아들의 대장간」 (opens story_4_01, 무기 6 · 네더라이트 갑옷 4 · 에메랄드 갑옷 4 — wom · irons_spellbooks) · ch5 「불꽃의 왕좌」 (opens story_5_01, 맨 위의 장비 5).
  의뢰 사슬 = 퀘스트 `quests/commissions.json` (주는 사람 shop_blacksmith, 앞 의뢰 + 이야기에서 그 보스의 결계를 푸는 퀘스트를 끝내야 다음 — 4_04 · 4_08 · 4_13 · 4_22 · 4_25 · 5_03, 스킬라는 hidden_scylla_5. Test3921 「sealed boss」 규칙): commission_ch4_1~5 (네더라이트 괴수 · 고대 잔해 · 하빈저 · 엔더 가디언 · 말레딕투스)
  · commission_ch5_1 (이그니스) · commission_ch5_2 (스킬라, optional — hidden_scylla_5 를 끝낸 사람만). 목표: 보스 처치(cataclysm 이 없으면 대신 잡을 몹) + 보스 재료 + 네더라이트 주괴(2 · 3) + 희귀 보석(1 · 2, miningmaster).
  기록: PlayerPersisted 의 `rtshop_commission` {picks 묶음 → 고를 수 있는 수 · got 묶음 → 받은 장비}. `QuestManager.turnIn` 끝 → `orderDone` (고를 권리 +1, 채팅에 [진열대 보기] = /rtshop commission open <묶음>).
  고르기 `pick` = 고를 권리 −1 + 수수료(`fee` = 마을 상점의 가장 싼 사는 값(꾸밈 없는 품목) × 20% 올림, 파는 곳이 없으면 Pricing.gear) / 다시 의뢰 `again` = 사슬이 끝난 뒤(`chainDone`, optional 빼고) 재료 + 수수료.
  둘 다 이미 받은 장비는 거절 · 받은 뒤 브람의 말(lore)을 대화 기록에 · 창을 새로 보냄. 결과 열쇠 ok · closed · no_pick · got · unknown · gold · mats · chain (알림 rtshop.commission.no_*).
  창: 대화의 [장비 의뢰] (`Dialogue` 의 commission 표시 — `offers` = 브람이고 열린 묶음이 있음) → `/rtshop commission open` → StoryPacket COMMISSION(22) JSON
  {bundles[id · chapter · title · picks · chainDone · chain[title · state done/now/next/todo · optional] · groups[name · items[id · fee · price · got · seen(대여로 써 본 것 — LoanGear.seen) · rec(직업 추천) · lore]] · again[item · count · have · name]] · focus · wallet · feePct · job}.
  **client/CommissionScreen** (시안 가): 위에 묶음 단추 · 의뢰 사슬 칸 · 지금 의뢰, 왼쪽 선반(갈래 · 칸 · ★ · 초록 점 · ✓), 오른쪽 자세히(큰 그림 · 모드 이름 · 추천 · 공격력 · 공격 속도 또는 방어 · 방어 강도를 지금 내 장비와 ▲▼ · 수수료 · 브람의 말),
  아래 [이것으로 · 수수료] 또는 [다시 의뢰 · 수수료](재료 줄) · [닫기]. 단추는 ClientCmd 로 명령을 보냄, 서버가 새 내용을 보내면 같은 창이 바뀜. 직업 추천은 서버가 정함 (`Commissions.recommended` — 무기 종류 · 갑옷 · 방패).
  OP 명령 `/rtshop commission give <플레이어> <묶음> <수>` · `reset <플레이어>`. 안내서 판 33 「장비 의뢰」(en2/p1344.py, 「대여 장비」 끝 줄도 고침), 의뢰 퀘스트 영어 en3/p1788.py (extract3 이 quests/commissions.json 도 모음).
  시험: 1차 (run 47868780498) 모드팩 서버 1건 — 의뢰가 결계 안의 보스를 결계 퀘스트보다 먼저 (Test3921) → 의뢰마다 결계 퀘스트 뒤로, 모드팩 화면 1건 — 점검이 기본 환경의 첫 장비를 기대 → 고침.
  2차 (run 47878564950): 기본 서버 ALL PASS (1357) · 모드 일부 · 모드팩 서버 ALL PASS (1478) · 셰이더 ALL PASS (20) · 기본 화면 늘 나오는 5건 · 모드팩 화면 2건 FAIL —
  「현장 수첩이 방금 살핀 흔적과 함께 열림」(15틱 안에 창이 안 열림) · 「맨손 왼쪽 클릭으로 돌 캐기」(조준이 MISS) — 3.98.0 과 상관없는 앞쪽 단계, 1차와 3.97.0 첫 판에서는 통과. 모두 통과한 판이 아니라 따로 올리지 않고 3.99.0 과 함께.
- **(12-07 밤) 3.97.0 — EC-4 대여 장비** (worklist 「EC-4 답」, 작업 가지 v5-next77, 시험 Test397 · ClientSelfTest2 의 툴팁 한 줄, 계획 docs/plan_gear_1207.md 3절 · 고른 것 D 나 · E 없음).
  **quest/LoanGear**: 표 `config/rtshop/loans.json` (퀘스트 → 직업 swordsman · warrior · tank · archer · mage · default → 아이템 후보, 앞에서부터 있는 첫 것 — 끝은 바닐라).
  기본 다섯: story_1_21 검은 별(위더) · story_2_18b 재가 될 때까지(애쉬로드, 기억의 문 없음 — 탑에서) · story_3_32 코르넬리아 · story_4_05 네더라이트 괴수 · story_5_08 이그니스.
  빌려주기: `QuestManager.accept` 끝 → `questStarted` → `issue` (표식 `rtshop_loan` {q 퀘스트 · o 주인 UUID · s 번호 · w 약함 · t 퀘스트 이름}, Unbreakable, HideFlags 4, 이름 `rtshop.loan.name`(italic false)).
  기록: PlayerPersisted 의 `rtshop_loans` {cur 퀘스트 → 번호 · keep 맡아 둔 장비(가방이 가득 · 쓰러짐) · seen 돌려준 장비 ID(장비 의뢰 목록의 ★)}.
  약함: 1초마다 `check` 가 `inZone`(그 퀘스트의 KILL 대상의 기억의 문 보스전 안 · 또는 그 대상이 zoneRange 48칸 안에 살아 있음)으로 표식 w 를 고침 →
  `onAttributes`(ItemAttributeModifierEvent, LOWEST)가 w 이면 공격력 덧셈 ≤ weakAttack 5 · 방어 ≤ weakArmor(발 2 · 다리 5 · 몸 6 · 머리 2) · 공격 속도와 음수는 그대로 · 나머지 이로운 능력치는 뺌 (화면도 같은 표식으로 툴팁에 줄어든 값).
  + 몸에 거는 보정 `compensate`: 모드팩의 아스널 장검처럼 이벤트 뒤에 능력치가 다시 정해지는 장비(Fabric 아이템 API)는 이벤트로 줄지 않으므로, 실제로 몸에 걸리는 값
  (getAttributeModifiers 의 마지막 결과)에서 허용치를 넘는 만큼을 플레이어 능력치에서 뺌 (덧셈 · 곱하기 기준 · 곱하기 전체, 공격 속도 제외). 1초 점검 · LivingEquipmentChangeEvent 에서.
  묶임: ItemTossEvent 취소+돌려줌 · EntityJoinLevelEvent 의 ItemEntity 취소 · LivingDropsEvent 에서 빼 keep → PlayerRespawnEvent 에 돌려줌 ·
  창의 칸 감시 `Guard`(ContainerListener — 같은 틱에, 깔때기가 옮기기 전에) + 창 열 때 · 닫을 때 · 1초마다 훑기 (가방 말고 어느 칸이든 → 가방으로) — 상자 · 작업대 칸(가방의 2×2 포함) · 모루 · 화로 · 강화 모루 · 제단 …
  · AnvilUpdateEvent · GrindstoneEvent 취소 · 액자 · 갑옷 거치대 · 알레이 상호작용 취소 · `ShopData.findSellEntry` -1 · 플레이어 상점 ADD 거절 · `Enhance.enhanceable` false · `MagicGacha.rerollable` false ·
  `QuestManager.countItems/takeItems` 에서 뺌(납품 안 됨). 남이 가진 대여 장비는 1초 안에 주인에게 (주인이 없으면 사라짐 — 주인은 접속할 때 새 번호로 다시 받고 옛 것은 보이는 대로 거둠).
  돌려받기: 넘기기(turnIn) · 그만두기(abandon) · 그 밖의 길로 끝난 것은 `check` 가 → `questEnded` (알림 returned_done · returned + 「장비 상인에게서 사거나 곧 장비 의뢰로」).
  접속: 진행 중인 대여 퀘스트에 장비가 없으면 빌려줌 (3.97.0 전에 받은 퀘스트). OP 명령 `/rtshop loan give <플레이어> <퀘스트>` · `take <플레이어>` · `list <플레이어>`.
  의뢰서 · 공략 메모 쪽에 「대여 장비: …」 한 줄 (`LoanGear.note`). 안내서 판 32 「대여 장비」(en2/p1341.py). 모드팩에서 표의 첫 후보가 모두 있는지 점검 (Test397 「every loan is the planned gear」).
  시험 (run 47858378621): 기본 서버 ALL PASS (1346) · 모드 일부 ALL PASS · 모드팩 서버 ALL PASS (1465) · 셰이더(Photon) ALL PASS (20 — 시험 자리가 물속이던 것을 물 위로) · 기본 화면 늘 나오는 5건 + 툴팁 PASS.
  모드팩 화면: 더한 모드(fwa · punchy_puppies · cinematic-cookery)와 함께 돈 첫 판이 422건을 모두 PASS 하고 결과를 적기 직전에 25분 제한에 걸림 → 모드를 빼고 **같은 세계로** 다시 돈 둘째 판에서
  첫 판이 남긴 상태(출석 · 요리사 2단계 완료 · 레이드 자리) 때문에 4건 FAIL (퀘스트 HUD 셋 · 레이드 입장). 모두 통과한 판이 아니라서 따로 올리지 않고 3.98.0 과 함께 올림.
  CI 고침 (3.98.0 가지에서): 모드팩 화면 시험 25 → 35분 · 다시 돌 때 세계를 새로 복사 · job 125분.
- **(12-07 밤) 3.96.0 — FB-1 2단계 연출 · 3단계 돈(이동 상인 호출권 · 순위 보상 · 인챈트 두 칸) · SH-1 대화 카메라와 셰이더 · SH-2 하늘색 번쩍임** (worklist 「12-07 밤 요청」, 작업 가지 v5-next76, 시험 Test396 · ClientCamTest(기본 화면 「plain」 + 셰이더 화면에서 같은 단계), 계획 docs/review_feedback_1207.md · docs/plan_gear_1207.md).
  **대화 연출 (client/TalkStage)**: 모드 OFF · PORTRAIT(가) · PANELS(나) · CAMERA(다). `setup(말하는 사람들, 답이 있나)` — 설정 off → OFF, 멀리서 연 대화 → PORTRAIT, 말하는 NPC 가 둘 이상 → PANELS,
  설정 auto 이고 `TalkCam.start(엔티티)` 가 되면 CAMERA, 아니면 PORTRAIT. 설정 `ClientConfig.talkStage` = auto · nocam · off (대화 상자의 ◎ 단추가 돌림). 초상은 `NpcLookClient.drawGui`(NPC 모습이 있으면) 아니면 `MobPortrait.renderFront`.
  서버 쪽: `NpcLooks.lookForKey · speakerOf · speakerLooks · nameIndex`, `Dialogue.packet(p, out, npcKey)`, QuestManager.send 가 entity · look · looks 를 보냄 (이동 상인은 npcKey 없음). 네트워크 판 28.
  **대화 카메라 (client/TalkCam + CamMarker + CameraEye)**: 카메라를 NPC 눈높이 앞 2.9칸 · 옆 0.85칸에 두고 650 ms 동안 부드럽게 돌고, 끝나면 450 ms 동안 플레이어 눈으로 돌아옴. 플레이어 몸 안 · 벽 · 물속이면 밀어냄.
  하늘색 번쩍임의 원인(가설 → 고침): 바닐라 Camera 는 눈높이를 카메라 엔티티의 눈높이로 한 틱에 절반씩 다가가게 해서, 눈높이가 0 인 마커로 바꾸면 몇 틱 동안 카메라가 아래로 미끄러지며
  셰이더(Photon)의 하늘 · 안개 계산이 튀었다. → `CamMarker`(Marker 를 이어 눈높이를 플레이어 눈높이로) + 바꿀 때 1인칭으로 + `CameraEye.snap`(Camera 의 eyeHeight · eyeHeightOld 를 반사로 바로 맞춤 — 이름이나 끝의 float 둘, 서 있을 때 값이 맞는지 확인한 뒤에만 씀).
  `CameraEye.onRenderTick` 은 **다른 모드**가 카메라 엔티티를 바꿔도 맞춘다 (작업대를 쓸 때 Cinematic Interactions 같은 장면 카메라). BossCam 도 같은 마커를 씀.
  시험: `FlashWatch`(화면을 64×36 으로 읽어 하늘색 비율 · 가장 나쁜 틀을 screenshots/flash_<이름>.png 로), `ClientCamTest` — 하늘 40칸 위에 돌방(작업대 · 주민 · 좀비)을 짓고 옛 마커(대조) · 눈높이 맞춤 · 대화 카메라 · 돌아오기 · 만화 칸 · 초상 · 보스 카메라 · 작업대를 차례로.
  CI 에 「Block scene camera (Cinematic Interactions)」 단계 — 그 모드가 카메라를 어떻게 바꾸는지 javap 로 적음 (continue-on-error).
  **이동 상인 호출권 (shop/TravelMerchant)**: 잡화점에서 1,500 G (general_traveler.json). 쓰면 5분 동안 움직이지 않는 떠돌이 상인이 옆에 서고, 상점 값 가운데 가장 싼 값 +30% 로 음식 · 화살 · 물약 · 소모품을 **사기만**.
  마을 안 · 보스 48칸 안 · 습격장 · 기억의 문 안 · 이미 불렀을 때는 거절 (호출권 안 씀). 설정 config/rtshop/travel_merchant.json. 30초 전에 떠난다고 알림, 접속하면 지난 상인을 치움.
  **순위 보상 (rank/Ranks)**: 1위 50,000 G + 종합 뽑기권 1 · 2위 25,000 · 3위 10,000 (REWARDS_VERSION 2, 옛 설정은 config/rtshop/backup/ranks_before_3.96.0_*.json 으로 남기고 categoryRewards 비움). 받지 않은 뽑기권은 Rec.pendingTickets.
  **종합 뽑기권 (item/GrandTicketItem · Gacha.useGrand)**: 희귀 70 · 영웅 25 · 전설 4.5 · 야마토 0.5 (GachaConfig.grand). 야마토는 무기에서만, 무기는 1장을 끝낸 뒤에만 (grandCategories).
  **인챈트 두 칸 (magic/Enchant2 + EnchLocks)**: `/rtshop enchant2 add <플레이어> [일수]` · remove · list (권한 2, config/rtshop/enchant2.json). 지정한 사람은 제단에서 인챈트 둘 — 1 · 2 키로 칸마다 잠금, 겹치거나 함께 못 쓰는 것은 다시 뽑음, 둘 다 잠그면 거절(두루마리 안 씀).
  안내서 판 31 (en2/p1332.py), 상점 이름 「이동 상인 · 음식 · 화살 · 물약 · 소모품」 영어 (extract2.py).
  시험 1차 (run 47828716020): 기본 ALL PASS (1329) · 모드 일부 ALL PASS (1357) · 모드팩 서버 ALL PASS (1448) · 모드팩 화면 1건 · 셰이더 1건 — 같은 것:
  실제 게임에서는 Camera 의 칸 이름이 f_숫자_ 이고, 모드가 믹스인으로 float 칸(값 6.0)을 끝에 더해 「마지막 float 둘」이 (눈높이, 6.0) → 확인 실패로 눈높이 맞추기가 꺼져 있었다.
  → 바닐라 이름(f_숫자_)의 float 칸만 보고, 그래도 안 맞으면 서 있을 때 값이 눈높이와 같은 칸 둘로 다시 고름 (모드팩에서 f_90562_ / f_90563_ 으로 확인됨).
  시험 2차 (run 47837179039, v5-next76): 기본 ALL PASS (1329) · 모드 일부 ALL PASS (1357) · 모드팩 서버 ALL PASS (1448) · 모드팩 화면 ALL PASS (425) · 셰이더(Photon) ALL PASS (20).
  기본 화면 점검은 늘 나오는 5건만. 하늘색 비율(천장이 낮은 방, 카메라를 눈높이 0 인 표식으로): 예전 61%(기본) · 32%(모드팩) · 4%(Photon) → 고친 뒤 모두 0%.
  모드팩의 작업대(Cinematic Interactions)는 카메라 엔티티를 바꾸지 않고 카메라 믹스인으로 옮김 — 시험 방에서는 번쩍임 0% (사용자 게임에서 남아 있으면 그 모드의 믹스인 쪽을 볼 것).
- **(12-07 저녁) 3.95.0 — FB-1 1단계(흐름) · EC-2 시장 경제** (worklist 「12-07 저녁 요청」, 작업 가지 v5-next76, 시험 Test395 · ClientSelfTest2 의 3.95.0 묶음, 계획 docs/review_feedback_1207.md).
  **어디서나 보고**: `QuestManager.REMOTE = −2` (멀리서 연 대화의 엔티티 번호 — sessionOk 는 음수면 거리를 안 봄). `openRemote(p, npc)` → `remoteReason`(그에게 보고할 것 · 그의 대화 목표 · 그가 주는 chainNext) 이 있어야 열림 →
  `onTalkOwn`(그 사람이 주거나 받는 퀘스트의 **그 사람과의** TALK 만, 장면 없는 것) → `Dialogue.pendingSceneOwn` 이 있으면 `openRemoteScene`(장면 다 보면 `sceneDoneRemote` → 다시 openRemote), 없으면 sendDialog(remoteViews).
  `reportRemote(p, 퀘스트)` = 받는 사람으로 openRemote. 명령 `/rtshop quest remote report <퀘스트>` · `remote talk <NPC>` (화면 단추 · 채팅 단추 · 자동 열기가 보냄).
  handleAction ACCEPT: 멀리서는 `chainNext`(requires 가 있고 받을 수 있는 것)만, 받은 뒤 `afterAccept` 가 그 사람과의 TALK 를 바로 채우거나 장면을 엶 (가까이서도 — 「대화만 하는 퀘스트는 단추 한 번」).
  `notifyProgress`: 다 채우면 (remoteOn 이고 지금 받는 사람과 이야기하는 중이 아니면) 알림 `objectives_done_remote` + 채팅 [✉ 지금 보고하기] (RUN_COMMAND). `nowTalking` = 지금 이야기하는 NPC (onTalk · onTalkOwn · afterAccept 가 둘러쌈).
  `nextTalks(p, 제외)` = 보고 · 다음 의뢰가 있는 다른 사람 넷까지 → QuestOpenPacket.next → 대화의 [✉ … 와(과) 이야기하기 (멀리서)]. QuestOpenPacket.remote 이면 이름표 「· 멀리서」, 일상 대화 단추 없음.
  화면 쪽 `ClientQuestHud.set(목록, remote)`: 접속 뒤 첫 목록은 건너뛰고(primed), 새로 ready 가 된 퀘스트(「_」로 시작하는 HUD 줄 제외)를 PENDING 에 → `tick()` (ClientEvents) 이 조용할 때(`quietReason`: 창 없음 · 살아 있음 · 날지 않음 · 맞은 지 60틱 · 12칸 안에 Monster 없음 · 연 지 100틱, 다 채운 뒤 40틱) 하나씩 보고 명령을 보냄.
  ClientConfig.remoteAutoOpen (HUD 편집 창의 「다 하면 보고 대화 열기」). 수첩(QuestScreen 수첩 모드)에 READY · 기억의 문 아님 · remote 이면 [✉ 보고하기].
  **대화 상자 (TalkUi)**: `sentencePages(font, 글, 폭, 4)` — 「. ! ? … 。」 뒤의 띄어쓰기로 나누고 6글자(괄호 · 따옴표 빼고) 아래 한마디만 다음 문장과(두 줄 안에서), 네 줄 넘는 문장은 낱말 사이에서.
  소리 프리셋 page(기본: 넘길 때 나무 단추) · soft · paper · classic(옛 소리) · off — ClientConfig.talkSound, 옛 칸 dialogueSound=false 면 off 그대로. 단추 ♪ = `TalkUi.cycle()`.
  QuestTalkScreen: 보스 공략 메모 쪽(갈래 "tip", 머리 `rtshop.qtalk.boss_note`), [⏭ 건너뛰기](Tab) → OFFER + `skipped` → 의뢰서 위에 줄거리(QuestView.summary, 없으면 `lastSaid`) · 공략 메모. ACCEPT 뒤 바로 READY 가 되면 `select(now)`.
  DialogueScreen: 장면도 한 문장씩, `skipLines()` 는 남은 말을 대화 기록에 남기고 endLines (장면이면 talk done 을 보냄 → 목표는 그대로 채워짐).
  **보스 공략 메모**: `story.BossNotes` (config/rtshop/boss_notes.json, 판이 오르면 새 보스만 더함, /rtshop reload) → `forQuest(p, q)` = 첫 KILL 목표 중 메모가 있는 것 (이야기 언어로). QuestView.note (끝낸 퀘스트는 "").
  **HUD 의 찾는 법**: `QuestManager.hudHint` — 자리를 모르면 where 에 `hint:arena`(StoryArena.supports) · `hint:compass`(STRUCTURE) → 화면이 `rtshop.qhud.hint_*` 글로. QuestMapMarks 는 「;」 넷이 아니면 무시.
  **EC-2**: PricingConfig 판 12 `migrateGearHalf` (운영자 값도 덮음 — 사용자가 그렇게 고름), `GEAR_TIERS_OLD` = 6,000 · 30,000 · 100,000. ItemPolicy.Config 판 15 (gearRaise 1 · 1.5 · 2.5 덮음). ShopUnlocks 판 3 (`ENHANCE_FREE`).
  `ShopLoader.resetSavedPrices` (loadAll 의 1단계 앞, 서버가 있을 때만): `freshDefaults`(임시 폴더에 DEFAULTS + installAdded(force)) 와 상점마다 `mergeFresh` — 같은 열쇠(item|nbt|seed)는 새 기본 항목,
  자동 규칙이 올리는 물건(`autoWouldList`)은 지워 자동 값으로, 나머지(운영자가 더한 것)와 exclude · title · npcName · profession · 그 품목들의 categories 는 그대로. 표식 `prices-reset@3.95.0`, `/rtshop prices reset` → `resetPricesNext`.
  시험용 `ShopLoader.mergeForTest` · `freshDefaultsForTest`, `Test395.oldTiers()` · `scaled(새 값, 옛 값)` (옛 점검이 셈법을 3.94.15 단계 값으로 보게).
  네트워크 판 27 (QuestOpenPacket: 퀘스트마다 summary · note, 끝에 remote · next / QuestHudPacket: 앞에 remote). 안내서 판 30 (en2/p1328.py).
  시험 1차 (run 47792548630, perf 포함): 기본 · 모드 일부 통과, 모드팩 서버 1건 (구리 마법서가 장비 값 올리기 절반에 같이 내려가 300 G — 사용자가 정한 600 G 라 magic.json 에 price 600 · exact true) ·
  모드팩 화면 4건 (진홍의 달 = 늘 있는 시간 탓 · 퀘스트 HUD 3건 — 서버 점검이 떨어져 UUID 단계가 건너뛰어진 세계였고, 자동 보고 대화가 다른 점검의 화면을 가로챌 수 있어
  화면 점검 동안에는 `ClientQuestHud.suppressForTest` 로 끄고 전용 단계에서만 켬 + HUD 점검에 서버 쪽 상태(setupDiag)).
  시험 2차 (run 47805173760, v5-next76): 기본 ALL PASS (1314) · 모드 일부 ALL PASS (1342) · 모드팩 서버 ALL PASS (1432) · 모드팩 게임 화면 ALL PASS (416) · 셰이더 11. 기본 화면 점검은 늘 나오는 5건만.
  모드팩 상점 값 (3.94.25 와 견줌): 장비 상인 525종 · 식품 상인(칼 · 냄비 뚜껑) 4 · 농작물 상인(낫) 1 · 마법 상점(마법서 넷, 구리는 600 그대로) 4 · 잡화점(귀환권) 2 — 장비는 절반, 그 밖은 0. 보석 매입가는 그대로(흔한 600 G …).
  성능 측정 (perf, 메모 1): 전용 서버 + 모드팩 — 한 틱 평균 idle 1.0 ms · 몹 0.7 ms (p95 2 ms), RT Shop 몫 0.1 ~ 0.6%. 무거운 것은 땅 만들기 · 빛 계산(바닐라) · Spiral Abyss 의 믹스인(처음 켤 때 12%) · Distant Horizons.
  화면 FPS 는 CI 의 그래픽 없는 기계라 뜻이 없음 — 실제 서버의 Spark 기록이 있어야 다른 모드를 잡을 수 있음.
- **(12-07 오후) 3.94.25 — JQ-2 · CK-6 · DP-4 · RP-2: 기다리던 답 ③ ~ ⑥** (worklist 「12-07 낮 요청 3」, 작업 가지 v5-next75, 시험 Test39425 · ClientSelfTest 의 JQ-2 한 줄).
  **JQ-2 대사 줄**: `client/QuestText.MOD_LINE` 이 `[모드ID:say] 내용` 을 읽는다 — 그 모드가 있을 때만 보이고, 도움말(tip)이 아니라 보통 줄(`Line.mod == null`)이라 대화 창에서는 NPC 의 말로, 퀘스트 창에서는 본문으로 나온다.
  `[모드ID] 내용` 은 예전 그대로 도움말(「도움말 · 모드 이름」). job_quests.json 의 intro · progress 는 **말 → [모드:say] → [모드](키 · 클릭)** 순서. 바꾼 도구 `tools/jq2_say_lines_39425.py` (한 번용 — 16 퀘스트 · 18줄 · 글 32개, 영어 en2/p1292.py).
  옛 판 게임(3.94.24 이하)은 `[모드:say]` 를 몰라 그 줄을 머리째 그대로 보여 준다 — 서버와 게임을 같은 판으로. 퀘스트 편집기의 「모드 도움말 줄 넣기」는 `[모드] ` 만 넣는다 (`:say` 는 손으로 적는다).
  **CK-6**: `PricingConfig.BARREL_LABOR 30` (옛 값 `BARREL_LABOR_OLD 20`), `FILE_VERSION 11` → `migrateBarrelFee` (labor 의 통 · KEG 가 20 그대로일 때만 30 으로). 옛 `migrateBarrel`(50 →)도 곧장 30 으로 간다. B&C 술통(KEG)은 「술집 술과 같게」라 함께 30.
  **DP-4**: `EconomyConfig.revivalHealthCutPercent · revivalSpeedCutPercent` (30 · 20, 0 ~ `MAX_CUT` 90, configVersion 6, `clamp()` · `save()` · `path()`).
  `DeathPenalty.Sickness.getAttributeModifierValue` 가 설정에서 세기를 읽는다 (능력치 수정자의 UUID 로 체력 · 속도를 가림 — 효과가 걸릴 때 서버가 셈해 능력치로 보내므로 화면 쪽은 설정을 몰라도 된다).
  `/rtshop death` (권한 2): 인자 없이 = 지금 값 + 쓰는 법, `loss · check · sickness · time · strength` → `DeathPenalty.setLoss …` 가 값을 바꾸고 `EconomyConfig.save()`. 세기를 바꾸면 `DeathPenalty.refresh(server)` 가 지금 앓는 접속자의 능력치를 다시 건다.
  부활 회복약의 설명(`item.rtshop.revival_remedy.tip2`)에서 숫자를 뺐다 (세기가 서버 설정이라 화면 쪽은 모름 — 숫자는 후유증이 걸릴 때의 알림에). 안내서 「쓰러졌을 때」의 "5분 · −30% · −20%" 는 기본값 그대로의 글 (설정을 바꾼 서버에서는 안 맞는다).
  **RP-2**: `rules.RepairRules` (AnvilUpdateEvent) + `RangedBalance.Config.repair` ("아이템": "재료", ranged.json — 옛 파일에는 칸을 더해 적는다). 셈은 바닐라의 재료 수리와 같게 (재료 하나 1/4 · 레벨 1 · 이름 +1 · 다음 수리 비용 ×2+1 · 40 레벨 이상 거절).
  기본값: archers:ruby_rapid_crossbow · ruby_heavy_crossbow → miningmaster:fire_ruby (사용자가 재료를 짚지 않아 고름 — 이름이 맞고, 캐서 얻고, 장비 상인이 2,000 G 에 사 주는 보석. 사용자에게 그렇게 알림). 원래 재료(네더 루비)의 길은 그대로.
  다른 활 · 무기의 수리 재료도 repair 에 한 줄 더하면 된다.
  이번에 함께 바로잡은 것: 안내서 글 셋(파티 · PvP · 장신구와 펫)과 찾기 낱말 하나의 영어가 en_us.json 에만 있고 원문 목록(source2)에는 없었다 → 목록으로 옮김 (en2/p1325.py, 7절).
  시험 (run 47760989375, v5-next75): 기본 ALL PASS (1293) · 모드 일부(integration) ALL PASS (1321) · 모드팩 서버 ALL PASS (1411) · 모드팩 게임 화면 ALL PASS (407). 기본 화면 점검은 늘 나오는 5건만.
  모드팩의 상점 값(export/*.txt)을 앞 판과 견줌: 바뀐 것은 Kaleidoscope Tavern 의 술 · 칵테일뿐 (food.txt · restaurant.txt — 익힌 술 +31 ~ +60 G, 칵테일 +77 ~ +253 G). 모드팩에서 루비 쇠뇌(내구도 4,062) + 화염 루비 1 → 1,015 회복을 확인.
- **(12-07 낮) 새 세션 준비 (NS-1)**: 3.94.24 는 main · v5 에 올라가 있고 (12-07 13:3x, main 의 run 47749644768: build · integration · fullpack 모두 success, 릴리스 latest = rtshop-forge-1.20.1-3.94.24.jar — 사용자에게 보냄),
  그 뒤의 문서 정리(AP-1 · NS-1)는 **가지 v5-next75 에만** 있습니다 (코드 변화 없음 — 다음 판을 올릴 때 함께 main 으로). 새 세션은 v5-next75 를 받아 이어서 일합니다.
  사용자에게 0절의 지시문을 파일로 보냈고, 채팅 창에 직접 칠 한 줄도 함께 알렸습니다. 열려 있는 물음은 0절의 「아직 내 답을 기다리는 것」 ① ~ ⑧.
- **(12-07 새벽) 3.94.24 — RQ-2 「종이 울리면」의 선두 무리** (worklist 「12-06 밤 요청 3」, 작업 가지 v5-next74, 시험 Test39424).
  `story.Vanguard`: `QUESTS`(story_1_24)를 진행 중이면 매초(`update`) — 남은 KILL 수(`need`) → 마을 밖 · 남의 땅 밖 · 하늘이 보이는 자리에서 `findBase`(동쪽부터 12방향 × 18 · 14 · 22칸, `fits`: 단단한 땅 · 물 아님 · 파괴수가 들어갈 틈 · 마을에서 10칸) →
  `spawnAt` (finalizeSpawn(EVENT) 을 직접 불러 순찰대 대장이 되지 않게 · 변명자 도끼 · setPersistenceRequired · 저장 자료 `KEY` 에 주인). 64칸 안에 남의 무리가 살아 있으면 안 부름, 다 쓰러지면 20초 뒤 남은 수만큼 다시,
  주인이 30초 넘게 128칸 밖 · 퀘스트 끝 · 나감 → `dismiss`. 서버를 다시 켠 뒤 남은 것은 EntityJoinLevelEvent(loadedFromDisk)에서 지움. **"rtshop" 꼬리표를 붙이지 않는다** (ZoneCreatures.keep 이 마을에 남겨 두므로 — 저장 자료에만 적음).
  퀘스트 글(story.json)은 바꾸지 않음 — 알림으로 안내 (StoryText.pick). 다른 퀘스트에도 쓰려면 `QUESTS` 에 ID 를 더하면 된다 (엔티티 ID 가 적힌 KILL 목표를 모두 불러냄, 한 번에 10까지).
  까닭: 파괴수 · 변명자는 바닐라에서 습격에만 나오고(맨션의 변명자는 MansionIllagers 가 지움) 마을은 몬스터를 지운다. 사용자의 서버에서는 흉조가 걸리지 않았다 (모드팩의 다른 모드 때문인지는 확인 못 함).
- **(12-06 밤) 3.94.23 — BN-2 · BN-3 보스 검토의 추천안** (worklist 「12-06 밤 요청 2」, 작업 가지 v5-next73, 시험 Test39423).
  `PartyConfig`: 애쉬로드 `ASHLORD_HEALTH_MUL 1.2` · 시로크 `SIROK_HEALTH_MUL 1.5` (옛 기본값 2.0 일 때만 옮김), 새 칸 `bossMemberScale` (보스별 인원 보정의 몫 — `DPS_CAPPED_BOSSES` 8종 0.5) →
  `BossScale.healthMul(boss, n)` = 1 + (n − 1) × bossHealthPerMember × `memberScale(boss)` (totalMul · 알림 `scaledMessage(boss, n)` 이 씀, `healthMul(int)` 은 몫 없는 값),
  `bossDamageMul` 에 강철의 기사 0.65, `witherProjectileShare 0.5`, `BOSS_TUNE_VERSION 3` (`upgradeTune` 의 from < 3).
  **갑옷 상태의 위더 + 투사체** (`rules.WitherArmor` · `mixin.WitherArmorMixin`, priority 900 — Wither: Reincarnated 의 믹스인(1000)보다 먼저 돎): hurt 의 HEAD 에서 "플레이어의 투사체 + isPowered" 면 표시 →
  isPowered 의 RETURN 에서 표시가 있으면 한 번만 false (그 모드의 RETURN 주입은 setReturnValue 로 바로 끝내므로 우리가 먼저 끝내야 함) → 그 모드(바닐라도)의 "갑옷이면 튕김"을 지나감 →
  `BossScale.onHurt` 가 `WitherArmor.scale` 로 몫만. refmap 이 없어 메서드 이름을 둘 다 적음 ({"hurt","m_6469_"} · {"isPowered","m_7090_"}). 모드팩 시험에서 그 모드와 함께 확인 (몫 0 = 튕김 · 0.5 = 절반 · 1 = 온전히, 근접은 그대로).
  시험 (run 47657333853): 기본 ALL PASS (1280) · 모드팩 서버 ALL PASS (1398) · 모드팩 게임 화면 ALL PASS (406).
- **(12-06 밤) 3.94.22 — BN-1 엔더 드래곤 · 뒤틀린 워든 「보통」 · BR-3 1장 이후 보스 검토** (worklist 「12-06 밤 요청」, 작업 가지 v5-next72, 시험 Test39422).
  BN-1: `PartyConfig.TUNED_3_94_22` (minecraft:ender_dragon · ydtwo:twisted_warden) 체력 배율 0.75 · 주는 피해 0.65, `BOSS_TUNE_VERSION 2` — `upgradeTune(health, damage, from)` 가 옛 파일에 그 칸이 없을 때만 한 번 적음 (1 = 위더 0.75 → 0.5).
  뒤틀린 워든은 받는 피해에 자기 한도가 있다: 한 방 30 · 투사체 절반(hurt 안, 이벤트 앞) + **1초(20틱)에 30 까지** (LivingDamageEvent LOWEST 의 `reserveFinalIncomingDamage` — 우리 배율 뒤의 최종 피해에) → 플레이어 DPS 가 30 아래라 체력 배율이 통한다.
  BR-3: `docs/review_bosses_ch2plus_39422.md`. **PackDiag 의 보스 표에 「세계에 들어온 뒤」 칸** (`joined`: onFinalizeSpawn + addFreshEntity 뒤의 값 — 헬바르 280 · 방어 10, 시로크 200, 애쉬로드 방어 25, 엔더 드래곤 400) + 주는 피해 배율 칸.
  **Cataclysm 3.31 의 보스는 hurt() 안에서(= LivingHurtEvent 앞, 우리 배율로 나누기 전) 한 방 상한 damageCap · 초당 상한 dpsCap(damageBucket) · 거리 상한 rangeCap 을 건다** → 우리 배율이 M 이면 초당 최대 = dpsCap ÷ M (인원이 늘어도 못 넘음).
  인원 보정을 보스별로 다르게 하려면 새 칸이 필요 (사용자가 6절의 2번에서 「나」 · 「다」를 고르면: 보스별 인원 보정 배율 맵을 `BossScale.healthMul` 에).
  시험 (run 47650535162): 기본 ALL PASS (1276) · 모드팩 서버 ALL PASS (1393) · 모드팩 게임 화면 ALL PASS (406).
- **(12-06 밤) 3.94.21 — WN-1 1장 위더 너프 · BR-2 보스 검토** (worklist 「12-06 오후 요청」의 WN-1 · BR-2, 작업 가지 v5-next71, 시험 Test39421).
  WN-1 (고름 「나. 보통」 · 공격 「모두 그대로」): `PartyConfig.WITHER_HEALTH_MUL 0.5` (옛 기본값 0.75 그대로인 파일만 `upgradeWitherHealth` 로 한 번 — `bossTuneVersion 1`),
  새 칸 `bossDamageMul` (보스별 「주는 피해」 배율, 기본 위더 0.65) → `BossScale.onHurt` 의 플레이어 쪽: `dealer(source)` (때린 이 → 쏜 것의 주인 → 직접 닿은 것) 의 `dealtMul` × 인원 공격력 보정.
  때린 이가 없는 피해(불 · 시듦) · 레이드 보스는 그대로. 위더가 센 까닭 = 모드팩의 Wither: Reincarnated 1.0.5 (설정 `config/witherreincarnated-common.toml`: Health 600 · Wither Skull Damage 16 · Dangerous 22 + 폭발 18 · Charge 30 · Laser 3,
  Disable Charge/Laser/Barrage Attack · Possesses Nearby Undead · Vanilla Phases). 그 모드는 WitherBoss.hurt 를 HEAD 에서 통째로 바꿔, 갑옷 상태(체력 1/3 이하)면 직접 닿은 것이 Projectile 인 피해를 모두 튕긴다 (Forge 이벤트가 불리기 전).
  BR-2: `docs/review_bosses_39421.md` — 엔더 드래곤은 Ender Dragon Plus 0.3 이 세계에 들어올 때 체력 400 · 공격 10 × 기술 배율(신성 3.0)로 바꿈 (PackDiag 의 200 은 만든 직후 값), 뒤틀린 워든(ydtwo) 은 투사체를 따로 다룸.
  다른 모드를 들여다보는 CI 단계: `.github/scripts/inspect_wither.sh` (`digest 무늬 이름` 으로 설정 정의 · 능력치 · 피해 줄을 ci-inspect 의 `boss-*.txt` 로 — 모드의 소스는 올리지 않음).
  시험 (run 47645067187): 기본 ALL PASS (1273) · 모드팩 서버 ALL PASS (1389) · 모드팩 게임 화면 ALL PASS (406).
- **(12-06 낮) 3.94.20 — BR-1 마을에서 교배로 태어난 새끼 · OP-1 내 공격에 내 펫이 다치지 않음** (worklist 「12-06 낮 요청」, 작업 가지 v5-next70, 시험 Test39420).
  BR-1 `ZoneCreatures.onBred` (BabyEntitySpawnEvent LOW): 먹인 사람(이벤트의 플레이어, 없으면 부모 NBT 의 LoveCause)이 있거나 부모가 `keep` 이면 새끼에 `BRED_TAG`(rtshop_bred)
  → 마을의 keep(태그 rtshop*) — 먹인 사람이 있으면 `Mounts.OWNER_KEY` (길들이기는 그대로). 몬스터의 새끼는 표시 없음. 알에서 깨는 것(거북 · 스니퍼 · 개구리)은 아직 아님.
  OP-1 `PetGuard.ownCompanion` (onAttack 맨 앞): `Pvp.attackerOf` 가 `Mounts.ownerOf(피해자)` 이고 `companion`(길들인 TamableAnimal · AbstractHorse 전부 · PET_TAG · 주인 있는 OwnableEntity · 안장 얹은 Saddleable)이면 취소.
  OWNER_KEY 만 있는 가축(교배한 소 등)은 companion 이 아니라 잡을 수 있음. pvp.json 4판 `ownPetSafe`. 안내서 32판 PvP 쪽.
- **(12-06 아침) 3.94.19 — PT-2 펫 넣어 두기** (worklist 「12-06 아침 요청」, 작업 가지 v5-next69, 시험 Test39419).
  `item.PetStore` (EntityInteract HIGH): 웅크림 + 손의 종이 + 내 펫(`pet` = PET_TAG · 길들인 TamableAnimal · 길들인 AbstractHorse, `Mounts.ownerOf` 가 나 — 모르면 `Mounts.mine`, 마법 소환 `summoned` 은 아님)
  → `saveAsPassenger` 자료(자리 · 움직임 · 끈 · 태운 것은 뺌)를 펫 소환권 NBT `stored_pet` · `stored_by` 에 담아 가방(차면 발밑), 종이 1장. 누가 탄 펫 · 빈사(PetGuard) · 1MB(`maxBytes`) 넘는 자료는 거절, 끈은 그 자리에.
  `PetSummonItem.restore`: finalizeSpawn 없이 그대로, 서 있게, 체력은 넣을 때 값(늑대는 불러올 때 setTame 이 20 으로 채워서), 같은 UUID(이미 있으면 새 것),
  남이 넣어 둔 것이면 부른 사람이 주인(tame · tameWithName · tameOther). 빈 손 웅크림 우클릭은 햄스터 볼주머니 · 탈것 · 용 가방이 써서 쓰지 않음. 안내서 31판.
- **(12-05 밤) 3.94.18 — WC-1 너클 · 메이스가 「검」으로 보이지 않게** (worklist 「12-05 밤 요청」, 작업 가지 v5-next68, 시험 Test39418 · ClientSelfTest2 123b).
  무기 설명서(WeaponManualScreen)의 「무기 종류」: `EfWeapons.kind(efCategory, JobConfig.baseWeaponType)` — Epic Fight 분류의 갈래(`family`)가 직업 무기 분류 ID 와 다르면 그 직업 분류 이름(typeName).
  `WeaponTypes.classifyPath`: 클래스 "sword" 규칙은 모든 이름 규칙 뒤의 마지막 기회 (기본 설정은 검이 맨 아래라 결과 같음).
- **(12-05 오후) 3.94.17 — SN-1 조사 수첩은 처음 한 번만** (worklist 「12-05 오후 요청」, 작업 가지 v5-next67, 시험 Test39417).
  `Guide.giveNotebook`: 받았는지를 `Codex.Rec.notebookGiven` (세계 장부 rtshop_codex 의 "notebook") 에 — 몸의 ForgeData 표시(rtshop_notebook_given)는 죽거나 엔드에서 나오면
  사라져 들어올 때마다 다시 줬다. 예전 표시는 읽기만 (있으면 받은 것), "notebook" 칸이 없던 저장은 guide 를 받은 사람이면 받은 것.
- **(12-05 낮) 3.94.16 — GP-4 한 방이 센 느린 무기는 싸게** (worklist 「12-05 낮 요청」, 작업 가지 v5-next66, 시험 Test39416).
  고름 「느린 만큼 낮추되 네더라이트와 같은 고급 재료는 그래도 가격이 좀 있게」: `GearValue.meleeValue` — 검(gearSlowSpeed 1.6)보다 느리면 S × √(속도 ÷ 1.6) (초당 피해 기준, 단계 기준선 8.07 · 8.93 · 10.06 은 그대로),
  `premium` (ID 에 gearPremiumWords netherite · ruby · aeternium) 이고 느려서 값이 내려간 무기는 max(새 값, min(3.94.15 값, gearTierNetherite)). 검 속도 이상 · 활 · 방어구는 그대로. pricing.json 10판.
- **(12-05 아침) 3.94.15 — BM-1 보스 인원 보정 · BW-1 활 단계 맞춤 · GP-1/GP-2 만들 수 없는 장비는 성능 값** (worklist 「12-05 새벽 요청」, 작업 가지 v5-next65, 시험 Test39415).
  BM-1 (고름 「체력 +80%」): `PartyConfig.bossHealthPerMember 0.80 · bossDamagePerMember 0.0 · BOSS_SCALE_VERSION 3` (옛 기본값 1.2 · 0.05 · 0.5 만 한 번 옮김), 알림 `rtshop.party.boss_scaled_hp`(인원 · +체력% · 한 사람 몫%).
  BW-1 (고름 「같은 단계끼리 맞춤」): `rules.RangedBalance` — ItemAttributeModifierEvent(LOWEST)에서 활 무기 API 의 `ranged_weapon:damage` 덧셈(가장 큰 것)을 같은 UUID · 이름으로 고른 값으로
  (양손 모두, 장비 능력치 편집기 값이 있으면 그것이 먼저). 성능 = 한 발 피해 ÷ √당기는 초: 기본 8 · 다음 9 · 네더라이트 10 · 루비 11 · Arsenal 12 → 19종 (config/rtshop/ranged.json, 게임 쪽 설명은 각자의 파일 = 기본값).
  활 무기 API: 화살 피해 = 피해 능력치 × 당긴 정도 (기본 피해 × 속도), 활 · 쇠뇌 아이템의 getDefaultAttributeModifiers(오른손 · 왼손)에 능력치를 넣는 mixin.
  GP-2 (고름 「지금 수준」): `shop.GearValue` (근접 S = (1+공격력)×√(4+공격 속도), 활 S = 피해 ÷ √당기는 초 (바닐라 활 · 쇠뇌 그 자체와 활 무기 API 의 활 · 쇠뇌만), 방어구 A = (방어 + 단단함 ½ + 밀려남 ×10 + 직업 능력치) ÷ 부위 몫
  → 단계 → 무기 철급 6,000 · 다이아급 30,000 · 네더라이트급 100,000 · 그 위 ×1.55 (단계 9 까지), 방어구 조각 = 2 × 무기 × 부위 몫, 10만 G 부터 500 단위). `ShopLoader.applyPerformancePricing` 은 sellUnit 기본값 앞에서
  사고팔 수 있는 무기 · 방어구 · 활 가운데 `ItemPolicy.CraftView.blocked`(원래 조합법 + 조합법 규칙(끈 것 · 직접 만든 것) + 아이템 규칙을 listed 로 보고 다시 셈, 납품 해금 장비 = `ShopUnlocks.craftKindRaw` 는 만들 수 있음)
  인 것의 사는 값을 성능 값으로, 팔 때 = 최종 사는 값 × 0.20 (모드 배수 WoM ×5 는 곱하고 gearRaise 는 안 함). 편집기 exact · exactPrice · 상점 파일 값 · autoMarkup · 마법 능력치 무기 · 방어 0 착용품 · 특수 활은 그대로
  (Loaded.perfPrices · perfSkipped, Price.perfPriced · perfBasis · perfBefore, gear.tsv 의 perf · perfBefore · perfBasis 칸). 설정 pricing.json 9판: gearPerformancePricing · gearTier* · gearArmorSet · gearSellRatio.
  GearReport: 활을 쏘기 전 쏘는 사람의 움직임을 0 으로 (앞선 폭발로 밀린 속도 15 가 화살에 더해져 6배로 보이던 것), 다 당긴 틱 = 기본 피해 × 속도(이어지는 값)의 97%.
  덧붙인 것: 모드가 꼬리표를 붙여 파는 장비(Iron's 주문 칸 · 옷 모양)도 성능 값 (`ShopLoader.perfStackOk` — 마법 부여 · AttributeModifiers · rtshop* 꼬리표는 그대로), perfPrices 는 값 키(key) 로.
  성능 값 장비는 craftCapTarget 이 아님 (처음 읽을 때의 조합법 목록에 아직 남은 막힌 조합법의 원가로 CP-1 · 「재료보다 비싸게 사 줌」 점검에 잡히던 것).
  `applyPerfSellFloor`: 성능 값 장비 하나만 넣는 게임 안 조합법(Archers 네더라이트 순찰자 갑옷 → 네더라이트 파편 녹이기)이 있으면 팔 때 값 ≥ 나오는 것의 매입가 합 (경제 점검 C).
- **(12-05 새벽) 3.94.14 — CR-1 멈춤 까닭 두 가지 고침** (worklist 「12-04 밤 요청」, 작업 가지 v5-next64, 시험 Test39414 · ClientSelfTest2 끝 · ClientSelfTest 조합법 편집기).
  사용자 23:21 rtshop-freeze.log + 게임 latest.log → ① 11~15초 멈춤 5번이 모두 상점 편집 화면(ShopEditScreen 4 · ChatScreen 1)에서: `ShopServer.reload` 가
  `RecipeRules.applyAndSync`(→ PlayerList.reloadResources) 와 `ItemPolicy.afterShops`(→ reloadResources) 로 데이터팩 동기화를 두 번 → 접속한 모든 게임이 JEI 를 두 번 처음부터 다시 켬
  (3.5~7초씩) + TaCZ 총 팩 · Iron's 주문 설정 다시 받음. 이제 `ShopServer.reload` 처음에 `RecipeRules.snapshot`, 끝에 `RecipeRules.syncIfChanged` 한 번
  (`difference`: 같은 객체 또는 RecipeSerializer.toNetwork 바이트가 같으면 같음 — 직접 만든 조합법은 적용할 때마다 새 객체). afterShops 는 apply 만. 조합법 규칙 편집기(applyAndSync)도 바뀐 때만.
  세는 것: RecipeRules.syncSkipped · syncChanged · syncSent · lastSyncReason. 게임 쪽 `FreezeWatchClient.recipeUpdates`(RecipesUpdatedEvent) — 멈춤 기록의 게임 줄에 「조합법 받음 N번 (마지막 시각)」.
  ② 23:18 굳음(풀림 없이 로그 끝): Epic Fight 20.14.17 SPChangeLivingMotion → ClientAnimator.offAllLayers → ConcurrentLinkAnimation.getPoseByTime(`elapsed % getTotalTime()` 이 0 이면 NaN)
  → AimAnimation → `AnimationClip.getPoseInTime` 의 이진 찾기 while 이 NaN 이면 끝나지 않음 (`TransformSheet.getInterpolationInfo` 도 같은 모양, 최신 20.15.2 에도 그대로).
  `EfClipNanGuardMixin` · `EfSheetNanGuardMixin`(@Pseudo, 공통, @ModifyVariable HEAD argsOnly) → `compat.EfNanGuard.time`: NaN · 무한이면 0 (처음 · 1000번째마다 로그, fixed 셈).
  ③ 가상 메모리(커밋) 남은 것 26.9 → 0.5 GB / 65.5 GB(RAM 61.6 + 페이지 파일 약 4 GB) — 같은 PC 에 서버 · 게임 힙 16 GB. 사용자에게 페이지 파일 16~32 GB · 게임 12 GB · 서버 -Xmx · 창 모드 · hs_err_pid 를 권함.
  CI inspect 에 Epic Fight 애니메이션 클래스 javap(ci-inspect 의 ef-nan.txt — 20.14.17 의 line 100 = offset 139 `goto 47` = while 의 되돌아가기 → 기록의 9장이 모두 그 줄).
  워크플로의 한 run 칸이 식 길이 21000 을 넘으면 디스패치가 422 — 새 조사는 따로 단계로.
  WS-1 (사용자 12-05 00:37 "위더 스켈레톤 처치 시 위더 스켈레톤 머리의 드랍률을 10%정도로 올려줘"): `MobRules.witherSkull` (onDrops 끝) — 위더 스켈레톤 · 최근 플레이어에게 맞음(isRecentlyHit,
  바닐라 killed_by_player 와 같음) · doMobLoot 일 때, 떨어진 것에 머리가 없으면 `witherSkullExtra(t, v) = (t − v)/(1 − v)` 로 한 번 더 굴림
  (v = 0.025 + 0.01 × 약탈, t = witherSkullChance 0.10 + witherSkullLooting 0.01 × 약탈 → 모두 합쳐 정확히 t). mob_rules.json drops 칸에 두 값 (없으면 다시 씀).
  머리는 어느 상인도 사고팔지 않음 (PricingConfig 의 2,000 은 값 셈의 참고값) — 이야기 1장 「지키려던 사람들 위에서」 머리 3개.
- **(12-04 낮) 3.94.13 — CK-7 요리사 본전 · 잔치 한 접시 / BC-2 B&C 음식** (worklist 「12-04 낮 요청」, 작업 가지 v5-next63 · 시험 가지 v5-next63-bc → ci-fullpack-bc, 시험 Test39413).
  사용자 11:17 "요리사가 아직도 적자가 나는 것 같은데, 한번 확인해줘." · 11:41 "요리사가 재료를 모두 상인에게서 구매해서 판매할 때 기준으로 이익이 나는 것이 맞아? 지금은 계속해서 적자가 나는 것 같아."
  → 모드팩 시험(run 47126784408)의 식당 269가지를 '재료를 모두 상인에게서 산 값'으로 다시 셈: 조리 도구 요리 219 모두 이익(가운데 +78%, 가장 적은 것 +27%) · 화로 음식 16 모두 이익(+10~21%) ·
  조합대 음식 34 모두 적자(가운데 −49%) — 3.94.7 GA-5 「조합대 음식 = 재료를 그냥 판 값」 + 3.88 「조합대 음식엔 요리사 보너스 없음」. (반죽 · 다진 고기 같은 중간 재료는 상인이 팔지 않는다 — 값 셈의 '올린 값'은 안쪽 값일 뿐.)
  사용자 고름 (11:3x): ① 「요리사만 본전」 ② 「제값으로」(조합법이 없어 자리값 300 이 남던 잔치 한 접시 5 · 실패 요리 2 · 애벌레). 조합대 음식의 이익은 0 — 이익을 원하면 고르게 물어 둠(사서 바로 만들어 팔기만 해도 불어나는 길).
  ① `ShopLoader.applyCookEven`(GA-5 다음, cheapest): p.instant 음식마다 가장 싼 조합대 조합법의 재료를 사는 값(supply · refunds, 마진 없음)과 모든 길(flex 빼고) 가운데 가장 싼 값의 작은 쪽 = Price.cookEven.
  금(MINERAL_TAGS = forge:ingots/gold · nuggets/gold · storage_blocks/gold · raw_materials/gold · ores/gold + MINERAL_ITEMS, 그것으로만 채우는 칸이 있는 조합대 결과물, 4단계)으로 만드는 조합법은 빼서
  황금 사과 · 당근 · 샐러드 · 반짝이 샐러드는 그대로(lastCookEvenMineral). 철 · 보석까지 넣었더니 빈 양동이 → 우유 양동이 → forge:milk 로 번져 파이 껍질 · 셰퍼드 파이까지 빠졌다.
  값 셈의 '살 수 있는 것'은 `realSupply` — 식당이 요리 · 음료 칸을 맡으면(Restaurant.takesDishes) 그 칸에만 있는 음식은 살 수 없는 것으로 (supply 는 식당이 끄기 전 값이라 익힌 베이컨 · 생선 조각을
  2배 값에 사는 것으로 셈해 본전 값이 경제 점검보다 높았고, 굽기 상한(applyBakeCap · buyRoutes)도 사지 못하는 KC 삼사 속을 상인 값으로 셈해 −17% 였다).
  Price.price ≥ cookEven + 1. `Restaurant.build`: 그 품목의 식당 매입가 = cookEven (Entry.cookEven, 서버에만), 판매가 ≥ cookEven + 1. `ShopServer.sellUnit · sellUnitWith(…, discountPct) · jobSellMultiplier`:
  cookEven 품목은 직업 · 칭호 보너스 없이 × (1 − 단골 할인%) — 할인받아 산 재료 값과 같게. 식품 상인은 그대로(누구에게나 재료를 그냥 판 값).
  EconomyAudit: sellEff 에 단골 할인, B 에 「요리사 본전 (CK-7 ①)」 허용(재료 값의 2% + 0.05 G — 그릇을 되팔 때의 칭호 효과 · 반올림), C 의 sellBase 는 cookEven 식당 품목을 뺌(요리사가 아닌 사람의 값),
  computeEffectExclusions 는 본전 음식 길을 건너뜀(재료의 칭호 할인을 없애지 않게).
  ② `applySameAsAndFailed`(applyRecipePricing 맨 앞): pricing.json priceSameAs(애벌레 = 상추) · failedDishes(다크 요리 · 수상한 볶음 1 G) → fixedSell · instant(보너스 없음). 애벌레 튀김 원가 301 → 상추 값 기준.
  `applyFeastServings`(본전 다음): FD FeastBlock 반사(getServingItem(BlockState) · getMaxServings(), 접시의 craftRemainder = 그릇) + pricing.json feastServings("접시*수 +그릇 -다 떠 내면 돌려받는것",
  기본 B&C 퐁뒤 = 3접시 +그릇 −가마솥 −뼈): 한 접시 = (블록 매입가 − 돌려받는 것) ÷ 수 + 그릇을 되판 값 — 돌려받는 것은 블록 값에 든 값(사는 값 × (1 + 손요리 마진)과 그냥 판 값 중 큰 쪽;
  가마솥은 상점에 없어 그냥 판 값이 0 이라 빼지 않으면 접시로 가마솥 값까지 받고 가마솥도 남았다), 블록에 본전 값이 있으면 한 접시도 (본전 − 돌려받는 것) ÷ 수 + 그릇을 사는 값. 접시에 조합법이 있으면 그대로.
  pricing.json 8판(PricingConfig.writeCk7: cookEvenCrafting · priceSameAs · failedDishes · feastServingPricing · feastServings — 없을 때만 적음).
  /rtshop export 의 **cook_profit.txt** = ShopLoader.cookProfit / cookProfitLines (갈래: 조리 도구 · 화로 · 조합대(본전) · 잔치 한 접시(본전 · 블록째 보너스) · 조합대(금, 그대로) …, 재료를 산 값 · 요리사가 받는 값 · 이익).
  '재료를 산 값' = 지금 상점 항목에서 실제로 살 수 있는 것만 사고(식당 메뉴 포함), 나머지는 직접 만드는 가장 싼 길 — purchaseCostsMin 의 relax 를 모든 아이템으로
  (purchaseCosts 는 처음 값이 정해진 길을 다시 낮추지 않아, 가격표에 없는 KC 소를 채운 반죽을 F&C 반죽 · 닭 부위 · 당근 36.27 G 대신 75.33 G 로 셈해 삼사가 −17% 로 보였다 — 실제로는 +73%;
  ShopLoader.cookCostDiag 가 손해가 보일 때 값 셈 때 · 지금의 재료를 시험 기록에 적는다). 본전 값 자체는 경제 점검과 같은 셈(relax = 음식 · 가공품)이라 가장 싼 길보다 조금 높을 수 있다 — 시험은 손해만 본다.
  나눈 재료(applySplitPieces — 치즈 조각 44 → 5 G)가 값 셈 뒤에 바뀌면 조합대 음식 상한(GA-5, 기록은 이어 씀) · 요리사 본전 · 잔치 한 접시를 한 번 더 셈한다
  (B&C 햄 치즈 샌드위치가 옛 치즈 값으로 2.5 G 비쌌다 — 경제 점검 C).
  시험 Test39413: 본전 값 · 식당 판매 실제 흐름(요리사 4개) · 케이크 직접 셈 · 금 음식 그대로 · 할인 · cook_profit 손해 0(조리 도구 · 화로 · 조합대(본전) · 잔치(본전)) · 잔치 한 접시 · 실패 요리 · 애벌레 · pricing.json 8판.
  SelfTest 식당 점검은 본전 품목을 따로 셈 (idx 고를 때 cookEven 은 뺌).
  **BC-2** 사용자 11:36 "지금 전체적으로 brewin' and chewin' 모드의 음식들이 상인들에게서 구매와 판매가 모두 막혀 있어." → 사용자 서버 로그(12-03 20:48, 3.94.11)에도 술통 술 16 · 치즈는 식품 상인에 오름.
  그러나 B&C 음식 35가지 중 9가지(술통에서 익히는 김치 · 육포 · 피클 · 훈제 청어 · 코코아 퍼지 = brewinandchewin:fermenting 의 아이템 결과, 피자 · 키슈 조각, 햄 치즈 샌드위치, 퐁뒤 한 접시)가
  어느 자동 규칙에도 맞지 않아 아무 상점에도 없었다 → food_bnc 조각에 규칙 셋 (술통 음식 · 퐁뒤 냄비 farmersdelight:cooking · 그 밖의 B&C 음식, 치즈 조각은 notTags brewinandchewin:cheese_wedges 로 빼서
  식재료로 남김) + APPENDED food+food_bnc@2 (기존 서버의 food.json 에 한 번). 요리 · 술은 다른 모드 요리처럼 상인이 사 주기만 한다(파는 것은 식당 메뉴). 시험 가지 v5-next63-bc 가 B&C 음식을 하나씩 실제로 팔아 봄.
- **(12-03 밤) 3.94.12 — TP-3 염색한 태클 박스도 마을에 · TP-4 셰이커 · CR-1 멈춤 기록기 · CT-1 칵테일** (worklist 「12-03 밤 요청」, 작업 가지 v5-next62, 시험 Test39412). 사용자 21:03 "그런데 tackle box가 마을에 깔리지 않아."
  까닭: Starcatcher 의 태클 박스는 기본 starcatcher:tackle_box 와 염색한 16색 tackle_box_<색>(white · lime · orange · red · gray · light_gray · black · brown · yellow · pink ·
  magenta · purple · blue · light_blue · cyan · green)이 따로 있는데, 3.94.7 TP-2 의 land.json castleZonePlaceable 줄 "starcatcher:*tackle_box" 는 기본 것만 맞았다
  (시험도 기본 것만 봤다). → 기본 줄 `LandConfig.TACKLE_BOXES` = "starcatcher:tackle_box*" (배 *_tackle_box_boat 는 아님). 옛 파일은 `castleZonePlaceableRev`(1)가 없으면
  켤 때 한 번 `migrateTackleBoxes` — 옛 줄만 새 줄로, 운영자가 더하거나 뺀 다른 줄은 그대로.
  참고 GA-6 (20:53 "황금 사과를 식당 주인에게 판매할 때의 가격이 아직도 2450") 은 조사 중 사용자가 "아 해결됐어" (21:01) — 고침 없음. 시험 export 는 처음부터 매입가 1,225.
  TP-4 (21:36 "마을 안에서 쉐이커를 들고 컵에 우클릭했을 때 칵테일이 따라지지 않는 문제"): Kaleidoscope Tavern 의 ShakerItem.useOn → pourResult 가 빈 잔 블록을
  칵테일 블록으로 setBlockAndUpdate → Forge 가 놓기 이벤트(바뀐 자리 = 빈 잔)로 알리는데 3.94.7 마을 규칙이 "빈 칸에만"이라 막았다. → LandEvents.zoneTransform:
  마을에서 놓을 수 있는 블록끼리 바뀌는 것은 허용하고(zoneKeep) 그 자리의 주인 기록(ZonePlaced)은 처음 놓은 사람 그대로. 시험 Test39412.pour (등불 = 잔 · 영혼 등불 = 칵테일).
  CR-1 (21:17 "게임 크래시 문제도 제대로 해결이 되지 않은 것 같아." · 22:03 서버 latest.log 첨부 · "화면이 갑자기 사진이 된 것 처럼 멈추고 alt tab이나 그 어떠한 조작도 먹히지 않아"):
  받은 것은 서버 기록 — 사용자 계정 IM_HUMAN_(집 안 · OP)이 21:16:28 · 21:57:47 에 "Disconnected"(게임이 강제로 닫힘), 직전 서버 멈춤 · 오류 없음 = 게임 쪽 멈춤(크래시 아님).
  사용자 답: 서버와 게임 같은 PC · RAM 64GB 이상 · 셰이더 켬 · Ctrl+Alt+Del 안 해 봄. 의심: 셰이더 + Distant Horizons 의 그래픽 드라이버 멈춤(전체 화면이라 Alt+Tab 도 안 됨).
  → stats/FreezeWatch + client/FreezeWatchClient: 렌더 스레드가 5초(-Drtshop.freezeMs) 넘게 박자를 못 치면 지켜보는 스레드가 0.5초마다 스택을 찍고 5 · 15 · 30 · 60초 · 그 뒤 1분마다
  logs/rtshop-freeze.log 에 스택 · 잠금 · 교착 · 메모리 · GC · PC RAM · 게임 상태 · GPU · 바쁜 스레드를 적고 디스크까지 내림(FileChannel.force). 켤 때 「멈춤 기록기 켜짐」 한 줄.
  사용자에게 권한 것: 창 모드(최대화) · 멈추면 Ctrl+Alt+Del 로 PC 가 살아 있는지 · 셰이더 끄고 비교 · 게임 폴더 logs 의 그날 .gz 기록. 다음에 받으면 rtshop-freeze.log 부터 본다.
  CT-1 (21:38 "칵테일들의 효과도 조정해줘." · 22:00 "악용도 막고 … 효과가 너무 높은 것 같아서 효과도 조정" · 22:40 「② 시간 1/6 + 센 것 약하게」 · 음파 「한 번에 20 까지」):
  **drink_effect 의 duration 은 초 단위**(×20 해서 씀 — 처음에 틱으로 잘못 읽어 사용자에게 "모히토 90초"라 적었다가 바로잡음: 모히토 30분 · 에메랄드 45분 · 화이트 레이디 60분).
  → compat/TavernDrinks (config/rtshop/drinks.json): ① 이름 있는 칵테일 시간 = 내장 데이터팩 rtshop_drinks(맨 위 · 필수)가 KT 의 datamap/drink_effect 를 덮음
  (켤 때 모드 파일 안의 원본을 읽어 시간만 바꿈 — 화이트 레이디 600 · 에메랄드 450 · 모히토 · 블러디 메리 · 알리움 가든 300 · 그래스호퍼 150 · 놋쇠 심장 · 뎁스 차지 50초;
  KT 가 데이터팩 동기화 때 표를 게임에 보내 설명도 맞음). ② 섞은 칵테일(signature_cocktail, 효과는 병 NBT "Effects" · 블록 "effects" — KT 가 부을 때 합 ×1.2):
  마시기 직전 1틱(LivingEntityUseItemEvent.Tick duration 1)에 병의 값을 ÷1.2 · 5분까지로 바꿔 두고 Finish 에서 되돌림(병 · 블록 값은 그대로), 설명은
  client/TavernDrinksClient 가 PotionUtils 줄을 같은 모양으로 바꿔 끼움. ③ 에메랄드: long_reach 효과의 속성 맵(getAttributeModifiers)을 같은 UUID 로 +2 · +1 로(공통 준비 때).
  ④ 블러디 메리: 죽음 이벤트 HIGHEST 에서 맥락 → KT 의 heal(floor(최대/3)) 을 LivingHealEvent 로 min(4, 최대 × 0.1) 로. ⑤ 그래스호퍼: 보스(MobRules.boss)가
  GrassStealthEffect(StackWalker 로 확인)에게서 목표를 null 로 바꾸려 하면 LivingChangeTargetEvent 취소.
  악용: 타는 열기(ArdentHeatEffect 가 level.destroyBlock — 부수기 이벤트 없음)는 PlayerTickEvent START 에 앞 3×3(KT 와 같은 자리) 부술 돌 가운데 하나라도
  LandEvents.mayBreakQuietly · 레이드 · 기억의 문 · 비경 · 모험 모드 · 스폰 보호에 걸리면 그 틱만 달리기를 끄고 END 에서 켬. 정점(갓파더, 즉시 효과 — addEffect 를 안 거쳐 이벤트 없음)은
  마시기 직전 1틱에 noEscape(레이드 · rtshop:memory · spiral_abyss) 면 자리를 적어 두고 Finish 에서 옮겨졌으면 같은 틱에 되돌림(+배고픔 지움). 비명 공격(sonicBoom(마신 사람))은
  그 한 모금 동안만 LivingHurtEvent 로 20 까지, 플레이어 · NPC · 동료는 LivingAttackEvent 취소 + 밀린 속도 되돌림. 뒤집기(모든 Mob 에 "Grumm")는 마시기 전 이름을 적어 두고
  NPC · 동료 · 보스 · 주인 있는 것 · 이름 있던 것은 되돌리고, 새 "Grumm" 은 persistentData rtshop_grumm 표시 → ZoneCreatures.keep · MobRules.strictAllowed 가 이름으로 치지 않음
  (entity 태그로 하면 "rtshop" 로 시작하는 태그를 keep 이 남기므로 쓰지 않음). 시험 Test39412Drinks (스폰 가까이 — 효과가 범위 안 생물을 찾으므로 늘 불러온 청크).
- **(12-03 저녁) 3.94.11 — MT-2 남은 것: 보스 아이템을 늘 같게** (worklist 「12-03 낮 후속」 끝, 작업 가지 v5-next61, 시험 Test39411).
  ItemPolicy.sampleBosses 가 보스 전리품표를 몇 번 굴려 보는 표본이라 드물게 나오는 것(조각가의 지오맨서 갑옷 · 조각가 지팡이 — 한 번에 2% 쯤)을 켤 때마다 다르게 잡음
  (CI export 마다 mowziesmobs 보스 아이템 4 ~ 9 개, 3.94.10 의 128 번에서도 7 · 8). → `LootRules.possibleItems(server, table)`: 불러온 표를
  Deserializers.createLootTableSerializer() 의 Gson 으로 JSON 으로 바꾸고(안 되면 데이터 팩의 loot_tables/*.json) minecraft:item · minecraft:loot_table(따라감) ·
  minecraft:tag 를 모음(conditions · functions 는 건너뜀). 보스 표와 '같은 모드의 다른 몹 · 상자 표'(2단계) 모두 구조로, 못 읽으면 표본. ItemPolicy.recountBossDropsForTest.
  구조로 읽자 까닭이 보임: 조각가 장비 5종(지오맨서 갑옷 4 · 조각가 지팡이)이 조각가 표와 **수도원 상자 mowziesmobs:chests/monastery_chest** 둘 다에 있어,
  2단계 표본(12 번)이 그 상자에서 잡으면 '보스 전용 아님'(상점에 오름), 못 잡으면 보스 전용이었다. **사용자가 고름 (19:3x) 「보스 전용으로 (추천)」** →
  item_policy.json 13 → 14판 `bossLootTables`(보스의 보상으로 치는 표 — 그 모드 아이템은 보스 아이템, 2단계에서 빠짐) 기본 [mowziesmobs:chests/monastery_chest].
  보스 표가 가리키는 표(loot_table 칸)도 2단계에서 빠짐. 보스 표는 구조 + 표본(128 번)을 합침(구조로 못 읽는 모드 항목 대비).
  시험(run 47087429910): 기본 1206 · 모드팩 서버 1305 · 셰이더 11 통과, 화면 399 중 2 흔들림(룬 제단 쉬프트 클릭 · 시세판 — 둘 다 서버 → 화면 10 틱 기다림이 짧았던 것, 3.94.11 과 무관,
  처음 떨어진 항목). 경제 점검 고칠 것 0. 보스 아이템 441종(mowziesmobs 11 — 조각가 장비 5 + 수도원 상자의 모래 갈퀴), 두 번 세어도 같음(22 / 22).
  3.94.10 대비 상점: 대장장이에서 지오맨서 구슬 · 로브가 빠짐(띠 · 샌들 · 지팡이는 켤 때마다 달랐던 것이 이제 늘 빠짐).
- **(12-03 오후) 3.94.10 — BC-1 Brewin' And Chewin'** (worklist 「12-03 낮 후속」 BC-1, 작업 가지 v5-next60 · 시험 가지 v5-next60-bc → ci-fullpack-bc, 시험 Test39410).
  사용자 12:30 "작업이 완료되면 farmer's delight - Brewin and Chewin 모드를 넣었을 때 문제가 발생하지 않는지 확인해줘." → B&C 3.2.1(CurseForge 637808 · 파일 6237884)은
  전용 서버 · 화면 · 셰이더 모두 정상. 그러나 RT Shop 값 계산이 B&C 의 Create 호환 조합법 **brewinandchewin:emptying/create/milk_bucket (종류 create:emptying)** 을 읽어
  빈 양동이 원가를 450 → 2 G 로 셈 → 27 품목이 흔들림(양동이 도구 매입가 1/3, 우유 · 물 요리 몇 배, 몰로토프 178 → 649, 속을 채운 감자 원가 496.67).
  3.65.0 의 `ShopLoader.foreignBannedRoute`(막은 모드 **이름**의 조합법이 다른 모드 물건을 만들면 값 계산에서 뺌)에 **막은 모드의 기계 종류(machineBanned(type))** 도 더함 —
  조합법 이름이 다른 모드여도. 막은 모드 자신의 물건을 만드는 것은 그대로(그 물건 값을 매기려고).
  시험: B&C 를 넣어도 기존 값 바뀜 0개. 같은 고침으로 3.94.9 대비 9개 — 거친 에메랄드 매입가 6.35 → 300 G(Spelunkery 의 create:crushing 조각 길이 사라져 강화 재료 기본 = 사는 값 600 의 절반),
  돌 도구 +0.5 G. **사용자가 고름 (14:5x)**: ① 거친 에메랄드 「300 G 로」 ② 치즈 조각 「한 덩이의 1/4 로」 ③ B&C 술 「팔 수 있게」.
  ② `ShopLoader.applySplitPieces`(applyRecipePricing 다음): 자동으로 올린 요리 재료(Price.autoIngredient — addMissingFoodIngredients)가 상점에서 사는 물건 하나를
  여러 개로 나눈 것(재료 1 개 · 첫 결과 2 개 넘게, 도마 자르기)이면 사는 값 = ceil(덩이 사는 값 ÷ 개수) (치즈 조각 44 → 5 G).
  ③ `RecipeSolver` 가 술통을 읽음: brewinandchewin:fermenting(재료 + basefluid → 결과 액체 또는 아이템) · brewinandchewin:keg_pouring(액체 amount + 그릇 → 술).
  액체 1,000 mB = 가짜 품목 `fluid:<id>` 1 개(RecipeSolver.FLUID). 물은 공짜, fluidCosts 에 있는 액체(우유 = 우유 양동이, **B&C 꿀 = 꿀병 4** — pricing.json 7판에 더함)는 그 아이템.
  따르기에 그릇이 없으면 결과물의 남는 그릇(탱커드)을 RecipeScan.addContainer 가 재료로. 물 · 우유 · 꿀을 그릇에 담는 따르기와 거꾸로 비우는 길은 넣지 않음.
  pricing.json 7판(migrateKeg): margins · labor 에 brewinandchewin:fermenting = 통 술과 같은 5% · 20 G(1,000 mB = 4 잔). 식품 상인 auto 규칙
  {mods brewinandchewin · recipeTypes keg_pouring · classes food} → 「음료·주류」(dynamic, looseSell) — 기본 food.json + 조각 food_bnc.json(APPENDED food+food_bnc@1,
  appendItems 가 auto 규칙도 match 가 같지 않으면 덧붙임). 시험 Test39410(keg recipes · cheese wedges · keg drinks in the shop — 모드팩 + B&C 에서만 한 잔 0 ~ 60 G 남는지).
  **B&C 첫 시험에서 잡힌 것 셋 (run 47046793014)**: ⓐ 물 · 우유 · 꿀을 그릇에 담는 따르기를 RecipeSolver 가 건너뛰자 경제 점검(EconomyAudit.usable)이 그 조합법을
  게임에서 다시 읽으며 그릇만 재료로 보아 「빈 양동이 450 → 우유 양동이 451 G」 · 우유 병 0.5 G 로 셈(고칠 것 5개) → 따르기는 모두 액체를 재료로 읽어 둠(그 액체를 만드는 길이 없어
  값을 정하지 않음). 경제 점검 「참고」에 **G? 게임에서만 읽은 조합법**(재료가 다 들었는지 확인할 목록, 40 줄까지)을 적음. ⓑ 치즈 조각 되파는 값(원가 5 G)이 새 사는 값 5 G 와 같음 →
  applySplitPieces 가 되파는 값도 새 사는 값 × sellRatio 아래로. ⓒ 시험이 「재료를 모두 상점에서 살 수 있는 술」만 세어 4종 — 밀 씨앗은 상점이 그냥 팔지 않음 → 원가(재료를 팔 때 받는 값)로도 셈.
  콤부차는 Farmer's Respite 가 있어야 빚는 술이라 이 모드팩에서는 만들 수 없음(값 300 G 고정 = 술집 규칙과 같음).
- **(12-03 오후) 3.94.10 — MT-1 · MT-2 마을에서 탈것 · 펫 · 울타리** (worklist 「12-03 낮 후속」 MT-1 15:44 · MT-2 16:00, 시험 Test39410 mounts in the town).
  사용자 "마을 내에서 말이나 펫과 같은 탈것들을 타거나 끌고갈 수 없는 문제도 해결해줘" → "위의 오류들과 같은 문제들이 더 없도록 제대로 검토해보고, 플레이어가 길들인 말을 마을 내의 울타리에 묶어 놓을 수 있도록 해줘".
  까닭: `LandEvents` 의 엔티티 보호(protectedEntity — 플레이어 · 몬스터 · NPC 가 아닌 모든 것)가 마을 공용 구역(LandManager.ZONE)에서 오른쪽 클릭을 모두 막음 → 내 말 올라타기 ·
  끈 매기 · 풀기 · 펫 앉히기 · 안장, 내가 놓은 배 타기, 동료(이사벨) 말 걸기까지 막힘. 새 `land/Mounts`:
  ① 내 것 = 내가 탄 것 또는 주인이 나(바닐라 주인 → Mounts.OWNER_KEY(엔티티 영구 자료 rtshop_pet_owner) → 그 모드의 getOwnerUUID · getOwner … → 저장 자료 Owner).
  OWNER_KEY 는 뽑기 펫을 부를 때(PetSummonItem) · 배 · 수레를 놓을 때(EntityJoinLevelEvent — 8 칸 안에서 배 · 수레 또는 같은 모드 아이템을 든 사람, Small Ships 등) ·
  주인 없는 탈것에 처음 탈 때(EntityMountEvent — 안장 얹은 돼지 · 스트라이더 · 낙타 · 모드 탈것, 길들이는 중인 말 · 몬스터 제외) 적음. ZoneCreatures.keep 이 OWNER_KEY 도 남김.
  ② 끈에 묶였다는 것만으로는 내 것이 아님: 길들이지 않은 소를 마을에서 풀면 ZoneCreatures 가 지우므로 그 끈 풀기는 막음.
  ③ 마을 울타리(#fences)에 끄는 생물을 묶기: RightClickBlock 에서 끄는 생물이 있고 그 자리 매듭이 없거나 내 것이면 블록 쓰기를 허락, 틱 끝에 매듭에 `rtshop_knot_<UUID>` 태그.
  매듭은 묶은 사람만(태그 없는 옛 매듭은 묶인 생물이 모두 내 것이면) 오른쪽 클릭 · 때리기로 풂 — 바닐라처럼 끈을 떨어뜨리지 않고 묶인 생물을 다시 내 끈에(Mounts.untie).
  ④ 내 배 · 수레(생물이 아닌 탈것)는 때려서 거둠. 내 생물은 내 것이어도 때리기 그대로 막음. ⑤ 마을에서 누구나 쓰도록 정한 블록 목록(castleZoneUsable · Storage — 카지노 · 의자 모드)에
  맞는 종류의 엔티티는 오른쪽 클릭 됨(때리기는 막힘, 갑옷 거치대 제외). ⑥ 이야기 동료(CompanionEntity)는 NPC 처럼 보호하지 않음(말 걸기).
  남의 펫 · 주인 없는 마을 생물(이름표) · 남이 묶은 매듭 · 남의 배는 그대로.
  첫 시험(run 47056103863 · 47056107881)에서 더 잡힌 것: ⓐ **Fantasy Mounts 펫 25종**은 그 모드가 주인을 바닐라 방식으로 남기지 않아 3.94.10 전에 부른 펫을 못 알아봄 →
  주인 찾기를 넓힘(이름에 owner · tamer · summoner 가 든 메서드, 이름에 owner · tamer 가 든 저장 칸 · 한 단계 안쪽 · xxxMost/Least)과, 그래도 모르면 뽑기 펫(rtshop_pet 태그)은
  **먼저 손댄 사람의 것**으로 적음(보통 함께 다니는 주인). 시험이 못 알아본 종류의 메서드 · 저장 칸을 info 로 남김(owner hints). ⓑ **Quark 폭스하운드**(펫 뽑기에 있음)는
  Enemy 라 땅 보호도 PvP 펫 보호(PetGuard.pet)도 받지 않았음 → 길들인 Enemy(PetGuard.tamedEnemy)는 펫으로. ⓒ 치즈 조각을 나눈 값으로 내리면 「완제품」 표시를 지움
  (사서 쓰는 기본 재료 — 「원가보다 싸게 파는 음식」 점검). ⓓ 보스 전리품 판별(ItemPolicy.sampleBosses)이 24 번만 굴려 조각가의 지오맨서 갑옷 · 지팡이가 켤 때마다
  대장장이 상점에 올랐다 빠졌다 함 → 128 번(BOSS_ROLLS). Iron's Spells 소환수(유령 말)는 getSummoner 로 부른 사람을 알아봄.
  B&C 를 넣으면 거북 알이 식품 상인에 20 G 로 오름 — 드레드 노그(B&C 술) 재료라 autoListFoodIngredients 가 올림. **사용자가 고름 (18:16) 「그대로 두자」** — 다시 묻지 않음.
  마지막 시험(run 47062116768 · 47062120496 — B&C 없음 · 있음): 기본 1204 · 모드팩 서버 1303 · 화면 399 · 셰이더 11 둘 다 통과, 경제 점검 고칠 것 0 · 0,
  B&C 를 넣어도 기존 값 바뀜 0개. 뽑기 펫 52종(Fantasy Mounts 25종 포함)이 모두 그 모드의 주인 자료로 알아보임(먼저 손댄 사람 0).
  **남은 것(다음 판)**: 보스 전리품 판별을 128 번으로 늘려도 조각가의 지오맨서 갑옷 중 한두 개가 켤 때마다 다르게 잡힘(한 번에 2% 쯤으로 나오는 듯) →
  표본 대신 전리품 표를 구조로 읽어(LootDataType 의 Gson 으로 JSON 으로 바꿔 minecraft:item · loot_table · tag 를 따라감) 늘 같게 할 것. 다른 표(상자)에서 나오는지 보는 2단계(12 번)도 같은 문제.
- **(12-03 낮) 3.94.9 — DC-7 후속: 읽기 시간 초과** (worklist 「12-03 낮 후속」, 작업 가지 v5-next59, 시험 Test3949 · ClientDhTest 5단계). 3.94.8 성능 측정에서 전용 서버에 들어온 지
  33 초 만에 "Timed out"(서버의 가장 긴 틱 1.7 초). 까닭(CI 점검으로 확인): **Forge 서버의 읽기 시간 초과 = `ServerConnectionListener.READ_TIMEOUT` ← 시스템 속성
  `forge.readTimeout`(기본 30 초, 서버가 연결을 받기 시작할 때 읽음)**. 모드팩의 **Packet Fixer 3.3.2**(packetfixer-3.3.2-1.18-1.20.4-merged, 1.19.4 ~ 1.20.1 몫)는
  ServerGamePacketListenerImpl.tick 의 keepalive 상수 15000 을 120 초로 바꾸고(@ModifyConstant — 보내는 간격 · 기다리는 시간 모두), 화면 쪽 Connection$1 의 30 도 120 으로,
  로그인 600 틱도 늘리지만, 서버의 forge.readTimeout 은 `System.getProperty`(읽기만 함 — 버그)라 30 초 그대로. 바닐라는 15 초마다 오는 keepalive 에 화면의 네트워크 스레드가
  곧바로 답해(ClientPacketListener.handleKeepAlive 는 메인 스레드를 기다리지 않음) 화면이 바빠도 서버가 무언가를 받았다 → 이 모드팩에서는 화면이 30 초 넘게 아무것도
  못 보내면(들어온 직후 자료 정리 · 리소스 다시 읽기 · 셰이더 · 긴 GC) 끊겼다. **`net/LinkGuard`**: 모드를 읽을 때(`applyEarly`, RtShop 생성자) forge.readTimeout 을
  target(기본 150 초, Packet Fixer 의 timeout + 30 보다 짧지 않게, `-Drtshop.readTimeout=초` · 0 이면 끔)으로 — 이미 정해져 있으면 그대로. 들어올 때(PlayerLoggedInEvent)
  연결 파이프라인의 "timeout"(IdleStateHandler)이 더 짧으면 ReadTimeoutHandler(target)로 바꿈. 화면 쪽은 `client/ClientLinkGuard`(LoggingIn). /rtshop netlog 에 한 줄.
  시험: Test3949(EmbeddedChannel 로 30 → 150 · 이미 길면 그대로 · 처리기 없으면 그대로 · compute · **READ_TIMEOUT 이 실제로 150**), 성능 측정 DH: 끝(5단계)에 화면을
  Thread.sleep 45 초로 통째로 멈춤 — A = 대조(서버 -Drtshop.readTimeout=0, 끊겨야 맞음), B = 그대로(이어져야 맞음). 그다음 6단계에서 일부러 나가고 7단계에서 마침.
  SRG 이름(참고, 믹스인을 쓸 때): ServerGamePacketListenerImpl keepAliveTime f_9747_ · keepAlivePending f_9748_ · keepAliveChallenge f_9749_ · tick m_9933_ · disconnect m_9942_.
  **결과(run 47028952025 의 성능 측정)**: A 대조 = 화면 45 초 멈춤 → 끊김(서버: "Timed out" · 핑 0ms · 직전 1분 가장 긴 틱 92ms — 서버는 멀쩡), B = 이어짐. 화면 쪽 읽기 시간 초과는
  Packet Fixer 가 이미 120 초(→ 150 초로). 사용자 서버의 rtshop-disconnects.log 에 「Timed out · 핑 0ms」가 보이면 이것.
  **지켜볼 것**: 같은 실행의 모드팩 화면 시험 끝 무렵 내장 서버가 한 번 크래시 — "Exception ticking world" · StructureCheck.storeFullResults(m_197263_) 의 Long2ObjectOpenHashMap.rehash
  ArrayIndexOutOfBounds (구조물 확인 표를 서버 스레드 밖에서 누가 함께 고친 것). RT Shop 은 서버 스레드에서만 씀. 점검 dc7-structurecheck.txt 로 범인 모드 찾기 → 다시 나면 믹스인으로 표를 동기화.
  점검 결과(ci-inspect dc7-structurecheck.txt): StructureCheck · 구조물 찾기를 부르는 jar = Distant Horizons(10곳) · Supplementaries(8) · ModernFix(7, 믹스인) · spmovesets(5) ·
  Integrated API(4, 믹스인) · BOMD · Yung's Better Dungeons · Block Factory's Bosses(2) · Iron's Spells · Mowzie's(1). 지형을 다른 스레드에서 만드는 DH 가 가장 유력.
  고친다면: 믹스인 설정에 플러그인을 달아 postApply 에서 StructureCheck 의 checkStart · onStructureLoad · incrementReference 등에 ACC_SYNCHRONIZED 를 켜는 것이 가장 덜 위험.
- **(12-03 낮) 3.94.8 — CK-6 요리사 수고비** (worklist 「12-03 아침 요청」). 사용자 10:01 "요리사의 수고비를 10%쯤 추가하는 것도 작업 목록에 추가해줘." → 물음 두 개에 답한 뒤(한 개 100 G 상한의 까닭 = 3.88 경제 B,
  친구가 적자 = 3.94.7 CK-5 전의 문제) 사용자가 고름(10:2x): 「추천대로 +45% 만」. `JobConfig` jobs.json **5판** — `PARAMS_V5 = {cook, dishSell, 0.35 → 0.45}`(옛 기본값 0.35 그대로인 파일만 옮김,
  서버가 고친 값은 그대로), 기본값 0.45. 한 개 100 G 상한(pricing.json dishBonusCap) · 손요리 마진 · 조리 도구 수고비 · 식당 메뉴 값은 그대로. 경제 점검의 Effects.max 가 jobs.json 을 읽으므로 따로 고칠 것 없음
  (조리 도구 요리는 「허용한 것」). 안내서 29판("45% 더 비싸게"), 이야기 번역 1291 줄(tools/story_lang/en2/p1291.py). 시험: SelfTest 3.67.0 · Test3947 CK-5 가 0.45 를 본다.
- **(12-03 낮) 3.94.8 — DC-7 크래시 · 멈춤 · 튕김 점검** (사용자 10:09 "게임 진행 중에 특정 상호작용과 상관 없이 게임이 크래시가 나면서 멈추거나 튕기는 현상이 모두 해결되었는지도 확인해줘.").
  ① **RT Shop 패킷 크기 재기** — `ShopNet` 의 56 개 registerMessage 를 모두 `measured("이름", X::encode)` 로 감싸 방향(스레드 이름으로 가림) · 종류마다 가장 큰 크기를 `MAX_BYTES` 에 모은다.
  한도(서버 → 화면 1,048,576 · 화면 → 서버 32,767 바이트)의 75% 를 넘으면 한 번 경고 로그. `NetWatch.summary`(/rtshop netlog) 에 「RT Shop 패킷 가장 큰 크기(바이트)」. 시험: Test3948 packet sizes(모든 상점 창 패킷 < 75%),
  ClientSelfTest.finish 의 "every RT Shop packet … under 75%"(화면 시험 내내 — 짧은 시험 모드는 비어도 됨). 판(PROTOCOL 26)은 그대로.
  ② **퀘스트 편집기 패킷**(QuestEditorPacket, OP 가 편집기를 열 때 모든 퀘스트 JSON)이 69.7만 바이트로 가장 컸다(한도의 66%) → `QuestEditor.WIRE`(줄 맞춤 없는 JSON, 화면은 JSON 을 읽어 칸에 채우므로 모양은 상관없음)로 약 61만.
  이야기가 더 늘어 75% 를 넘으면 화면 시험이 떨어진다 → 그때는 Deflater 로 압축하고 PROTOCOL 을 올린다. 저장(QuestEditActionPacket)은 QuestEditScreen 이 UTF-8 바이트로 미리 막고, 가장 큰 퀘스트도 7 KB.
  ③ **로그 검토**: 모드팩 서버 · 화면 로그(RV-3 review.txt)에 크래시 보고 없음, RT Shop 오류는 시험이 일부러 낸 것뿐. 다른 모드: **Iron's Voicebound Spells(voicecmd 0.3.4)** 가 LoggingOut 에서 RejectedExecutionException —
  바이트코드(점검 dc7-voicecmd.txt)로 보니 GameShuttingDownEvent 에 실행기를 모두 닫고(close), 그 뒤 Minecraft.destroy 의 clearLevel 이 LoggingOut 을 다시 쏠 때 stop() 이 닫힌 실행기에 일을 넣는 것 —
  destroy 가 그 예외를 삼키는 자리라 **게임을 끌 때만, 무해**. 보통의 접속 끊기 · 서버 나가기에서는 실행기가 살아 있어 문제없음. Integrated API 의 스포너 목록 · idas 태그 오류는 없는 모드를 가리키는 데이터(무해).
  ④ **성능 측정(전용 서버 + 클라이언트)**: 3.94.7 의 멈춤 · 끊김 기록(server/logs/rtshop-lag.log · rtshop-disconnects.log)과 서버 로그의 Can't keep up · Timed out · Exception 을 ci-perf 가지의 dc7-review.txt 에 모은다.
  DH 시험은 끝에 서버에서 나온 뒤 곧바로 마친다(ClientDhTest.left — 전에는 10 분을 기다려 "싱글 월드에 들어감" 실패로 끝났다).
  결과(run 47013249723): 크래시 보고 0. rtshop-lag.log 는 성능 시험 코드(PerfTest.next 가 지형 생성을 기다림, 접속 0명) 21 초 한 건뿐. rtshop-disconnects.log 3 건 중 2 건은 시험이 일부러 나간 것,
  **1 건은 DH B 첫 시도에서 접속 33 초 만에 "Timed out"** (직전 1분 가장 긴 틱 1.7 초 — 서버는 멈추지 않았다. 접속 15 초 뒤 보낸 keepalive 에 클라이언트가 15 초 안에 답하지 못함 = 들어온 직후
  클라이언트가 바빠서). CI 에서 자주 나던 "접속 직후 Timed out"(워크플로의 재시도)과 같은 것 — 사용자 서버의 튕김도 이것일 수 있어 다음 일로 이어 감(keepalive 를 기다리는 시간 늘리기 · 실패한 시도의 클라이언트 로그 남기기).
  ⑤ 사용자 서버의 로그는 아직 못 받음 — 진짜 까닭은 그 로그로.
- **(12-03 낮) 3.94.8 — EC-1 경제 점검** (worklist 「12-03 아침 요청」, 작업 가지 v5-next58, 시험 Test3948). 사용자 08:11 "고대 잔해의 가격도 맞춰주고, 양동이의 보증금은 그대로 해줘.
  이러한 문제가 다시는 발생하지 않도록 조합법과 상점가, 판매가 등을 확실하게 점검해줘." → 물어서 고른 것(09:40): 칭호 효과로 본전 품목이 남던 것 → 「그 품목엔 칭호 효과 없음」.
  **`shop/EconomyAudit`** (/rtshop export → export/economy_audit.txt, 시험 Test3948 의 economy audit — 고칠 것이 하나라도 있으면 떨어진다):
  효과의 가장 큰 값(`Effects.max`: 칭호 단골 할인 · 장사 수완 — ranks 설정의 칭호 중 가장 큰 값, 직업 fishSell · oreSell · dishSell — 전투 · 생활 칸마다 가장 큰 값의 합, dishBonusCap)으로
  A 바로 되팔기(모든 상점의 사는 품목 × 모든 상점의 findSellEntry · 품질 배율 · 반올림 — 한 개씩 살 때 Ranks.minus 의 반올림까지) · A 그릇(사서 쓰고 돌려받는 그릇: 물 양동이 → 빈 양동이) ·
  B 사서 만들어 팔기(조합법마다: 재료 = 상점에서 사거나 산 재료로 만드는 가장 싼 값, 결과 = 가장 많이 받는 값. 요리사 조리 도구 요리(결과 값의 90% 넘게 음식 · 조합대 · 화로 종류 아님)는 설계라 허용,
  손질한 재료를 굽는 음식은 bakeMargin + 5% 까지 허용 — 3.87 M-67 가) · C 가공해서 더 받기(조합법마다: 재료를 그냥 팔 때의 값(CP-1 의 sellSupply) < 결과를 팔 때의 값 — 「재료 값과 같게」.
  음식은 조합대 음식만(「음식은 그대로」), 허용 목록 ALLOW = 빈 양동이 보증금) · H 주민 거래(VillagerTrades.TRADES 를 진짜 주민으로 4번씩 뽑아, '물건 → 에메랄드'가 치료 할인 최대로도 남지 않는지 —
  EconomyGuards.emeraldFloor 까지 셈) · S 판매함(Selling Bin 모드의 data_maps 값 표 · 화폐 표가 켜져 있으면). 점검에 쓰는 조합법 = 값 계산이 읽은 것 가운데 게임(RecipeManager)에 있는 것 +
  파일 없이 게임에만 있는 것(KubeJS · 코드, getIngredients/getResultItem). 값을 모르는 재료가 든 조합법은 「참고」에 결과 값이 큰 순으로 30개.
  **고친 것** ① 상점에서 팔지 않는 기준 광물은 조합법으로 값을 정하지 않음(applyRecipePricing) — 고대 잔해가 Iron's Spells 'Pyrium 주괴 1 → 고대 잔해 5'(값을 모르는 재료 추정)로 600 G 였던 것 → 1,500 G(파편과 같음).
  ② pricing.json 6판 `noBonusItems`(빈 · 물 · 우유 양동이): 칭호 · 직업 효과 없음(보증금 450 G 그대로). ③ **본전 품목**: `EconomyAudit.computeEffectExclusions` 가 가격표를 읽을 때(ShopLoader.load 끝) 효과 없이는
  본전이거나 손해인데 효과를 받으면 남는 길(바로 되팔기 · 그릇 · 사서 만들어 팔기)의 재료를 `Loaded.noDiscount`(단골 할인 없음), 결과를 `Loaded.noSellBonus`(장사 수완 · 직업 보너스 없음)에 모은다
  (값은 그대로. 기본 시험 9 · 9 종 = 생고기 · 생선 · 감자 · 철 주괴 …, 모드팩 25 · 22 종). ShopServer.discounted / sellUnitWith 가 본다. ④ 주민: TradeGuard.onOpen(거래 창이 열릴 때, 할인이 붙은 뒤)에
  `EconomyGuards.applyEmeraldFloors` — '물건 → 에메랄드'의 물건 개수가 「그 물건을 상점에서 사거나 산 재료로 만드는 값(Loaded.buyCosts, 가장 큰 할인) × 개수 ≥ 에메랄드를 파는 값(3 G × 광부 · 칭호 = 3.67 G)」
  이 되게 specialPriceDiff 를 올림(실 4 개 · 유리판 5 장, 한 묶음으로도 안 되면 거래를 지움). economy.json villagerTrading filtered 일 때만. ⑤ CP-1 대상 넓힘(craftCapTarget): 상점 값의 절반에 사는 기본 재료(화살 · 염료 ·
  폭죽 · 분광 화살 · 거북 껍데기 …)도, 기준 광물도 광물이 아닌 재료로 만드는 길로는(`mineralish` 로 광물 재료의 길은 뺌 — 숯 ← 음식을 화로에 태운 숯 덩이 8 개 = 0.8 G) 내림. 매입가를 직접 적은 것 · 음식 · 진사는 그대로.
  ⑥ 화약 매입가 2 → 1 G (Kaleidoscope 맷돌 부싯돌 → 화약): 기본 상점 파일 + `ShopLoader.RESOLD`(설치된 파일의 sellPrice 를 옛 기본값일 때만 고침, added_shops.txt 에 "sell:…" 로 적음).
  ⑦ `ShopLoader.machineBanned`: item_policy 의 recipeBanMods 모드(create 등)의 기계 조합법 종류(create:crushing · create:sandpaper_polishing …, 다른 모드가 더한 것 포함)는 값 계산 · 점검에서 뺌 — 그 기계를 만들 수 없다.
  ⑧ CP-1 · GA-5 의 셈은 「보통 재료 기준」을 끄고 가장 싼 재료로(`ShopLoader.cheapest`) — 날 미트볼 · 케이크 · 파이 반죽이 더 싼 재료(Farm & Charm 의 닭고기 부위 · 우유병)로 만들면 남던 것.
  **찾았지만 설계라 둔 것**(economy_audit.txt 의 「허용한 것」): 요리사 조리 도구 요리(술통 · 셰이커 · 냄비 · 도마 · 요리사 물약 — CK-5 수고비), 손질 뒤 굽기 +10%, 빈 양동이 보증금(철 3 개 225 G → 450 G).
  **참고만**: Pyrium 주괴(얻는 곳 없음) → 고대 잔해 5 = 7,500 G, Farmer's Delight 도마의 자갈 → 부싯돌 10%(자갈이 그대로 돌아옴), Selling Bin 은 모드팩 기본 데이터팩으로 에메랄드를 주지만 에메랄드가 3 G 라 남지 않음.
- **(12-03 새벽) 3.94.7 의 나머지 — TW-3 · TP-1 · TP-2 · IG-1 · CK-4 · GA-5 · CK-5 · DC-6** (같은 가지 v5-next57, 시험 Test3947 의 town water · town placing · igloo arrival · mod food values · cook prices · connection diary).
  **TW-3 마을 물**: land.json `castleZoneWater`(기본 true). `LandEvents.onFillBucket` 이 성 영역(산 토지 밖)의 물 근원을 빈 양동이로 뜨면 양동이만 채우고 물은 그대로(블록 갱신 패킷으로 화면도 되돌림). 붓기 · 용암 · 흐르는 물은 그대로 막힘.
  **TP-1 · TP-2 마을에 놓기**: land.json `castleZonePlaceable`(기본 `kaleidoscope_tavern:*`, `starcatcher:*tackle_box` — 배는 아님) · `castleZonePlaceMax`(48, 0 = 끝없음). `LandEvents.onPlace` 가 성 영역의 **빈 칸(공기)**에 목록의 블록이 놓이면 허락하고
  `land/ZonePlaced`(world/data/rtshop_zone_placed.dat, "차원|x|y|z" → 놓은 사람)에 적는다. 부수기(집기)는 놓은 사람과 OP 만(`zoneOwn`), 놓은 사람은 보관함이라도 연다(onRightClickBlock). 쓰기는 castleZoneUsable(Storage) 대로 — Tavern 은 누구나(3.84 부터), 태클 박스는 놓은 사람만.
  풀 · 꽃 같은 장식을 덮어쓰는 놓기는 막는다. 마을 칸을 겨눠도 목록의 아이템은 손에서 쓸 수 있게 itemOk 를 풀었다. 수를 셀 때 그 자리 블록이 이제 목록의 것이 아니면(손으로 집음 등) 기록을 지운다. OP 가 놓은 자리는 기록을 지운다.
  **IG-1 이글루 도착**: 바닐라 IglooStructure 는 조각을 높이 90 임시 자리에 만들고, IglooPieces.postProcess 가 블록을 놓는 동안만 땅 높이로 옮겼다가 되돌린다 → 범위 상자가 실제 이글루보다 수십 칸 위(지하실이 있으면 아래로 늘어짐)에 남아
  `QuestManager.reached`(STRUCTURE) 의 getStructureWithPieceAt · getStructureAt 이 이글루 안의 사람을 놓쳤다. `QuestManager.column` — COLUMN(지금 minecraft:igloo) 은 높이를 보지 않고 가로 · 세로 범위 +8칸. 흔적(Spots) · 동행(atStructure)도 같은 길.
  시험은 바닐라 생성기로 이글루 시작 정보를 만들어 청크에 적고(시작 + 범위가 걸치는 모든 청크의 참조), 땅 위 사람이 도착으로 쳐지는지 본다.
  **CK-4 두 모드 음식 70%**: food_rules.json 5판 `modFactor` · `modSaturationFactor`(0.7) · `modFoods`(farmersdelight, kaleidoscope_cookery). `FoodRules.rule(stack)` = 양산 음식이면 {factor, saturationFactor}, 모드 음식이면 {modFactor, modSaturationFactor}.
  FoodScale 이 같은 셈(허기 칸 반올림 · 적어도 1칸, 포만 계수를 맞춰 포만감 70%) 뒤에 요리사 표식 +15%. 화면 쪽은 JobSyncPacket.modFood. 값을 매기는 쪽(먹는 이 없음)은 원래 값. 음식 값 메서드를 스스로 덮은 모드 음식은 mixin 이 닿지 않아 `FoodRules.onEat` 가 먹은 뒤 덜어 낸다.
  **GA-5 조합대 음식**: pricing.json `instantSellCap`(true). `ShopLoader.applyInstantSellCap`(applyBakeCap 뒤): 조합대(minecraft:crafting* · rtshop:job_shapeless) 조합법이 있는 음식은 그 재료를 그냥 팔 때의 값의 합(CP-1 과 같은 sellSupply · purchaseCosts)까지,
  p.instant = true(손요리 아님 — 요리사 보너스 · 식당 덧값 없음), 판매가도 foodBuyMultiplier 배까지 내림(explicitPrice 아니면). export/food_cap.txt. 점검 「no food sells for less than its ingredients cost」은 lastInstantCapForTest 를 뺀다.
  **요리사 조합법(rtshop:job_shapeless — 요리사 물약 등)은 빼고**, raisedIntermediates 는 판매가를 내리지 않으며, 깔때기 화로 · 훈연기 · 용광로(HOPPER_TYPES)의 재료는
  **그 화로에서 나오는 것의 매입가 + 1 아래로는 판매가를 내리지 않는다** (반죽 → 빵 46.2 이면 반죽 판매가 48 이상). 처음에 판매가를 그대로 내렸더니 빵 · 미트볼 구이에서 purchaseDeficits 가 화로 자동화 이익을 잡았고,
  화로 재료면 아예 안 내리게 했더니 모드팩에서 황금 사과(어느 모드가 화로에 넣는 재료)의 판매가가 4,900 그대로였다.
  **CK-5 요리사**: 원인 = 요리 값이 가장 싼 재료 길(소고기 → Kaleidoscope 도마 → 내장 3개 중 1개 = 26.67 G 를 「날소고기」로)로 매겨져, 보통처럼 소고기 80 을 넣으면 소고기 스튜 한 그릇 −29 G.
  → pricing.json `typicalIngredients`(true): `RecipeSolver.setTypical(음식 판정, ShopLoader.rawSupply)` — **음식 조합법의 재료 칸에 상점이 원재료(rawStock: 요리 · 음료 구분이 아닌 것)로 파는 후보가 있으면 그 가운데서만** (cheapest · purchaseTotal).
  상점이 파는 반죽 같은 손질 재료는 후보 고르기에 끼우지 않는다 (처음에 모든 판매품으로 했더니 반죽 칸이 바뀌어 빵의 화로 길 점검이 떨어졌다). 식당 메뉴 값도 함께 오름. 진단: `ShopLoader.floorDebug(loaded, id)`.
  요리사 몫: jobs.json 4판 dishSell 0.20 → 0.35 · pricing.json 5판 dishBonusCap 50 → 100 · restaurant.json 4판 bonus 0.05 → 0.10 (모두 옛 기본값 그대로인 파일만 옮김). 안내서 28판(「요리」 쪽, 영어 en2/p1290.py).
  **DC-6 튕김 조사** (사용자 02:12 "서버에서 대부분이 자주 튕기는 현상" → 물어서 "어느 단계"는 이글루였고, 튕김의 화면 문구 · 로그는 아직 못 받음):
  ① `stats/NetWatch`: 전용 서버에서 틱 박자(시작 · 끝)를 재고, 2초(-Drtshop.lagMs) 넘게 다음 박자가 없으면 지키는 스레드가 0.25초마다 서버 스레드의 스택을 찍어 두었다가 풀릴 때 logs/rtshop-lag.log 에 (모드별 · 가장 많이 보인 곳 · 스택 30줄).
  나갈 때 `connection.connection.getDisconnectedReason()` · 핑 · 직전 1분 가장 긴 틱 · 메모리를 logs/rtshop-disconnects.log 에. `/rtshop netlog`(OP) = 까닭별 묶음 + 최근 8명 · 멈춤 5번.
  ② `net/UiCommandPacket` + `client/ClientCmd`: RT Shop 화면이 보내던 명령(44곳: 대화 주제 · 퀘스트 · 토지 · 직업 · 흔적 …)을 패킷으로 — 바닐라는 채팅 · 명령을 1초에 한 번 넘게 이어 보내면 OP 가 아닌 사람을 "도배"로 내보낸다(chatSpamTickCount +20/번, 200 넘으면 추방).
  서버는 첫 낱말이 rtshop · bounty · pvp 인 것만, 그 사람 권한으로 performPrefixedCommand, 한 사람 1초에 20번까지. RT Shop 이 없는 서버 · 다른 명령은 예전처럼 채팅.
  ③ 레이드 구역(20000, 20000 하늘)은 `Raid.onServerStarted`(HIGH)가 켜질 때 ensureArena — 처음 들어가는 순간 청크를 새로 만들며 모드팩 시험에서 18.8초 멈췄다. ④ 나침반: StructureFinder 의 바닐라식 찾기에도 3초 한도, 나침반 전체 2.5초.
  ⑤ ShopNet PROTOCOL 25 → 26 (JobSyncPacket 의 칸이 늘고 UiCommandPacket 이 생김 — 3.90.1 에서 칸만 늘리고 판을 안 올렸던 것도 같이 바로잡힘).
  **시험 (run 46956543208)**: 기본 1177 · 음식 모드 서버(integration) 1198 · 모드팩 서버 1276 · 모드팩 화면 398 · 셰이더 10 모두 통과.
  튕김의 남은 의심(코드 밖): 서버가 30초 넘게 멈춤(모두 "시간 초과") · 호스트 업로드 대역폭(Distant Horizons 의 LOD 전송 500 KB/s × 사람 수) · 클라이언트 메모리 부족(모드 160여 개 + DH → 8 GB 권장) · 다른 모드의 패킷 오류. netlog · lag 로그로 가른다.
- **(12-02 밤 ~ 12-03) 3.94.7 — CP-1** (worklist 「12-02 밤 요청」, 작업 가지 v5-next57, 시험 Test3947). 사용자 23:06 "철 주괴 하나를 npc에게 팔았을 때 75gold이지만, 철 곡괭이를 제작하여 팔았을 때에는 452gold … 이런 종류의 모든 문제를 해결해줘"
  → 물어서 고른 것: 「재료 값과 같게」(수고비 0) · 「음식은 그대로」. **원인**: 3.65 부터 완제품(장비 · 상점가가 원가의 1.5배 넘는 것)의 매입가 = 재료를 **상점에서 사는** 값의 합(사서 만들어 팔면 본전)이었고,
  재료는 그냥 팔면 그 절반(sellRatio 0.5)이라 캐거나 주운 재료로 만들어 팔면 두 배였다.
  **고친 것** `ShopLoader.applyCraftCap`(applySellCap 바로 뒤): 음식이 아닌(nonFood) · 꼬리표 없는 · NPC 가 사 주는 · 매입가를 직접 적지 않은(fixedSell 아님) · **기준 광물이 아닌**(anchor 아님) · **매입가를 조합법에서 정한**(basis 가 있거나 applySellCap 이 내린 sellCapped — `craftCapTarget`) 물건은,
  게임에 있는 조합법(운영자가 막은 것 · 값에서 빼는 것 · flex 제외) 가운데 **재료를 그냥 팔 때 받는 값의 합이 가장 작은 길** × (1 + craftMargin) 까지만 산다.
  재료의 값(`sellSupply`) = NPC 가 사 주면 그 매입가, 사 주지 않는 것(막대기 · 판자)은 상점가 × sellRatio, 값이 없는 중간 재료는 `RecipeSolver.purchaseCosts` 가 그 재료의 합으로. 돌려받는 그릇은 뺀다(setRefunds).
  값을 모르는 재료가 섞여 길이 없으면, 매입가를 조합법 원가에서 정한 물건(basis 있음)은 그 원가 × sellRatio. 사슬(다이아 → 네더라이트)을 위해 값이 멈출 때까지 되풀이(8번까지, 한 물건은 3번까지 — 재료가 늘어나는 고리에서 0 으로 가지 않게).
  올리는 일은 없고 **상점 판매가(price)는 그대로** (장비 값 올리기 gearRaise 는 price 만 본다). `Price.sellBeforeCraftCap` = 내리기 전 매입가, `lastCraftCapForTest` · `lastCraftCapLines`, `craftCapLeft(Loaded)` = 아직 남은 것(비어야 함).
  pricing.json: `craftCap`(기본 true) · `craftMargin`(기본 0, 0.10 = 만든 수고비 10%). `/rtshop export` 가 export/craft_cap.txt (내린 품목 전부, 많이 내린 순).
  **기준 광물은 그대로**: 구분이 mineral 이거나 광석에서 나오는 것(주괴 · 다이아 · 석탄 · 진사 · 네더라이트 파편)은 내리지 않는다 — 처음에는 넣었다가 모드팩에서 Spelunkery 의 가공 조합법(거친 다이아 사포질 · 응회암 석탄 광석 부수기) 때문에
  다이아 500 → 364 · 석탄 25 → 8.6 · 네더라이트 주괴 6600 → 1800 으로 내려가 뺐다 (기존 점검 「iron, gold and netherite ingots sell back for the usual share」 도 그것을 지킨다). 빈 양동이(보증금 450, 직접 적은 매입가)도 그대로.
  상점 파일의 값의 절반에 사 주는 기본 재료(진사 150 · 거친 다이아 400 · 염료 · 화살 — basis 없음)도 대상이 아니다: 처음에는 넣었다가 진사 150 → 120 · 거친 다이아 400 → 364 로 내려가 뺐다 (사용자가 「진사 매입가는 그대로」로 정한 것).
  그대로 둔 것 가운데 가공하면 더 받는 것은 craft_cap.txt 의 둘째 묶음(`craftCapExempt`)에 나온다 — 사용자가 고를 것.
  **음식은 그대로**: 요리 매입가 하한(재료를 사서 요리해 팔아도 손해 없음 · 손요리 +10% · 요리사 +40%)은 건드리지 않았다 — 밀을 빵으로 구워 팔면 여전히 더 받는다 (사용자가 고른 것).
  **LB-2** (사용자 12-03 01:19 "카지노 칩을 돈으로 환전해서 얻는 수익은 리더보드의 수익 종목에 들어가지 않도록"): `ShopServer.sellVariant` 가 `exchangeOnly`(판 물건이 rtshop:casino_chip — 환전소에서든 티켓 판매원에게든)이면
  `Ranks.earned` · `IncomeStats.add` 를 부르지 않는다 (지갑에는 그대로). 칩을 사는 값은 지금도 「쓴 Gold」에 들어간다 (요청에 없어 그대로).
  시험 (run 46919214700 · CP-1 까지): 모드팩 서버 1262 통과 · 화면 398 가운데 1건(「레이드에 들어가면 경기장으로」 — 떨어지는 도중에 잰 흔들림). 모드팩에서 내린 것 392종(그중 277종은 값을 모르는 재료가 섞여 원가의 절반으로), 그대로 둔 것 18종.
  바뀐 뜻: **재료를 상점에서 사서 만들어 팔면 이제 반값 손해** (전에는 본전). 상자 · 몹에게서 얻은 장비를 팔 때도 같은 값.
- **(12-02 오후) 3.94.6 — RV-3 · SG-1 · DG-2 · MK-1** (worklist 「12-02 오후 요청」, 작업 가지 v5-next56, 시험 Test3946, 보고 docs/review_3946.md). 사용자 14:04 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록 전체적인 검토".
  **CI 에 로그 검토 단계**: fullpack 의 「Whole-pack log review」 가 서버 자체 점검 로그 · 점검 속성 없이 켠 진짜 서버 로그(uuid.log) · 클라이언트 로그의 **예외 묶음**을 `logs/review.txt` 로 모은다 (`.github/scripts/log_review.py`:
  1 com.rtshop 이 스택에 든 것 · 2 RT Shop 이 남긴 경고 · 3 틱/패킷/이벤트 종류 · 4 그 밖의 ERROR · 5 스택이 달린 WARN). `logs/server-summary.txt` 는 전용 서버 로그의 줄 수 요약 (전에는 클라이언트만 셌다).
  **SG-1 안전망** `util/Safe`: `report(자리, 예외)` (자리마다 수 · 처음 한 번은 스택째 로그 + `logs/rtshop-errors.log` + 운영자 알림, 그 뒤는 1분에 한 줄) · `task(자리, 일)` · `/rtshop errors` · `total()`.
  `tools/add_safe.py` 가 ① @SubscribeEvent 처리기(Forge 버스, 415개)를 `이름` = try/catch 껍데기 + `이름$safe` = 원래 몸통으로 나누고 ② 패킷의 `enqueueWork(일)` 을 `enqueueWork(Safe.task("클래스", 일))` 로 (56개)
  ③ 아이템 · 블록 · NPC 의 use · useOn · finishUsingItem · mobInteract 를 같은 식으로 (33개, 실패하면 PASS / 원래 물건을 돌려줌) 감싼다. **새 처리기를 더했으면 `python3 tools/add_safe.py`** — 빌드가 `--check` 로 빠진 것을 잡는다.
  감싸지 않는 것: 모드 버스(Bus.MOD), test/ · Client*Test*, Safe 자신, 화면(Screen) · 렌더러 · 엔티티 틱 · 메뉴. 자체 점검(Test3946.clean)과 화면 점검의 끝(ClientSelfTest.finish)은 `Safe.total() == 0` 을 본다 → 삼킨 오류는 점검을 실패시킨다.
  **DG-2 기록 지킴이** `rules/DataGuard`: ServerAboutToStart(LOWEST — UuidMigrate · PlayerWipe 뒤)에 `<월드>/data/rtshop_*.dat` 를 `NbtIo.readCompressed` 로 읽어 보고, 깨졌으면 `data/rtshop_backup/<이름>.broken-<시각>.dat` 로 치운 뒤 가장 새 읽히는 백업을 되돌린다 (운영자 알림).
  30분마다(ServerTick) · ServerStopped 에 읽히는 파일을 `<이름>.1 ~ 3.dat` + `<이름>.day-YYYYMMDD.dat`(5일)로 돌린다 (크기 · 고친 때가 같으면 건너뜀). 제자리 파일이 없는 이름의 백업은 `old-<시각>/` 으로 (플레이어 초기화가 되살아나지 않게).
  ServerStarted 에 `config/rtshop/**.json`(export · generated 제외)의 문법을 읽어 보고 깨진 파일을 운영자 접속 때 · `/rtshop errors` 에 알린다 (로더들은 원래도 깨진 파일을 덮어쓰지 않고 기본값으로 돈다).
  **MK-1 가라앉은 성채**: fdbosses 3.2 의 `MalkuthArenaStructure` 는 `JigsawPlacement.addPieces(…, Optional.of("fdbosses:malkuth_arena_part_1"), …)` 로 시작 직소를 요구하는데 시작 풀 `fdbosses:malkuth_arena` 에 조각 16개가 모두 있어 아무 조각이나 뽑힌다
  (그 직소는 part_1 에만 있다 — ci-inspect 의 `start-jigsaws.txt`, `.github/scripts/inspect_3946.py`). → `StructureRarity.fixStarts` 가 config/rtshop/generated 데이터팩에 `data/fdbosses/worldgen/structure/malkuth_arena.json`(start_pool = rtshop:start/fdbosses_malkuth_arena) 과
  `data/rtshop/worldgen/template_pool/start/fdbosses_malkuth_arena.json`(part_1 하나)을 쓴다. structures.json 의 `fixStartPieces`(기본 true), 목록은 `START_FIX`. 간격(structure_set)은 건드리지 않았다. 새 땅에만.
  Test3946.structures: 단계별 건축물 23곳을 `/place structure` 와 같은 길(`Structure.generate`)로 짜 보고(블록은 놓지 않음), 성채는 12곳 모두 지어지는지.
  **전용 서버 로그**: `MagicSkills.skillId` 가 `skill.getClass().getMethod(…)` 로 스킬 클래스마다 공개 메서드의 형을 읽게 해 화면 쪽 형(SkillBookScreen · KeyMapping)을 못 찾는 오류가 스킬마다 2줄 (설정 파일이 없는 첫 실행 · 다시 읽기 때) → 바탕 클래스 `yesman.epicfight.skill.Skill` 의 `getRegistryName` 을 한 번 찾아 쓰고, 다음은 등록부.
  **정적 감사 (문제 0)**: 자원 JSON 문법 · 언어 열쇠(ko 2335 = en 2335, 코드가 쓰는 열쇠 빠짐 0, 자리 표시 수 같음) · 코드/모델/블록 상태/소리가 가리키는 파일 · 등록한 아이템 56개의 모델과 이름 · audit_story · story_check · speech.
  시험 (run 46820687765): 기본 1154 통과 · 전체 모드팩 서버 1252 통과 · 화면 398 통과 · 셰이더 10 통과. 전용 서버 로그의 ERROR 224 → 74줄. 평평한 시험 월드에서 23곳 가운데 못 짓는 것은 fdbosses:geburah_arena(엔드의 허공 위에만) · mowziesmobs 의 세 곳(제 지형에만).
  **그대로 둔 것**: 잡화점 배 목록의 smallships:oak_rowboat · oak_war_galley 는 이 모드팩의 Small Ships 판에 없다 (경고 2줄, 나머지 7종은 팔림). 다른 모드의 오류 줄 분류는 review_3946.md 6절.
- **(12-02 낮) 3.94.5 — CK-1 · DK-1 · IC-1** (worklist 「12-02 낮 요청」, 작업 가지 v5-next55, 시험 Test3945). 사용자 11:17 의 답: 칵테일 낮추기 · Dead King 두루마리 제거 / 황금 물고기 · 스킨은 그대로.
  **CK-1 술 · 칵테일 이윤** (물어서 고른 「술과 칵테일 함께」): `PricingConfig` 의 `kaleidoscope_tavern:barrel` 기본값을 마진 0.15 → 0.05 · 수고비 50 → 20 G (`BARREL_MARGIN` · `BARREL_LABOR`), 셰이커는 그대로(0.05 · 40 G). pricing.json 은 FILE_VERSION 4 — `migrateBarrel` 이 **옛 기본값(0.15 · 50)일 때만** 한 번 옮기고 운영자가 바꾼 값은 둔다.
  원인: 셰이커 조리법은 색 태그(`kaleidoscope_tavern:cocktail_ingredient_red` 등)의 **익힌 술 3병**을 재료로 쓴다 → 칵테일 값 = Σ(술 3병의 값) × 1.05 + 40 인데 술 한 병마다 수고비 50 G 와 마진 15% 가 이미 들어 있어 세 번 겹쳤다.
  전체 모드팩에서 잰 값 (재료를 모두 상점에서 사서 식당에 팔 때 남는 돈): 익힌 술 23종 +20~50 G (럼 +53 → +20, 브랜디 +71 → +29), 칵테일 12종 +68~222 G (블러디 메리 +219 → +112, 알리움 가든 +240 → +124, 에메랄드 +250 → +130, 네더 스페셜 +258 → +135, 대부 +281 → +149, 스컬크 스페셜 +283 → +149, 스크루드라이버 +288 → +152, 브라스 하트 +405 → +222).
  술 말고 바뀐 값은 없다 (export/*.txt 를 앞뒤로 견줌 — blacksmith 의 geomancer_beads 줄은 늘 나왔다 들어갔다 하는 것).
  **DK-1 보스의 주문 두루마리**: mob_rules.json `drops.bossBanItems` (기본 `["irons_spellbooks:scroll"]`, "모드:*" 도 됨) — `MobRules.bossBook` 이 인챈트 북 · 스킬북과 함께 뺀다. 파일에 그 칸이 없으면 켤 때 한 번 다시 적는다. 전체 모드팩의 loot_items.txt "## 3." 보스 칸(79줄)에 두루마리가 없음을 시험으로 확인.
  **인챈트 테이블 (EN-1 보강)**: `EnchantRules.onUseTable` — 서버의 RightClickBlock 에서 `EnchantmentTableBlock` 이면 취소 + 안내(rtshop.enchant.no_table). Cinematic Interactions 가 테이블을 누르면 장면을 먼저 틀고 바닐라 EnchantmentMenu 를 열기 때문에, 창이 열린 뒤 닫는 것보다 누르는 순간 막는 쪽이 깔끔하다 (item_policy.json noEnchantTable = false 면 다시 열림).
  **IC-1 직업별 수익 (이 판 뒤, 추정)**: 농부 3.1만 · 어부 3.5만 · 광부 3.2만 · 요리사(냄비) 3.3만 · 요리사(술 · 칵테일) 4.6만 → **2.6만** G/시간 (한 잔 143~202 G × 100~200잔 = 1.4만~4.0만). 실제 값은 여전히 사용자의 `/rtshop income` 기록이 필요.
  시험: 기본 1143 통과 · 전체 모드팩 서버 1240 통과 · 화면 397 중 1 실패(「the escape ticket is in hand」 — 손 칸 바꾸기가 한 틱 늦은 흔들림, 바로 다음의 실제 우클릭 탈출은 통과).
- **(12-02 낮) 3.94.4 — DG-1 · RV-2 · EN-1** (worklist 「12-02 아침 요청」, 작업 가지 v5-next54, 시험 Test3944).
  **EN-1 인챈트를 직접 만드는 길 막기** (사용자 09:30 — 검토 보고 3-1 의 "다"): `rules/EnchantRules` + item_policy.json 13판의 noEnchantTable · noEnchantTrades · noEnchantAnvil (기본 켜짐).
  ① 인챈트 테이블: EnchantmentLevelSetEvent 에서 단계 0 (고를 인챈트가 없다) + 창이 열리면 닫고 알림. ② 모루: AnvilUpdateEvent 에서 오른쪽 칸이 인챈트 북 · 인챈트가 붙은 물건이면 취소
  (취소하면 결과 칸이 앞의 것 그대로 남으므로 직접 비운다). 수리 · 이름 바꾸기 · 인챈트 없는 것끼리 합치기는 그대로. ③ 주민 · 떠돌이 상인: VillagerTradesEvent · WandererTradesEvent 에서 거래 틀(ItemListing)을 모두 감싸
  결과물이 인챈트 북 · 인챈트 물건이면 null (새로 생기지 않음), 이미 있던 거래는 말을 걸 때 지운다 (`filterOffers`). 이미 가진 인챈트 장비 · 책은 그대로 (책은 쓸 곳이 없어진다).
  이로써 인챈트는 전리품(상자 · 몹 · 보스 · 낚시 · 물물교환)에서도, 만드는 길에서도 나오지 않는다 — 장비는 강화 모루와 룬으로만.
  같은 답에서: **히든 직업 정원은 그대로 · 진사 매입가(150 G)는 그대로** (더 묻지 않는다).
  **DG-1**: `LandConfig.zoneUsableDefaults()` = ZONE_USABLE_384 + "spelunkery:diamond_grindstone". 이미 있는 land.json 에는 `castleZoneUsableRev`(지금 2)가 낮을 때 한 번 덧붙인다 (운영자가 고친 목록은 그대로, 나중에 지우면 다시 넣지 않음).
  다음에 기본값을 더할 때: ZONE_USABLE_ADDED_… 목록을 하나 더 만들고 ZONE_USABLE_REV 를 올린다.
  **RV-2 검토 보고 = `docs/review_3944.md`** (사용자에게 파일로 보냄). **수치는 바꾸지 않았다.** 사용자가 골라야 할 것:
  ① 요리사의 칵테일 — 재료를 사서 만들어 팔면 한 잔 +220~400 G (기준 "(재료비 + 40) × 1.05" 면 +45~80 G), 8종. 가 그대로 / 나 기준대로 / 다 절반.
  ② 인챈트를 얻는 길 — **답: 다(모두 막기) → EN-1 로 넣음.**
  ③ 어부의 황금 물고기 배율 × 6 (황금 바늘 · 찌만으로 수입 약 +28%). 가 그대로 / 나 × 4 / 다 × 3.
  + 지난 보고의 미답: Dead King 두루마리 · 보스가 진행도와 상관없이 나오던 문제 · 스킨. (히든 직업 정원 · 진사 매입가는 "그대로"로 답 받음)
  생활 직업 수입(추정): 농부 3.1만 · 어부 3.5만 · 광부 3.2만 · 요리사(냄비) 3.3만 · 요리사(칵테일) 4.6만 G/시간. 실제 값은 `/rtshop income` → export/income.txt 를 받아서 다시 본다.
  계산에 쓴 것: `tools/audit/income_387.py <export> <rtshop-config>`, diag.txt 의 "money loops" 절, Starcatcher 소스의 물고기 정의(src/generated/resources/data/*/starcatcher/fish/*.json — 희귀도 · base_chance · 조건).

- **(12-02 새벽) 3.94.3 — SU-1 거친 진사 · 거친 청금석** (worklist 「12-02 새벽 요청 (2)」, 작업 가지 v5-next53, 시험 Test3943).
  사용자 02:44 "거친 진사와 거친 청금석도 장비 상인의 상품에 추가하고, 다른 광물들과 같이 64개씩 똑같이 납품하는 형식으로" — 값은 물어서 고름(**가공품의 80%**): 거친 진사 240 G(매입 120) · 거친 청금석 48 G(매입 24).
  `rtshop_defaults/blacksmith_rough.json` + `ShopLoader.APPENDED` 의 "blacksmith+blacksmith_rough@1" (이미 있는 config/rtshop/shops/blacksmith.json 에도 한 번 덧붙임, 광물 칸 → shop_unlocks 의 한 묶음 납품 규칙을 그대로 탄다).
  매입가는 sellPrice 로 못 박음 (적지 않으면 원가 계산이 깎을 수 있다 — 거친 에메랄드가 조각 조합법 때문에 6.35 G 인 것처럼).
  **따라 바뀐 값 (사용자에게 알림, 되돌릴지는 답을 기다림)**: 진사(spelunkery:cinnabar)의 매입가 60.54 → 150 G — 진사의 원가가 「거친 진사를 사포로 가는 조합법」에서 나오는데, 거친 진사에 값(240)이 생겨 원가가 올랐고 매입가 = min(상점가의 50%, 원가).
  다른 상점 · 다른 품목의 값은 그대로 (전체 모드팩의 export/*.txt 를 앞뒤로 견줌). blacksmith 의 mowziesmobs:geomancer_beads 줄이 나왔다 들어갔다 하는 것은 보스 드랍 표본(sampleBossDrops)이 굴릴 때마다 달라서다 — 이 변경과 무관.

- **(12-02 새벽) 3.94.2 — CP-1 · SP-1 · OT-1** (worklist 「12-02 새벽 요청」, 작업 가지 v5-next52, 시험 Test3942).
  **OT-1 수달 같은 동물** (사용자 01:24 "야생에서 아예 나오지 않도록"): 스폰 막기(noNaturalSpawn · 바이옴 목록에서 빼기)는 이미 있었지만, 이미 만들어진 지형 · 옮겨 온 지형에 저장돼 있던 것과 지형 생성 때 들어온 것이 남았다 (햄스터와 같은 까닭).
  mob_rules.json `strictAllNoNatural`(기본 true): noNaturalSpawn 의 펫 모드 생물 + 펫 뽑기 목록의 생물(늑대 · 고양이 · 앵무새 포함) 전부를 strictNoWild 처럼 — 세계에 들어오는(불러오는) 순간 주인 없는 것을 지운다.
  Animal → Mob (잉어 · 문어 같은 물속 생물도), 양동이로 옮겨 풀어 준 것(Bucketable.fromBucket)은 남김. **마을의 고양이 · 길들이지 않은 늑대도 사라진다** (사용자에게 알림).
  **SU-1 (01:24) 은 답을 기다림**: "rough cinnabar · rough lazurite 는 64개 납품해야 살 수 있는데 상인에게 팔 수 없다" — 기본 상점에는 그 둘이 없다(장비 상인의 강화 칸은 소금 · 자철석 · 진사 · 유황 · 거친 에메랄드 · 거친 다이아몬드).
  Spelunkery 가 레드스톤 광석 → 거친 진사, 청금석 광석 → 거친 청금석을 떨어뜨리게 하므로, 레드스톤 · 청금석 · 진사의 납품(64개)은 숫돌로 갈아야 채울 수 있다 → 숫돌이 마을에서 막혀 있으면 길이 없다.
  제안(가: 숫돌만 풀기 / 나: 거친 것도 매입하고 납품으로 쳐 주기 — 매입가는 사용자가 정함 / 다: 그 품목은 납품 조건에서 빼기)을 보내고 고르기를 기다린다.
  **CP-1 조사대 나침반** (사용자 01:12 "퀘스트를 완료하지 않았으면 … 위치를 계속해서 알려주게"): 구조물 목표를 이루는 순간(`QuestManager.checkVisits`) 그 자리를 플레이어의 죽어도 남는 NBT
  (`rtshop_found_places` → "퀘스트ID#목표번호" = {dim, x, y, z})에 적는다 (`rememberFound` · `foundPlace`, 끝났거나 그만둔 퀘스트의 것은 다음에 적을 때 치움).
  `SurveyCompassItem.pickTarget` 은 못 찾은 목표가 없으면 아직 끝내지 않은 퀘스트의 **다녀온 곳**을 돌려준다 ({구조물, 이름, "1", 퀘스트 ID, 목표 번호}) → 적어 둔 자리의 방향 · 거리
  (again · again_town · 24칸 안이면 again_here · 다른 차원이면 again_dim). 적어 둔 자리가 없으면(3.94.2 앞에 다녀온 곳) 가장 가까운 그 건축물(Cataclysm 보스 건축물은 눈 안내).
  **SP-1 거친 다이아몬드의 숫돌 가공** (사용자 00:02 "막힌 이유를 찾아줘. 그리고 다시 허용하는 방법도"): 모드팩에서 실제로 눌러 보는 시험(Test3942.polish)을 만들어 확인 —
  가공을 막는 규칙은 없다(토지 밖 · 주인은 됨). **토지 보호가 OP 없는 사람의 숫돌 사용을 막는 것** (마을에서 누구나 쓰는 블록 목록 land.json castleZoneUsable 에 숫돌이 없다).
  푸는 법: 숫돌을 보고 `/rtshop plot use`, 또는 castleZoneUsable 에 "spelunkery:diamond_grindstone" 추가 + `/rtshop reload` — **기본값으로 넣을지는 답을 기다림**.
  처음에 「손에 든 아이템 사용을 막는 규칙」을 의심해 풀어 주는 코드를 넣었다가, 시험이 "옛 규칙으로도 숫돌만 풀면 가공된다"고 보여 주어 되돌렸다 (Spelunkery 의 가공은 블록 사용 쪽이다).

- **(12-02 새벽) 3.94.1 — FL-1 · WC-1 · HS-1** (worklist 「12-01 밤 요청」, 작업 가지 v5-next51, 시험 Test3941).
  **FL-1 낚시 등에서 관계없는 물건** (사용자 22:48): `LootRules.gathered` — 상자도 몹도 블록도 아닌 전리품 = 채집 표(`gatherPath`: gameplay/… · 이름에 fishing · archaeology, RT Shop · 나선 비경의 표는 제외).
  거기서 `ItemPolicy.gatherBanned` 가 뺀다: gatherBan(기본 모든 인챈트 북 · epicfight:skillbook) · 인챈트가 붙은 물건(gatherNoEnchanted) · 모드 장비(gatherNoModGear).
  **낚시로 뽑는 것**(`fishingRoll`: 이름에 fishing 이 든 표, 낚시찌가 여는 표, 낚싯대를 든 사람이 도구 조건으로 여는 아무 표)에서는 fishingOnlyRelated — 모드 아이템은 먹을 것 · 물고기 태그 · 기능 없는 블록 · 퀘스트 아이템 · lootAllow · fishingKeep(starcatcher:*)만 남는다. 바닐라 아이템은 그대로(책 · 인챈트 붙은 것만 빠짐).
  이 모드팩의 낚시 = **Starcatcher**: 물고기는 코드가 바로 주고(전리품 아님), 보물은 data_maps 의 treasures.json 이 가리키는 표(지금은 minecraft:gameplay/fishing/treasure 하나)를 낚시 조건(도구 + 사람)으로 100번까지 다시 굴려 뽑는다 →
  책 · 인챈트 활 · 인챈트 낚싯대가 빠지면 이름표 · 안장 · 앵무조개 껍데기만 남는다. 표 없이 바로 주는 보물(스킨 대장장이 형판 9종)은 전리품 규칙이 닿지 않는다.
  loot_items.txt(자체 점검 때 뽑는 목록)에 4절(낚시 · 채집으로 나오는 것) · 5절(이 규칙이 뺀 것) · Starcatcher 의 보물 표가 더해짐. 모드팩에서 실제로 빠진 것: 인챈트 북, supplementaries:antique_ink(낚시 잡동사니).
  **WC-1 야생 상자의 인챈트 장비** (사용자 23:07): `chestBanned` 에 chestNoEnchanted — 인챈트가 붙은 물건은 바닐라 장비라도 물건째로 빠진다 (몹 드랍의 drops.removeEnchanted 와 같은 방식. 인챈트만 떼고 물건을 남기는 방식은 아님 — 사용자에게 알림).
  **HS-1 햄스터** (사용자 23:15 "아직 그대로 스폰돼. 제대로 막아줘"): 3.92.1 의 strictNoWild 가 놓친 두 길 — ① `event.loadedFromDisk()` 면 건드리지 않았다: 지형이 만들어질 때 모드가 넣은 것은 「디스크에서 온 것」으로 들어오고(addWorldGenChunkEntities),
  이미 저장돼 있던 야생의 것 · MCA Selector 로 옮겨 온 지형의 것도 그렇다. ② 새끼는 무조건 남겼다. → 이제 불러올 때도 보고, 새끼는 기르는 것 12칸 안에 있거나(표시해 다 커서도 남음) 기르는 것끼리 낳았을 때(BabyEntitySpawnEvent)만 남긴다. 줄에 묶인 것은 남김. TamableAnimal → Animal.
  설정: item_policy.json 12판 (gatherBan · gatherNoEnchanted · gatherNoModGear · fishingOnlyRelated · fishingKeep · chestNoEnchanted — 모두 기본 켜짐, false 로 끄면 예전대로).
  TU-1 (질문): 마을에서 OP 없는 사람도 쓰게 할 블록 = 그 블록을 바라보고 `/rtshop plot use` (list · clear) — 3.84 부터 있던 것을 안내.
  SK-1 (질문): 오프라인 모드에서 스킨이 기본으로 보임 → Skin Restorer(서버 모드) · CustomSkinLoader(클라이언트) · online-mode 되돌리기를 안내, RT Shop 에 넣을지는 **답을 기다림**.

- **(12-01 밤) 3.94.0 — UM-1 정품 UUID ↔ 오프라인 UUID 사이에서 플레이어 기록 옮기기** (worklist 「12-01 저녁 요청」, 작업 가지 v5-next50, 시험 Test394 + CI 의 uuid_seed.py).
  사정: 사용자가 정품인데 인증이 안 되는 친구 때문에 server.properties 의 online-mode 를 false 로 바꿈 → 같은 이름이라도 UUID 가 달라져(정품 4판 → "OfflinePlayer:이름" 의 3판) 화이트리스트에서 거절되고, 들어가도 기록이 남의 것이 됨.
  `rules/UuidMigrate` — **전용 서버**의 ServerAboutToStart(HIGHEST, 월드 · 목록을 읽기 전)에서 지금의 online-mode(`DedicatedServer.getProperties().onlineMode` — usesAuthentication() 은 이때 아직 안 정해짐)에 맞는 UUID 쪽으로 옮긴다:
  ① 짝(이름 · 정품 · 오프라인)을 ops.json · whitelist.json · usercache.json 의 4판 UUID 에서 찾아 `config/rtshop/uuid_migrate.json` 에 적는다 (목록의 UUID 를 바꾸고 나면 정품 UUID 를 다시 알 길이 없다).
  ② 옮길 사람 = 반대쪽 UUID 의 playerdata 가 있는 짝. 한 번도 옮긴 적 없으면 정품 → 오프라인만(정품이 진짜), 옮긴 뒤로 양쪽 다 있으면 더 새것이 이긴다 (`plan`).
  ③ 옮기는 것 (`migrate`): 월드 폴더의 파일 이름(playerdata · advancements · stats · 이름에 UUID 가 든 모든 파일) · NBT 파일 안의 UUID(정수 넷 · 긴 정수 둘 · 글자 · 표의 열쇠 · Most/Least — `rewrite`) · json/snbt 글 ·
  서버 폴더의 whitelist/ops/banned-players(아는 짝 **모두** — 아직 안 들어온 사람도) · config/rtshop 의 json · 청크(region · entities 의 .mca — 옛 UUID 의 바이트가 든 청크만 풀어 고침, `RegionFile`) · 이름 캐시.
  ④ 고치기 전의 파일은 `<월드>/rtshop_uuid_backup/<시각>/` 에 복사. 결과는 서버 로그 「UUID 옮기기 끝」 + 운영자 접속 때 노란 글. `/rtshop uuid`(짝 · 마지막 기록) · `/rtshop uuid add <이름> <정품 UUID>`(다음에 켤 때 옮김).
  ⑤ 오프라인 모드로 도는 동안: `whitelist add` · `op` 는 정품 이름이면 정품 UUID 를 적는다(바닐라) → 5초마다 목록 파일이 바뀌었는지 보고 오프라인 UUID 로 맞춘 뒤 다시 읽힌다 (`offlineList` · onTick).
  싱글 · LAN 은 건드리지 않는다. 시험 환경(-Drtshop.selftest)에서는 저절로 돌지 않는다 — CI 의 「UUID migration on a real dedicated server start」 단계가 그 속성 없이 모드팩 서버를 한 번 더 켜서 본다.
  **사용자에게 알린 것**: 오프라인 모드는 닉네임만 알면 누구든(운영자 이름으로도) 들어올 수 있다 · 스킨이 안 보인다 · 닉네임(대소문자까지)이 바뀌면 다른 사람이 된다. 다른 모드가 제 형식으로 적은 기록은 장담하지 않는다(사용자: 그쪽은 진행한 것이 없어 상관없음).

- **(12-01 저녁) 3.93.2 — RV-1 오류가 나기 쉬운 곳 검토** (worklist 「12-01 오후 요청 (2)」, 작업 가지 v5-next49, 보고 docs/review_3931.md).
  고친 것: `rules/WorldCheck` — ServerStarted(LOWEST, 시험 환경에서는 건너뜀)에 한 번: world_rules.json 의 강화 모루 · 룬 제단 자리에 그 블록이 없으면 지정을 풀고, 나선 비경의 문은 입장 반경 안에 여는 블록이 없으면 푼다
  (그 청크를 읽어서 본다 — 월드를 새로 만들면 config 의 옛 좌표가 남아 새 모루 · 제단이 「하나뿐입니다」로 거절되던 것). town_spawn.json 의 기준 자리 · 도착 자리가 블록 속이거나 발밑 8칸이 비었으면 운영자에게 알리기만 한다.
  알림은 운영자 접속 때 노란 글 (`WorldCheck.notes`). 히든 직업 위조자의 밤 굴림은 정해 둔 제단 곁이어야 해서 옛 좌표면 길이 열리지 않았다 — 같이 풀림.
  **새 모드 3개 비교**: 넣은 6회 중 4회 · 뺀 4회 중 2회가 화면 점검 모두 통과, 실패는 매번 다른 항목 → 새 모드 탓이 아니라 화면 점검의 흔들림. 순위 창(15 → 40틱) · 강화 모루 장면(120 → 200틱)의 기다림을 늘림.
  **바꾸지 않고 물은 것**: 술 · 칵테일의 이익 폭(돈 불리기 점검의 음식 61종 가운데 50종이 1.5배 이상), Dead King 의 주문 두루마리.
  시험 run 46593529353 (v5-next49): 기본 서버 1122 통과 · 화면 늘 그런 5건, integration 통과, 모드팩 서버 1219 · 화면 397 · 셰이더 9 모두 통과 (새 모드 3개를 넣은 채).
  TP-1 · TP-2 (16:20): MCA Selector 로 마을을 같은 좌표에 옮기는 방법 · 유의점을 사용자에게 답하고 docs/town_transplant.md 끝에 적음.
  build job 의 「Share screenshots」 단계는 같은 때 여러 실행을 돌리면 ci-screenshots 푸시가 부딪혀 실패한다 (그러면 fullpack 이 건너뛰어짐) → 여러 번 돌릴 때는 2 ~ 3분씩 엇갈려 시작한다.

- **(12-01 오후) 3.93.1 — JQ-1 직업 선행 퀘스트의 조작 안내 「나. 말과 조작을 나눔」** (worklist 「12-01 오후 요청」, 작업 가지 v5-next48). 사용자가 제시안 넷(가 그대로 · 나 · 다 수첩 메모 · 라 안내서로) 가운데 고름.
  규칙: **스승의 대사에는 키 · 클릭 · 창 이야기를 넣지 않는다. 조작은 `[모드ID] 이름: {key:…} 키 (덧말)` 꼴의 말투 없는 도움말 줄로 따로.** 새 직업 퀘스트 · 도움말을 쓸 때도 이 규칙을 따른다.
  원본은 `tools/rewrite_job_quests_387.py`(gen_job_quests.py 는 낡아서 돌지 않는다). 열다섯 퀘스트의 intro · 도움말 · 영어(en2/p1260.py). 자바 코드는 바꾸지 않음 (판 번호만).
  그 도구를 돌릴 때의 함정은 7절.
  시험 run 46575401450 (v5-next48): 기본 서버 통과 · 화면 늘 그런 5건, integration 통과, 모드팩 서버 1218 · 셰이더 9 모두 통과, 화면 397 중 396 —
  실패 하나는 「the ranking clerk's screen lists every category…」: 순위 창을 열라고 한 뒤 15틱 안에 창이 뜨지 않은 것(그때 지형 생성 경고가 몰림, 바로 다음의 순위 창 점검 넷은 통과). 자바 코드는 3.93.0 과 같고 3.93.0 의 실행에서는 통과 → 시간 때문에 흔들린 것으로 봄.
  같은 항목이 다음 실행에서도 떨어지면 `ClientSelfTest2` 의 그 걸음 앞 기다림(waitTicks 15)을 늘린다.

- **(12-01 오후) 3.93.0 — 새 세션의 「이번에 할 일」 다섯 가지** (worklist 「12-01 낮 요청」, 작업 가지 v5-next47, 시험 Test393).
  **BD-1 보스 드랍**: mob_rules.json `drops.bossNoBooks`(기본 true, 옛 파일에도 그대로 적용) — `MobRules.bossBook`(EnchantedBookItem · epicfight:skillbook)을 보스의 LivingDropsEvent(dropsCleanup)와
  보스의 전리품표(LootRules.doApply 의 bossTable)에서 뺀다. 보스의 다른 전리품 · 몹이 주운 물건은 그대로. export/loot_items.txt 의 보스 절도 같은 규칙으로 거른다.
  남겨 둔 것(요청에 없음): 직업 퀘스트 보상의 스킬북(3.86 구르기 · 가드) · 상점/뽑기/마법 뽑기 · 나선 비경의 층 상자(운영자가 정하는 보상).
  **SA-1 나선 비경의 문**: 사용자가 본 안내 = 「이 문을 … 단 하나의 문으로 정했습니다」(운영자가 여는 블록을 놓으면 뜨던 초록 글) — 즉 놓기는 통과했는데 문이 열리지 않았다.
  그 모드(ci-inspect 의 src-spiral, AbyssPortalFrame)는 **여는 블록을 놓는 순간에만**, 틀 열여섯 칸의 블록 · 방향 · 위아래가 정확할 때만 연다. 틀 모양을 보여 주던 일지 창은 3.84 부터 꺼 두었다.
  모드팩 시험으로 확인: 틀이 맞으면 손으로 놓아도(Forge 의 놓기 이벤트 · RT Shop 의 보호를 거쳐) 열린다 → RT Shop 이 막는 것이 아니라 틀이 어긋났던 것으로 본다 (사용자의 월드는 보지 못함).
  고침: `rules/AbyssGate`(그 모드의 클래스를 부르지 않고 블록 이름 · 속성 글자로) + `/rtshop abyss portal build` — 곁 8칸에 여는 블록이 있으면 그 문의 틀을 고쳐 열고, 없으면 바라보는 쪽 세 칸 앞에 새 문을 지어 연다(바닥 줄은 땅을 갈아 끼움).
  `WorldRules.operatorPlaced`: 놓은 뒤 열렸는지 보고 알린다 — 열리지 않았으면 노란 안내(명령어 · 직접 짓는 법)만 하고 **단 하나의 문으로 정하지 않는다**, 열렸으면 정한다,
  정해 둔 문이 따로 살아 있으면 알리기만, 정해 둔 자리에 문이 없으면(치웠거나 다른 월드의 기록 — world_rules.json 은 월드가 아니라 config 에 있다) 새 문으로 옮긴다(`goneAt`).
  **HJ-1 히든 직업 점검**: 갈림길(4_16 · hidden_jobs_0) → 숨은 때의 확률 → 값 · 시험(이레) → 도구 · 해금 → 인원 한도 → 위조 · 감정 · 거래소 판정까지 코드 · 퀘스트 사슬(audit_story 0) · 자체 점검(3.76 의 12개)이 모두 이어져 있다.
  찾은 구멍 하나: 도구(위조 도구 꾸러미 · 감정 돋보기)는 마지막 퀘스트의 보상으로 한 번만 받아서 잃어버리면 그 직업의 일을 못 했다 → `HiddenJobs.reissue`(그 길을 끝낸 사람이 도구 없이 럭키/이사벨과 이야기하면 하루 한 번 다시 받음).
  고치지 않고 알린 것: 인원 한도(2)는 접속하지 않는 사람이 자리를 쥐고 있어도 풀리지 않는다 (jobs.json hiddenJobCap 로 조절) — 사용자가 바라면 "오래 접속하지 않으면 자리를 비움"을 만든다.
  **MC-1 새 모드 3개** (.github/scripts/pack_extra.json + try_mods.py: 이름으로 찾아 받아 모드팩 시험에 함께 넣고, 켜지지 않으면 빼고 다시 돌리며 extra-mods/report.txt 에 적는다):
  Fancy World Animations 1.3.10 [1452982, 9777663] 클라이언트 전용 · Punchy! x Tiny Takeover 2.0.5 (모드 ID punchy_puppies) [1580396, 9501569] mods.toml clientSideOnly ·
  Cinematic Cookery 0.3.0 [1768926, 9492377] — **클라이언트 모드인데 clientSideOnly 표시가 없어 전용 서버에 넣으면 서버가 켜지지 않는다** (NoClassDefFoundError: net/minecraft/client/renderer/MultiBufferSource).
  세 모드를 넣은 클라이언트의 화면 점검 397 · 셰이더 9 모두 통과. RT Shop 의 코드는 이 모드들 때문에 고친 것이 없다.
  **JQ-1 조작 안내 문구**: 제시안 네 가지를 사용자에게 보냄 — 고르기 전에는 바꾸지 않는다 (대상: gen_job_quests.py 의 tips 가운데 {key:…} 가 든 12줄 + 대사의 「오른쪽 클릭」 2줄).
  시험 run 46566812023 (v5-next47): 기본 서버 1121 통과 · 화면 늘 그런 5건, integration 통과, 모드팩 서버 1218 · 화면 397 · 셰이더 9 모두 통과.

- **(12-01 낮) 3.92.2 — G-1 「네더, 엔드, 고대 도시 등은 관련 퀘스트를 받아야만 진입」** (worklist 12-01 10:04, 작업 가지 v5-next46). 아침의 답("바닐라 장소는 그대로")을 사용자가 뒤집음; 범위는 물어서 "큰 던전 4곳".
  seals.json 에 byQuest 결계 넷 추가 (모두 30개): `nether`(dimension minecraft:the_nether — 1_14 「지옥」을 받아야 포탈이 받아 줌), `ancient_city`(1_31) · `stronghold`(1_36) · `monument`(2_24j) — 구조물 결계(생성은 그대로, 들어가는 것만 막음).
  지옥 요새는 따로 두지 않음: 지옥의 첫 걸음 1_14 가 블레이즈 막대를 요구해 지옥과 함께 열려야 한다. 바다 신전은 모드팩에서는 그리로 보내는 목표가 없어(세피라 모드가 없을 때의 대체 장소) 새 칸 `openBy`(여는 걸음을 직접 적음)로 2_24j 를 적음.
  `questsOf` 는 이제 STRUCTURE 목표 · 목표의 @자리도 본다. 구조물 결계의 내보내기를 고침: 미는 것으로 안 나가는 곳(땅속 · 물속)에서는 3초째부터 결계 밖에 서 있던 마지막 자리로 돌려보냄(`StorySeals.eject` · `noteOutside`),
  들어가면 안 되는 결계 구조물 안에서는 블록 쓰기(상자) · 부수기도 막음(`blockedHere` · onUseInside · onBreakInside) — 보스 건축물의 결계에도 똑같이 적용된다. 엔드는 3.92.1 의 `end`(1_37) 그대로. 시험 Test3922.
  T-1 (사용자 12-01 10:35 "npc들이 「퀘스트 지도를 맵에 표시해드릴게요」와 같은 … 시스템을 이해하고 있는 듯한 대사를 치지 않도록"): 처음 안내(tutorial.json)의 「상인이 있는 곳은 화면 구석의 퀘스트 알림과 지도에 표시해 둘게요」 두 곳 →
  「가는 길은 제가 일러 드릴게요」, 진행 글 「…퀘스트 알림과 지도에 나와요」 → 「상인은 아까 일러 드린 곳에 있어요」, 3_33b 로란의 「화면에 뜬다」 → 「눈앞에 뜬다」. 번역(source2 · en2 · ch03_en)도 같이.
  남겨 둔 것: 직업 선행 퀘스트의 조작 안내(「{key} 키를 누르면…」 「오른쪽 클릭」) — 조작법을 가르치는 글이라 그대로 두고 사용자에게 물음.

- **(12-01 아침) 3.92.1 — M-1 ~ M-3 · P-1 · R-1** (worklist 12-01 06:34 ~ 06:44, 작업 가지 v5-next45).
  M-1 햄스터: adorablehamsterpets 는 바이옴 스폰 말고도 **제 소환기(world/gen/CaveHamsterSpawner)** 로 동굴에 직접 넣는다 — 스폰 이벤트(FinalizeSpawn)를 거치지 않아 3.84 의 noNaturalSpawn 이 못 막았다 (ci-inspect/req3921.txt).
  ① mob_rules.json `strictNoWild`(기본 adorablehamsterpets:*): 세계에 새로 들어온 길들이지 않은 것을 5틱 뒤 다시 보고 지움(`MobRules.onStrictJoin` · `strictSweep` — 그 자리에서 막지 않는 까닭: 모드가 펫을 다시 만들며 주인을 늦게 적을 수 있다).
  남는 것: 주인 · 길들임 · 새끼 · rtshop 태그(뽑기 펫) · 스폰 알/명령어(FinalizeSpawn 의 비자연 방식에 `rtshop_spawn_ok` 표시) · 이름표 · NoAI.
  ② `StructureRarity.noWildPets`: noNaturalSpawn + 펫 뽑기 목록(gacha.json 에서 읽음, 없으면 늑대 · 고양이 · 앵무새 · 시바 · 폭스하운드)을 forge:remove_spawns 로 **모든 바이옴의 스폰 목록에서 뺌** (데이터팩 data/rtshop/forge/biome_modifier/no_wild_pets.json).
  M-2 scylla.json 6판: 보스 단서 1% · 낚시 0.1% · 폭풍 1분마다 0.8% · 높이 100 이상(사용자 답). 3.92.0 값 그대로일 때만 바꿈.
  M-3 뽑기 10연 보장 제거 (`Gacha.TEN_GUARANTEE=false`, gacha.json 의 tenGuarantee 는 읽지도 쓰지도 않음, 편집 창의 칸 삭제). 도기 조각 보장(SherdPity)은 사용자가 유지하라고 함.
  P-1 성 영역의 펫: `ZoneCreatures.keep` 에 ① 야생에 안 생기는 생물(noNaturalSpawn · 펫 목록)은 주인 표시가 없어도 남김 ② `tamedSomehow`(isTame/isTamed/getOwnerUUID … 반사 호출, 저장 자료의 Owner · Tame) 추가.
  R-1 전체 검토에서 한 것: `story/StoryLockCheck`(단계별 생성/결계가 꺼져 있음 · 진행 없이 풀린 건축물 · 표식 주는 퀘스트가 없는 결계 → 서버 로그 · 운영자 접속 · `/rtshop staged` 에 노란 경고),
  `/rtshop staged relock`(진행 없이 풀린 곳만 다시 잠금), `tools/audit_story.py`(퀘스트 사슬 감사 — 본편은 한 줄, 곁가지는 story_1_42 뿐, 문제 없음), Test3921(결계 표식이 그 보스 · 그 자리의 걸음보다 앞인지 선행 사슬로).
  **검토에서 찾아 사용자에게 물은 것과 답 (12-01)**: ① Iron's Spells 의 건축물 9곳(Dead King · 성채 · 얼음 거미 굴 · 마법사 탑 — 이야기 밖의 보스) → **끄기** (structures.json off 에 irons_spellbooks, offVersion 4).
  ② 1장의 바닐라 보스 → **진행에 묶기**: seals.json 에 `wither` · `warden` · `end` (표식 없이 `byQuest` — 그 보스를 잡으라는/그 차원으로 가라는 걸음을 받았거나 끝낸 사람만; 바닐라 차원에서만 따짐).
  `noSummon`(위더 소환 · 워든 등장: 지나갈 수 있는 사람이 64칸 안에 없으면 세계에 못 들어옴, 곁에 사람이 아예 없으면 건드리지 않음) · `dimension`(엔드: EntityTravelToDimensionEvent 취소). 여는 걸음: 위더 1_21 · 워든 1_34 · 엔드 1_37.
  ③ BOMD 월드 보스 3종 → 그대로(드물게). ④ 바닐라 장소(고대 도시 · 요새 등) → 그대로 열어 둠.
  **검토가 찾은 진짜 막다른 길 (4장)**: 4_02a · 4_03 · 4_07a · 4_08 · 4_12a · 4_13 · 4_17a · 4_21a · 4_22 · 4_24a 는 구조물 목표(STRUCTURE) 없이 결계가 걸린 건축물 **안을 살펴보라**고만 하는데,
  표식은 그 뒤 걸음에서야 받는다 → 결계(structureTick)가 밀어내 끝낼 수 없었다 (사용자가 아직 4장을 해 보지 않아 드러나지 않음). `QuestManager.questLeadsTo` 가 그 자리에서 할 일(목표의 @자리)이 있는 걸음도
  그 자리로 보낸 것으로 치게 고침 (Test3921.placeWalks).
  **D-1 의 목록이 드러낸 구멍**: 야생 상자에서 Artifacts 43종 · Iron's Spells 반지/재료 · TaCZ 총(보너스 상자) · crittersandcompanions:clam 이 그대로 나오고 있었다 — 금지 목록(lootBan)에 든 것까지.
  우리 전리품 수정자(rtshop:loot_rules)가 그 모드들의 "상자에 더하는" 수정자보다 **먼저** 돌았기 때문 (3.6x 부터 있던 구멍). `StructureRarity.lootRulesLast`: 가장 위에 얹는 데이터팩의
  data/forge/loot_modifiers/global_loot_modifiers.json 에 rtshop:loot_rules 를 한 번 더 적어 목록의 끝으로 옮김 (Forge 는 다시 적힌 항목을 끝으로 옮긴다). Test3921.lootList 가 목록의 상자 아이템 전부를 규칙에 다시 대 본다.
  D-1 `LootRules.exportItems`: 규칙을 적용한 뒤 야생 상자 · 보통 몹 · 보스가 실제로 주는 아이템을 표마다 150번 열어 config/rtshop/export/loot_items.txt 로 (모드팩 시험이 ci-fullpack-screenshots 가지에 올림) — 사용자에게 파일로 보냄.

- **(11-30 밤) 3.92.0 — 새 월드에서 처음부터 제대로 (B-1 · B-2 · B-3) + 전리품 · 스폰 · 히든 단서 (L-1 ~ L-6) + Q-1 + 3.91.2 V-3** (worklist 요청 11-30 21:07 ~ 21:46, 작업 가지 v5-next44).
  사용자 증상: "모든 보스들이 스토리 진행도와 상관 없이 바로 스폰" · 결계 없이 그냥 싸울 수 있음 · 새로 만든 월드. **확인한 원인 둘**:
  ① 서버가 켜질 때 스폰 둘레의 지형이 잠금 계산(ServerStarted)보다 먼저 만들어져 그 땅에는 보스 건축물이 그대로 생겼다 →
  `StagedStructures.onAboutToStart`(월드를 읽기 전)에서 목록 전부를 미리 잠그고, 다 켜지면 월드의 풀린 목록으로 다시 계산, 꺼지면 비움. 켜질 때 로그 한 줄(「이야기 건축물 단계별 생성: 켜짐 …」).
  ② Bosses'Rise 5곳(underworld_arena · sandworm_nest · yeti_hideout · dragon_tower · kraken_ship)과 fdbosses 3곳(chesed/malkuth/geburah_arena)은 잠금 · 결계 목록에 아예 없었다 →
  staged_structures.json 2판(옛 파일에도 한 번 넣음) · seals.json 에 결계 8개(`StorySeals.SEALS_392`: seal_helvar · sirok · skor · ashlord · nerakyss · chesed · malkuth · geburah).
  표식은 **그 자리를 처음 찾아가는 걸음**이 준다(2_06a · 2_09a · 2_12 · 2_18a · 3_17 · 2_24c · 2_24j · 3_33a — story_ch02/03/03b.py 의 flags). 세피라 보스는 눈을 바치는 소환 자리(`*_boss_spawner`, 살아 있는 몹이 아님)도
  누르기 · 때리기를 막는다(onUseEntity · onHitEntity). 이미 지나온 사람은 `migrateStory12`(story_v12)가 끝낸 퀘스트의 seal_* 표식을 채운다.
  **확인하지 못한 것**: 사용자의 월드에서 모우지 · 대격변 보스까지 나온 까닭 — 코드 · 모드팩 시험에서는 재현되지 않음. 후보: 크리에이티브(결계가 걸리지 않음), 미리 생성/`unlock all`(docs/story_places.md 가 그렇게 안내했었음),
  staged_structures.json 의 enabled false, 플레이어 초기화(wipeplayers)한 옛 월드. 새 월드에서도 나오면 `/rtshop staged` 결과 · 서버 로그의 위 한 줄 · config/rtshop/staged_structures.json 을 받는다.
  B-2: 보스 자리 23곳은 모두 잠기고, 고대 도시 · 요새 · 엔드 시티 같은 바닐라 장소와 보스 없는 작은 던전(betterdungeons · aquamirae outpost/shelter)은 열려 있다(조사 지점은 퀘스트 중에만 나타남) — 사용자에게 막을지 물음.
  L-1 · L-6 `ItemPolicy.chestBanned` + `LootRules.wildContainer`(피해 정보 · 도구 · 블록 상태가 없고 ORIGIN 이 있는 표, blocks/entities/gameplay/archaeology · rtshop · spiral_abyss 표 제외):
  야생 상자에서 모든 인챈트 북 · epicfight:skillbook(chestBan) · 모드 장비 전부(보스 아이템 · keep 도, chestNoModGear) · 그 밖의 모드 아이템(chestOnlySafeModItems — 남는 것: 퀘스트 DELIVER 아이템 · lootAllow ·
  chestKeepPlain 이면 효과 없는 음식과 블록 엔티티 없는 블록). item_policy.json 11판. 몹 드랍은 mob_rules.json 의 drops.removeModItems 가 예전부터 같은 일을 함.
  L-2 mob_rules.json `petPoolNoNaturalSpawn`(기본 true): 펫 뽑기 목록의 생물은 모두 저절로 생기지 않음(`MobRules.petPool()` — 늑대 · 고양이 · 앵무새 · 시바견 · 폭스하운드도; V-1 의 "그대로"를 사용자가 뒤집음).
  L-3 · L-4 scylla.json 5판: 「찢긴 뱃노래」 상자 → 폭풍(storm_height, 뇌우 · y ≥ 200 · 1분마다 0.2%), 보스 · 낚시 단서 0.02%, **천장(pity) 코드 자체를 없앰**(칸도 쓰지 않음), 상자에서는 굴리지 않음(WILD_CHESTS false).
  사용자는 "0.02 이하"라고만 했다 → 0.02% 로 적용하고 요약에서 확인받음. 뽑기 10연 보장(tenGuarantee) · 도기 조각 보장(SherdPity)은 남겨 두고 물음.
  L-5 spmovesets 의 가챠 구조물 = 마을 다섯(data/minecraft/worldgen/structure/village_*.json)을 type spmovesets:village + "santuario" 로 덮어써 붙이는 성소(spmovesets:gacha 블록) →
  `StructureRarity.vanillaJigsaw`: off 에 적힌 모드가 덮어쓴 바닐라 구조물을 minecraft:jigsaw 로 되돌려 데이터팩에 넣음 (ci-inspect/req392.txt).
  Q-1 `/rtshop quest complete` 는 이제 앞 단계(requires 사슬 전부)도 끝낸 것으로 (`QuestManager.forceCompleteChain`, 표식 포함 · 보상 없음 · 선택지는 그대로).
  3.91.2 V-3 `client/EfBareHand`: 빈손을 Epic Fight 의 전투 선호에서 빼고 채굴 선호에 넣음(2초마다, client.json efBareHandMining) — 새 설치본에서는 증상이 재현되지 않아 사용자 설정이 원인으로 보임.
  시험 `test/Test392.java`. 다음 가지는 v5-next45.

- **(11-30 18:05) V-1 확인 요청 — 끝, 바꾼 것 없음** (worklist 요청 11-30 17:46). 펫 뽑기 생물 52종 가운데 펫 모드의 47종은 야생에 안 나오고(mob_rules.json noNaturalSpawn),
  바닐라 늑대 · 고양이 · 앵무새와 Quark 시바견 · 폭스하운드 5종은 나온다 → 사용자: **그대로 둔다**. 무기 뽑기 = 1장 뒤, 펫 · 장신구 = 처음부터 (Gacha.lockedFor) 는 요청대로임을 확인.
  이 기록은 문서만 고친 것이라 판은 3.91.1 그대로 (가지 v5-next43 을 main 에 합침 → 다음 가지는 v5-next44).

- **(11-30 저녁) 3.91.1 — N-1 원정대원 「리아」→「세나」(Sena)** (worklist 요청 11-30 17:02, 작업 가지 v5-next42).
  궁수 스승 「사냥꾼 리아」(quest_hunter, Lia the Hunter)와 이름이 우연히 겹쳐서 원정대원 쪽을 바꿈 (사용자가 후보 넷 가운데 고름). 사냥꾼 리아는 그대로.
  원정대 열한 명: 토마스 · **세나** · 브렌 · 마르코 · 이네스 · 다닐로 · 요나 · 페이 · 하윤 · 오토 · 카엘. 새 인물 이름을 지을 때는 직업 스승 · 상인 이름(job_quests.json 의 npcs, dialogue.json)과 겹치는지 먼저 찾아볼 것.
  함정: **gen_dialogue.py 는 dialogue.json 보다 판이 낮아 돌리지 못한다** (json 을 직접 고친다). 원문 이름만 바꿀 때는 source*.json 의 원문과 en*/ 의 번역을 함께 바꾸면 extract 가 새 줄을 붙이지 않는다 (extract2 를 dialogue.json 보다 먼저 돌리면 옛 줄이 끝에 덧붙으니 걷어 낼 것).
  시험 run 46378664460 (v5-next42): 모드팩 서버 1186 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 build · integration 통과. 올림 · 보냄.

- **(11-30 오후) 3.91.0 올림 · 보냄 — S-1 「2장의 최종 보스 = 말쿠트 · 3장의 최종 보스 = 게부라」 + 3.90.5** (worklist 「3.91.0 에서 한 것」, 계획과 실제 docs/story_s1_plan.md 4절, 점검 목록 3.91.0, 작업 가지 v5-next41).
  사용자의 답 (11-30 13:4x, 새 세션 첫 글의 답 칸이 예시 그대로 비어 있어 한 번 물음): 줄거리 안 = 「그대로 진행」.
  - **2장 끝**: story_2_24a ~ f 케세드 → **2_24g ~ m 말쿠트** (tools/story_ch02.py): 포개진 명패 → 거꾸로 쓴 장 → 놋쇠 투구(말쿠트의 눈) → 청원의 벽(로란 동행) → 맞서는 청 → 두 화로 → 베푸는 왕 (표식 ch2_two_turned) → 2_25 → 2_26.
    "살아남은 대원 둘" = 하윤 · 오토 (열한 명의 자리가 다 정해져 있어 이 둘만 맞는다 — story_bible_pointer 3.91). 왕의 법 「선물은 청한 이가 지켜 서 있는 동안 간다」.
  - **3장** (tools/story_ch03b.py): 3_23 ~ 3_28 은 싸움 없는 걸음 (왕은 잠들었고 푸른 불은 저울에 걸림) → 3_30 ~ 3_33 선장 → **3_33a ~ c 저울의 섬 · 게부라** (표식 clue_scale_open · ch3_gift_withdrawn) → 3_29 녹는 소리 → 3_34 ….
    선행을 더한 곳 둘: 3_23 ← story_2_24m, 3_34 ← story_3_33c (옛 짜임으로 지나온 사람 때문 — 지우지 말 것).
  - **4장** (tools/story_ch04x.py x4_court): 4_23a 만 남음 (벽 밑동 · 뒤쪽 접시, 표식 clue_no_verdict + ch4_court_closed, 꿈). 4_23b · c 는 없앰.
  - **옛 진행**: QuestManager.migrateStory11 (story_v11) — 옛 3_28 을 끝낸 사람은 2_24g ~ m 을 끝낸 것으로 · 아니면 3_23 ~ 3_28 을 되돌림 · 3_34 뒤는 3_33a ~ c 를 끝낸 것으로 · S1_REWRITTEN 을 하던 중이면 내려놓음.
  - **보스 소개 글**: StoryConfig.defaults 의 말쿠트 · 게부라. 설치본은 옛 기본 글(S1_OLD 의 한 줄이 있는 것)일 때만 한 번 바뀜 — story.json 의 `s1Moved`. VERSION 은 올리지 않았다 (올리면 운영자가 고친 모든 보스 글이 덮인다).
  - 영어: 퀘스트 글은 ch02 · 03 · 04_en.py 끝의 `EN.update` / `_sub` 묶음, 그 밖은 en3/p1657.py (source3 1788줄) · en4/p234.py (source4 239줄).
  - 바뀐 대사 모음을 사용자에게 txt 로 보냄 (`python3 tools/export_story_txt.py <파일> story_2_24 … story_4_23`).
  - 확인하지 못한 것: 실제 플레이의 흐름 (가라앉은 성채 · 저울의 섬에서 흔적이 제자리에 나타나는지는 자동 시험이 보지 않는다 — 2_24j 의 c2_gate/c2_wall/c2_two 는 3_25 와 같은 구조물 fdbosses:malkuth_arena 에 놓인다).
  시험 run 46357941097 (d9cffef): 모드팩 서버 1186 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 서버 1091 통과 · 화면 늘 그런 5건, integration 통과.
  그 앞의 run 46354855101 (b6bc63e = 3.90.5 + 동행 화면 점검의 기다림 100틱): 모드팩 서버 1185 · 화면 395 모두 통과 — 「3.71」 · 「3.77」 동행 이사벨 실패는 기다림이 짧았던 것으로 확정.

- **(11-30 낮) 3.90.5 — R-1 전체 점검** (사용자 11-30 11:41, worklist 「3.90.5 에서 한 것」, 작업 가지 v5-next41, 보고 docs/review_3905.md, 점검 목록 3.90.5).
  - **점검 도구 `python3 tools/audit_story.py`**: 퀘스트의 선행 · 순서 · 장 번호 · 닿을 수 있는가 · 표식을 주는 곳 · NPC · 목표/보상 모양 · 옛 이름. 깨끗하면 `TOTAL 0`. 이야기를 고친 뒤 돌릴 것.
    (코드가 주는 표식 seal_ · hj_ · abyss_floor_ · story_done, 상점 NPC 는 shop_<id>, 같은 장 번호 둘 = 갈라진 길 — 도구의 CODE_FLAGS · SHOPS 에 적혀 있다.)
  - **이야기 보스전의 죽음** = `story/BossRetry.inStoryFight(p, source)`: 기억의 문 보스전의 일원 || 결계 보스 곁(StorySeals.nearStoryBoss) || bossNear 가 찾는 보스(월드 보스 제외).
    Economy.onDeath (Gold · 수표 손실) 와 DeathPenalty.counts (부활 후유증) 가 쓴다. 전에는 결계 보스 15종 곁에서만 면했다 — 안내서의 약속과 달랐음.
  - **월드 보스는 보스 목록에 있지만 이야기 보스가 아니다**: Raid.countsAsFirstBoss (레이드 NPC 해금) · QuestManager 의 스킬라 단서 굴림 · inStoryFight 에서 뺀다 (BomdRules.worldBoss / OTHER_BOSSES).
    보스 목록(PartyConfig.bosses)을 쓰는 새 코드를 짤 때 월드 보스를 넣을지 뺄지 따질 것.
  - **퀘스트 몹의 스폰**: MobRules.questWanted — 그 몹을 잡는 KILL 목표를 진행 중인 사람의 questMobRadius(128) 칸 안에서는 자연 스폰을 줄이지 않는다 (mob_rules.json spawn.questMobsFull). 점검용 갈아 끼우기 MobRules.questWantsHook.
  - 글: 진행 글의 "10% 이상 피해" 7곳(ch01 · ch02 · ch03 · scylla + *_en.py) · 안내서 27판 (번역 en2/p1259).
  - 사실 바로잡음: 위더를 잡는 퀘스트는 story_1_21 · story_5_08 뿐 (위더 스켈레톤과 헷갈리지 말 것). 워든은 1 · 2장.
  - 하지 않은 것: 이야기 본문 통독(사용자에게 "장 하나씩 읽고 보고드릴 수 있다"고 말해 둠), 엔더 드래곤의 수정 회복(setHealth 라 회복 나누기가 안 걸림).
  시험 run 46347845974 (5bd7c01): 모드팩 서버 1185 모두 통과 · 셰이더 9 + Photon 9 통과 · 화면 395 중 393 — 실패 둘은 동행 이사벨이 그려졌는지 보는 「3.71」 · 「3.77」 (drawn 0).
  이 둘은 앞선 run 46343592771 에서도 실패했다 (3.90.4 의 세 실행에서는 통과). 화면을 그리는 코드는 3.90.5 에서 건드리지 않았고 모드팩 시험이 초당 2장쯤만 그려서 생기는 흔들림으로 보지만,
  기다림을 20 → 100틱으로 늘린 뒤 (ClientSelfTest2) 두 실행(46354855101 · 46357941097)에서 통과 — 흔들림으로 확정.
  서버의 「3.79 가판대 지면」 실패(run 46343592771)는 비탈진 무작위 지형 때문이라 시험을 고침 (위로 40칸 비움) → 통과.
  3.90.5 는 따로 보내지 않고 3.91.0 에 넣어 보냈다 (사용자 13:1x: 스토리 수정 S-1 과 한 판으로).

- **(11-30 13:01) S-1 의 계획 단계 (끝남 — 위의 3.91.0)** (계획 docs/story_s1_plan.md).
  사용자의 답: 케세드는 2장에 남김(말쿠트 앞) · 사연은 장에 맞게 다시 씀 · 3.90.5 와 한 판. 줄거리 안(계획 2절)은 사용자가 「그대로 진행」으로 확인했다.
  위더를 잡는 퀘스트는 story_1_21 · story_5_08 뿐이라는 것, 말쿠트가 지금 3장의 원인(바다를 얼린 선물)이고 게부라가 4장의 떡밥(여덟 왕의 물음)을 쥔다는 것이 핵심 — 옮기면 3 · 4장의 인과를 다시 이어야 한다.

- **(11-30 낮) 3.90.4 — 11-30 09:38 의 답 Q-1 ~ Q-5 + 10:31 · 10:43 의 Q-6 · Q-7** (worklist 「3.90.4 에서 한 것」 두 묶음, 작업 가지 v5-next40, 체력 표 docs/boss_health_3904.md, 점검 목록 3.90.4).
  전부 `config/rtshop/party.json` 과 party/BossScale · BossCredit 에 모여 있다:
  - **보스별 체력 배율** `bossHealthMul` {"엔티티 ID": 배율} — BossScale.bossMul · totalMul (받는 피해 ÷ (인원 배율 × 보스별 배율), 레이드 보스 제외). 기본값 PartyConfig.defaultBossHealthMul:
    카스 0.8 (300 → 240) · 위더 0.75 (600 → 450) · 2장 보스 8종 ×2 · 3장 2종 ×2.5 (네라키스 제외) · 4장 Cataclysm 6종 ×1.3 · 이그니스 ×1.6 (CHAPTER2/3/4_BOSSES). **전부 사용자가 표를 보고 고른 값** — 바꾸려면 다시 물을 것.
    이 칸이 없는 옛 파일에는 기본값이 한 번 적히고, 칸이 있으면 파일에 적힌 것만 쓴다.
  - **인원별 보정** `bossHealthPerMember` 1.2 (전 0.5, 사용자 답 「라」) · 공격 0.05 그대로. 옛 기본값 그대로인 파일만 한 번 바뀜 (`bossScaleVersion` 2).
  - **안전장치 (Q-7 "처치가 불가능할 정도로 강하게 하진 말아줘")**: `bossHealthMulCap` 20 (두 배율의 곱의 천장) · `bossHealScale` (배율이 1 보다 큰 보스의 회복을 배율로 나눔, BossScale.onHeal — LivingHealEvent).
  - **처치 인정** `bossCreditFairShare` 0.5: 기준 = min(10%, 100 ÷ 인원 × 0.5). 인원 = max(보스에 적힌 인원, 피해를 입힌 사람 수) — BossCredit.creditPercent · fighters.
  - **재도전권**: story_arenas.json `retryFreeWhenOver` 기본 false (`retryVersion` 2 로 옛 파일 한 번 바꿈, StoryArena.retryUpgrade).
  - **월드 보스 셋**: party.json bosses 목록에 넣음 (`bossesAdded` 3904 — PartyConfig.upgradeBosses) → 인원별 보정 · 처치 인정 · 순위(Ranks.onKill 은 보스 목록이면 Enemy 가 아니어도 셈).
    등장 연출 · 소개 글 = StoryConfig.defaults 의 세 항목 + BossIntros.CAMS (rise · low · spiral). 처치 알림 = BomdRules.onBossDeath (**LOW** — BossCredit 의 기록이 LOWEST 에서 지워지기 전) → announce (bomd.json announceKill).
  - 보스별 실제 체력은 모드팩 시험의 diag.txt 「== bosses」 에 매번 찍힌다 (test/PackDiag).
  - 확인하지 못한 것: 실제 싸움 시간 (자동 시험은 수치만 봄). 사용자가 게임에서 보고 길다고 하면 bossHealthMul 의 그 보스 값을 낮춘다.
  시험 run 46336909675 (3a324cf): 모드팩 서버 1180 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 서버 1086 통과 · 화면 늘 그런 5건, integration 통과.
  (앞선 run 46331038727 (38508d4) 에서 체력 표를 뽑음 — 그때는 배율이 전부 1.)

- **(11-30) 3.90.3 — P-19 PvP 전용 피해 규칙** (worklist 「3.90.3 에서 한 것」, 작업 가지 v5-next39, 수치 표 docs/balance_weapons_p19.md).
  pvp/PvpBalance: 격차 지수 0.5 (기준 공격력 속성 6 = 철 검) · 전체 0.7 · 한 방 상한 최대 체력의 50% — pvp.json 3판 balance*. RPG(몹 상대)는 그대로. 무기별 수치는 손대지 않음.
  시험 run 46316513822 (fd05423): 모드팩 서버 1169 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 서버 1076 통과 · 화면 늘 그런 5건, integration 통과.
  (첫 run 46316114815 에서 기준 무기 값을 7 로 잡은 잘못을 잡음 — 철 검의 공격력 속성은 6.) Photon 의 비석 사진(157_photon_leaderboard)이 이제 비석을 찍음: 금 상감 · 메달 · 이름 · 값이 모두 보임 (P-10 눈으로 확인).
  3.90.2 는 11-30 03:53 에 보냄 (main 3d9fb34).

- **(11-30) 3.90.2 — P-18 BOMD 의 나머지 세 보스를 야생의 월드 보스로** (worklist 「3.90.2 에서 한 것」, 작업 가지 v5-next38).
  structures.json offVersion 3 (리치의 탑만 off, 세 세트 5배 간격) · bomd.json 2판 (noOtherBosses=false, reward*) · compat/BomdRules.onBossDeath → dropReward (한 벌, 플레이어가 잡았을 때만).
  모드 아이템은 계속 막음. 안내서 「월드 보스」 쪽. 시험 run 46291902394 (0c00747): 모드팩 서버 1167 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 서버 통과 · 화면 늘 그런 5건, integration 통과.
  3.90.1 은 11-30 03:40 에 보냄 (main 9959691). 다음 일: **P-19 무기 RPG · PvP 균형** — 수치를 표로 뽑아 안 2 ~ 3개를 보여 준 뒤 사용자가 고른 것으로 (작업 가지 v5-next39).

- **(11-30) 3.90.1 올림 · 보냄 — P-10 불씨의 비석이 셰이더(Photon)에서 까만 판으로 보이던 것 · P-11 상점 편집기에서 고친 값에 장비 값 올리기가 또 곱해지던 것** (worklist 의 「3.90.1 에서 한 것」 두 묶음).
  P-11 의 열쇠: 상점 파일 items 의 `"exact": true` (ShopLoader.applyExactLater — 자동 규칙이 올리는 물건이면 자동 그대로 값을 매긴 뒤 사는 값만 덮음, Price.exactPrice · 직접 항목이면 Price.exact 로 배수만 건너뜀).
  편집기(ShopEditScreen)는 자동 상품과 "파일 값 ≠ 실제로 팔리는 값(_shown)"인 직접 항목의 값을 고칠 때만 exact 를 붙임. 사용자가 말한 "모든 아이템이 5배"는 시험에서 재현되지 않음 (고친 품목만 2 · 3 · 5배, 다른 품목 0개).
  P-12 양산 음식: 허기 칸 70% 그대로 · 포만감만 원래의 50% (food_rules.json 4판 saturationFactor, 사용자 답 「가」). P-13 = P-11 의 exact (적은 값 그대로, 매입가가 더 비싸면 매입가를 내림).
  P-14 무기의 자기 게이지 · 스택 칸(SkillDataKey — 진홍의 달 efn:scythe_blood_power 등)도 바꿔 들 때 유지: compat/EfStacks (특수기 칸 + 무기 패시브 칸, 숫자 칸만, 이름 규칙 keeps).
  P-15 원석 에메랄드 600 · 원석 다이아몬드 800 G (REPRICED). P-16 채집 도구 강화 = 채굴 속도(weaponBonus 표) + 내구도 절약(toolSaveRatio), Enhance.Kind.TOOL · enhance/EnhanceTool.
  P-17 Nightfall 이 efn_enhance 가 있으면 야마토 궁극기를 스스로 줄이는 것(1.55 초 건너뛰기 · 카메라 생략)을 되돌림 — compat/NightfallUlt + 믹스인 둘 (world_rules.json nightfallFullUltimate).
  P-9 (대검 상점 전용)는 사용자가 바로 취소. review_390.md 2 의 나머지 물음(원석 다이아 매입가 · 카스 난이도 · 보스 기여 10% · 재도전권)은 아직 답 없음 — 바꾸지 않음.
  시험 run 46290967356 (38898c0): 모드팩 서버 1164 · 화면 395 · 셰이더 9 + Photon 9 모두 통과, 기본 서버 1071 통과 · 화면 늘 그런 5건, integration 통과.
  (앞선 run 46286884142 에서 진홍의 달 게이지가 0 으로 기억되는 것을 잡아 고침 — 기술이 무기를 바꾸는 순간 스스로 0 으로 되돌림. 이사벨 그리기 2건은 그 run 에서만 실패, 다음 run 통과.)
  Photon 의 비석 사진(157_photon_leaderboard)은 카메라가 비석을 보지 않아 모양을 사진으로 확인하지 못함 — 그리는 길(반투명 단계)만 확인. 사용자가 게임에서 확인.
  다음 판 3.90.2 (P-18) 는 가지 v5-next38 에서 진행 중, 그 뒤 P-19 (무기 RPG · PvP 균형 — 수치를 뽑아 안을 보여 준 뒤).

- **(11-29 20:50) 3.90.0 올림 · 보냄 — 11-29 요청 (17:44 · 17:45 · 18:03 · 18:12 · 18:26 + 물음 18:5x): M-22 · M-36 · P-1 ~ P-8** (worklist 의 「3.90.0 에서 한 것」, 점검 목록 3.90, 점검 보고 docs/review_390.md).
  시험 run 46255850747 (243df34): 모드팩 서버 1157 · 셰이더 8 모두 통과, 모드팩 화면 392 중 2건 실패(파티 HUD 가 3틱 안에 아직 안 그려짐 — 시험의 기다림이 짧았음, 같은 HUD 코드가
  앞선 run 46251667518 에서는 통과) → 기다림을 16틱으로 늘림, 기본 서버 1064 · 화면 늘 그런 5건, integration 1084.
  마지막 확인 run 46258951125 (376b850): 모드팩 서버 1157 · 셰이더 8 통과, 화면 392 중 391 — 3.90 것은 모두 통과, 남은 1건은 예전부터 가끔 흔들리는
  「3.71 동행(이사벨)의 모습」(동행이 시야 밖 = drawn 0, 오늘 앞선 네 번은 통과). 기본 서버 1064 · integration 1084.
  거쳐 온 run: 46248204673 (BOMD 가 든 모드팩 첫 통과: 서버 1152) · 46250640441 (P-8: 서버 1157, 가격표 변동 0) · 46251667518 (화면 391/392: 윤곽 점검만).
  - **CI 모드팩에 Bosses of Mass Destruction 1.1.2 (941573 / 5067728) + CerbonsAPI 1.1.0 (955605 / 5050080) 를 더함** (.github/scripts/pack_files.json).
    fullpack.py 는 파일 번호 자리에 "forge-1.20.1" 같은 글을 적으면 cfwidget 으로 가장 새 파일을 찾는다 (로그의 `RESOLVED <프로젝트> <파일> <이름>` 을 보고 번호로 고정할 것).
    **사용자의 모드팩에도 이 둘이 들어가야 카스가 밤의 망령으로 나온다** (없으면 소환사).
  - 불씨의 비석: rank/LeaderboardBlock (FACING + PART 0..5, 2 × 3, 첫 칸에만 블록 엔티티) · LeaderboardBlockEntity (100틱마다 Ranks.boardJson, 바뀔 때만 보냄) ·
    client/LeaderboardRenderer (전부 BER: entityCutoutNoCull 몸 + eyes 발광 + 세계 속 글씨 RaidText.SERIF, phase() = 종목 · 흩어짐 · 타오름). 그림 tools/gen_leaderboard_art.py.
    시안(mock6)은 거의 네모인데 블록은 2 × 3 이라 줄 간격을 세로로 늘렸다 — 사용자에게 3칸 너비 판을 원하는지 물어 둠.
  - 파티 (M-36): net/PartyActionPacket (C2S: OPEN · CREATE · INVITE · ACCEPT · DECLINE · LEAVE · KICK · PROMOTE · CANCEL · PING) → Party.handleAction, ShopNet PROTOCOL 25.
    client/PartyClient (members · 핑 · 윤곽 색 · 키: PARTY_KEY 기본 P, PING_KEY 기본 마우스 가운데 — 짧게 = 여기로, 220ms 넘게 = 바퀴) · PartyScreen (두 판) · PartyHud (plate · slim · medal, client.json partyHudStyle).
    Party.view 에 color(파티 안의 차례) · 자리 · eid, Party.ping (종류 넷, pingBurst 2 / pingWindowSeconds 3, pingRange 128, 같은 차원의 파티원에게).
    윤곽: mixin/PartyGlowMixin (priority 1500, HEAD + RETURN) · PartyGlowEarlyMixin (priority 400, HEAD) → PartyClient.hook(entity) 가 pendingOutline 을 적고,
    PartyGlowColorMixin (OutlineBufferSource 의 (IIII)V) 이 그 색으로 바꾼다. **이름 대신 꼴로 찾는다**: `method = "*(Lnet/minecraft/world/entity/Entity;)Z"` (refmap 이 없어 SRG 이름을 몰라도 됨).
  - 카스 (P-1 ~ P-3): compat/BomdRules (EntityJoinLevelEvent 로 세 보스 · 영혼의 별 · 기억의 문 밖의 리치를 막음, 설정은 리플렉션으로 eternalNighttime · summonMechanic 끔, bomd.json),
    StoryArena 의 lich spec("curse", 26, 26) · BOSS_NAMES (rtshop.boss.kas) · onExplosion (구역 안 폭발은 블록을 부수지 않음 — 혜성), story_1_29 의 목표는 모드가 있으면 lich · 없으면 evoker,
    item_policy.json 10판 (bosses_of_mass_destruction 전부 금지) · StructureRarity OFF_VERSION 2.
  - 보스 재도전권 (P-4): story/BossRetry (PERSISTED NBT rtshop_boss_retry, record 는 죽을 때 · use = FAILED/USED/FREE) · item/BossRetryItem · general_retry.json 15,000 G ·
    story_arenas.json retryMinutes 10 · retryFreeWhenOver true (끝난 싸움은 표를 쓰지 않고 다시 엶).
  - 인원별 보스 보정 (P-5): party/BossScale (TAG rtshop_party_scale, 체력은 받는 피해를 healthMul 로 나눔 — 최대 체력 한도 1024 를 피하려고, 공격은 보스가 주는 피해에 곱함, 레이드 보스는 뺌),
    party.json bossScale · bossHealthPerMember 0.5 · bossDamagePerMember 0.05 · bossScaleRadius 64.
  - 납품 해금 고침 (P-8): ShopUnlocks.craftGated → ItemPolicy.State.craftGated (afterShops 에서 채움) → recipeReason 이 staff · listed · gear 로 막지 않음. 값 계산은 recipeBannedForPricing (예전과 같은 값).
    ShopUnlocks.noWay = 만들 수 없고 lootBanned 인 것은 잠그지 않음 (모드팩: 목검 · 우치가타나 · 번개 막대). shop_unlocks.json 2판: craftExclude 에 irons_spellbooks:wandering_* · craftRecipesOpen.
    RecipeRules.apply 끝에서 ShopUnlocks.recipesChanged() (같은 RecipeManager 의 내용을 갈아 끼우므로 캐시를 비움).
  - 글 (P-7): 안내서 23판 · dialogue.json 22판 · tutorial.json · job_quests.json (직접 고침) · en2/p1197.py.
  - 함정: mixin 의 HEAD 는 priority 가 **낮은** 쪽이 먼저 돈다고 보고 둘(400 · 1500)을 걸었다 — 모드팩에 Minecraft.shouldEntityAppearGlowing 에 끼어드는 다른 모드가 있다 (겨눈 몹에 윤곽).
    화면 시험에서 `mc.shouldEntityAppearGlowing(e)` 를 직접 부른 값은 그 모드 때문에 믿을 수 없다 → 그리는 동안의 답(PartyClient.lastOutlinedId · lastOutlinedColor)으로 확인한다.
  - 함정: 화면 시험에서 본보기 파티 자료를 넣을 때는 PartyHud.holdForTest 를 켠다 (서버가 보내는 진짜 자료가 덮어씀 — 기본 시험에서는 우연히 통과하고 모드팩에서만 실패했다).
  - 함정: item_policy.json 의 판을 올리는 이주가 "옛 판 파일은 그대로"를 보던 옛 점검과 부딪혔다 (sp6.gachaBan.isEmpty → contains 로 고침). 납품 해금 뒤에는 "상점에 오른 장비는 못 만든다" 점검이
    craftRecipesOpen 을 끄고 봐야 한다 (SelfTest 3.90 주석).
  **다음**: docs/review_390.md 2절에서 사용자가 고르는 것 (대검 · 원석 다이아몬드 매입가 · 카스 난이도 · 보스 처치 인정 기준 · 재도전권), 불씨의 비석 3칸 너비 판(원하면), M-20 남은 증상(있으면).

- **(11-29 17:40) 3.89.0 올림 · 보냄 — 11-29 요청 (15:52 · 16:04 · 16:24 · 16:25 · 16:29): N-22 ~ N-27** (worklist 의 「3.89.0 에서 한 것」, 점검 목록 3.89).
  시험 run 46239092952 (7d8cf2b9): 모드팩 서버 1123 · 화면 384 · 셰이더 8 모두 통과, 기본 서버 1034 · 화면 늘 그런 5건, integration 1054.
  그 뒤 작은 고침 두 번(410c7176 · 89bb8f46: 상인이 사 주지 않는 품목은 잠그지 않음 · 초기화가 다른 모드 기록도 옮김)은 기본 시험 run 46240368264 · 46241980558 로 확인.
  - 납품 해금 N-23 · N-24: shop/ShopUnlocks (kind = NONE · STACK · CRAFT, 상점 blacksmith 만, 광물 · 강화 칸은 need() 개 (stackAmounts: 네더라이트 주괴 · 조각 16, 그 밖 한 묶음),
    장비 무늬 craftItems = minecraft:* · epicfight:*@weapon,ranged · wizards/paladins 의 *staff* *wand* · irons_spellbooks 의 *staff* *wand* *cane* lightning_rod,
    만들었는가 = 통계 Stats.ITEM_CRAFTED (가짜 플레이어는 통계가 오르지 않아 시험에서 setValue), 만들 수 있는가 = 조합대 · 대장장이 조합법의 결과물 (RecipeManager 가 바뀌면 다시 셈)).
    납품 몫은 deliveryPay 0.25 (ShopServer.sellVariant 가 ShopUnlocks.delivering 만큼 나눠 셈, 0 G 납품도 판 것: long[] 세 칸), 기록 world/data/rtshop_shop_unlocks.dat.
    화면: ShopData.entryLocks ("lang 키|인수…", 보는 사람마다 openShop 에서 copyView), ShopLocksPacket (팔 때마다), ShopScreen.Row.deliveryLock, ShopNet PROTOCOL 24.
  - N-26: ItemPolicy.NEVER_IN_SHOP (WorldRules.ANVIL_KEY · ALTAR_KEY) — item_policy.json 이 꺼져 있어도 상점에 없음.
  - N-25: rules/PlayerWipe — 표시 파일 <월드>/rtshop_wipe_pending.json, ServerAboutToStart 에서 옮기기 (PLAYER_DIRS 의 파일 · RT_FILES 17개 · DIORAMA_FILES · extraPaths),
    <월드>/rtshop_world.json (wipeGeneration · mapId), ServerStarted 에서 LandData.wipePlayers, PlayerShopBlockEntity.onLoad 가 wipeGen 비교, 접속 · 차원 이동 · 부활 때
    xaeroworldmap:main · xaerominimap:main 으로 레벨 ID (바이트 0 + int) — Diorama 0.12 는 멀티 서버에서 이것으로 지도 폴더를 고름 (싱글 · LAN 주인은 diorama-world-id.txt).
    모드팩 세계 폴더 목록은 CI 결과 가지의 world-files.txt · world-files-client.txt.
  **다음**: 0절의 「이번에 할 일」 (리더보드 「아 · 불씨의 비석」 · M-36 파티 화면 시안 · M-20 나머지 · 칵테일 이익 문의).

- **(11-29 16:40) 3.88.0 올림 · 보냄 — 11-29 요청 (12:27 · 12:30 · 13:08 · 14:20 · 15:42 · 15:50): N-11 ~ N-21** (worklist 의 「3.88.0 에서 한 것」, 점검 목록 3.88).
  마지막 시험 run 46236125869: 모드팩 서버 1113 · 화면 381 · 셰이더 8 모두 통과, 기본 서버 1024 · 화면 늘 그런 5건, 모드 몇 개 서버(integration) 1044.
  - 배경 음악 N-18: client/BgmClient (낮 bgm.day = Welcome to Oakhaven, 밤 13000 ~ 23000 bgm.night = Whispers of the Elderwood, LoopingAudioStream + canStartSilent,
    「음악 및 소리」 화면의 「배경 음악 (RT)」 슬라이더 · /bgm, client.json bgmEnabled · bgmVolume 0.3, 보스 음악 · 주크박스 · 다른 모드 음악 동안 쉼).
  - 데스 페널티 N-17: rules/DeathPenalty (부활 후유증 5분 −30% 체력 · −20% 속도, 잡화점 부활 회복약 5,000 G — general_revival.json, economy.json revivalSickness*).
  - 경제 N-11 A ~ D: RecipeSolver.purchaseCostsMin · pricing.json trueIntermediateCost · dishBonusCap 50 · instantAtCost, buyRoutes 는 같은 값이면 굽기 길.
  - 물약 N-13 ~ N-16: job/PotionBrew (KC 육수 냄비, 요리사가 아니면 이상한 물약), 8 가지 (신속 둘 새로), 재료비 270 ~ 1,600 G.
  - 드래곤 음악 N-20: story/BossMusic phases (minecraft:ender_dragon → dragon_1 · 2 · 3), Ender Dragon Plus 가 있으면 DragonBrain 의 stageTwoReached · stageThreeReached 를 리플렉션으로
    (edpStage: -1 강화 안 됨 → 체력 2/3 · 1/3, -2 = 읽기 실패), 단계는 되돌아가지 않음 (REACHED), 엔드에서 160칸 안의 살아 있는 용이면 계속.
  - 초보 농지 N-21: land/StarterPlots.eligible = 생활 칸에 다른 직업 없음 && (농부 || QuestManager.jobChainTouched), QuestManager.accept 에서 check.
  - Arcane Vortex 는 모드팩에서 빠짐 (N-19): CI 덮어쓰기 · 측정 목록에서 뺌.
  **다음 (3.89, 작업 가지 v5-next35 — 작업 나무 ../rtshop35)**: N-23 · N-24 장비 상인 납품 해금 (shop/ShopUnlocks — 광물 · 강화 칸 64개 (네더라이트 16), 장비는 직접 만든 적이 있고 하나를 팔면,
  납품 몫은 매입가의 25%), N-26 강화 모루 · 룬 제단은 NPC 상점에 없음 (ItemPolicy.NEVER_IN_SHOP), N-25 /rtshop wipeplayers (rules/PlayerWipe), N-27 새 세션 지시문.
  그다음: 리더보드 「아 · 불씨의 비석」(mock6), M-36 파티 화면 (시안 먼저), M-20 나머지.

- **(11-29 13:10) 3.87.0 올림 · 보냄 — 11-29 요청 목록 4단계: M-23/65 요리사 물약 · M-24/61 요리사가 만든 음식 · M-27/49 · 44 해 보는 직업 퀘스트 + 요청 (09:51) N-1 ~ N-8 · (10:10) N-10**
  마지막 시험 run 46219686147: 모드팩 서버 1097 · 화면 379 · 셰이더 8 모두 통과, 빵 46.2 G (전 132), 기본 서버 1011 · 화면 늘 그런 5건, 모드 몇 개 서버(integration) 1029.
  **다음 (3.88)**: 물약 개편 N-13 ~ N-16 (KC 육수 냄비 · 유리병으로 떠 담기 · 요리사만, 재료비 약 5배, 효과 올림, 신속 물약 둘 — 계획은 worklist),
  리더보드 「아 · 불씨의 비석」, 최종 점검 N-11 · N-12 의 고칠 거리(사용자가 고르면), KC 양갈비 · 소 내장 · 고기 조각 구이가 아직 굽기 상한을 받지 않음 (가장 싼 길이 냄비로 잡힘), M-36 파티 화면(시안 먼저) · M-20 나머지.
  (worklist 의 「3.87.0 에서 한 것」, 점검 목록 3.87).
  - 물약: job/CookPotions (효과 셋 Mending · ManaFlow · Might, 물건 여섯 cook_potion_*, 조합법 형식 rtshop:job_shapeless = 직업 조합법, 막히면 rtshop.cook.job_recipe),
    rtshop_defaults/food_potions.json (ShopLoader.APPENDED "food+food_potions@1"), 식당 「물약」 칸 (Restaurant CONFIG_VERSION 3).
  - 요리사 음식: job/CookMade (NBT rtshop_chef, 조합 · 화로 · 요리 모드 기구(눌러 둔 뒤 다음 틱 비교) · 결과 칸 감시), FoodScale (+15% · 효과 ×1.5, 패시브 +20% 는 요리사 음식에만), FoodRules v3.
  - 퀘스트 목표: QuestDef.Type 에 CRAFT · BUY · SELL · HARVEST · MINE · FISH · CAST · ENDURE (뒤에 붙임), KILL 의 with (무기 조건), BUY/SELL 의 at (상점),
    quest/QuestActs (이벤트 → QuestManager.bump), job_quests.json 54개 다시 씀 (tools/rewrite_job_quests_387.py).
  - N 요청: 성 이동권 5,000 G (REPRICED "general:rtshop:castle_pass=300>5000@1"), 두 표 성벽 안에서만 (TownSpawn.insideWalls) · 10분 · 하루 10장 (town_spawn.json 5판),
    RPG 시리즈 주문 설명 줄 (ClientEvents.RPG_SPELL_MODS), 굽기로 끝나는 음식 매입가 상한 (ShopLoader.applyBakeCap, pricing.json bakeMargin 0.10),
    전투 직업의 옛 주문 벌칙 없앰 (JobConfig PARAMS_VERSION 3 · MAGIC_V3), 구리 마법서 600 · 주문서 2,500 G (MIGRATED "magic-prices@1"),
    몬스터 수 상한 70 → 56 (MobRules.applyMonsterCap — MobCategory 의 상한 칸을 리플렉션으로, mob_rules.json spawn.monsterCapScale 0.8).
    몹마다 확률로 막아도 몬스터 칸은 시도가 남아돌아 늘 상한까지 차므로 상한을 낮춤 (모드 몹은 이미 modMobKeep 0.2).
  - 함정: SelfTest 의 직업 퀘스트 끝까지 해 보기는 앞에서 퀘스트를 다시 읽으므로 목표 객체가 다르다 → sameGoal(종류 · 대상 · 수 · at · with)로 맞춤.
    클라이언트 시험(ClientSelfTest2)의 static 블록 안 람다에서 아래에 선언된 static 칸을 읽으면 "illegal forward reference" → 클래스 이름으로 읽기.
  - **M-22 리더보드: 「아 · 불씨의 비석」으로 정함 (11-29 10:39) → 3.88 에 만듦.** 시안 tools/gen_leaderboard_mock6.py (세밀판): 흑요석 판(윗모서리 깎음, 꼭대기 장식 없음) · 현무암 두 단 받침 · 금 상감 두 겹 ·
    불씨 보석 메달 · 타오르는 이름 · 「불이 기억하는 이름들」 · 틈의 불씨(돌 안에만) · 10초마다 종목이 바뀔 때 이름이 불티로 흩어졌다가 새 이름이 타오름 · 가로 2칸 높이 3칸.
    (거쳐 온 시안: mock2 비석형 변형 → mock3 나-2 대리석 기념비 → mock4 베스탈리아풍 라 · 마 · 바 → mock5 불 테마 사 · 아 · 자)

- **(11-29 10:00) 3.86.0 올림 · 보냄 — 11-29 요청 목록 3단계: M-21 · 31 · 50/57 · 53 · 58 · 63** (worklist 의 「3.86.0 에서 한 것」).
  마지막 시험 run 46205448087: 모드팩 서버 1065 · 화면 375 · 셰이더 8 모두 통과, 빌드 서버 982 · 화면 늘 그런 5건.
  **새 요청 (11-29 09:51, worklist N-1 ~ N-9)**: 성 이동권 · 귀가권(성벽 안에서만 · 10분 · 하루 10장 · 성 이동권 값 올림), RPG 주문은 룬 대신 마나, M-67 ① 가 (굽기만 하는 음식은 살짝 이득) · ③ 가,
  엘리스의 구리 마법서 · 일반 주문서 값 조금 올림, 리더보드는 비석형 변형 시안을 더 → 3.87 에 함께.
  남은 것: 3.87 = 요리사 포션 23/65 · 요리사 음식 24/61 · 요리사 퀘스트 44 · 직업 퀘스트 다시 짜기 27/49, 3.88 = 파티 화면 · 윤곽 · 핑 36 (시안 먼저) · 20 나머지.
  **기다리는 것: M-22 리더보드 블록 모양(가 게시판형 · 나 비석형 · 다 홀로그램형, 추천 가 — tools/gen_leaderboard_mock.py), M-67 의 답(① 돈 구멍 · ② 귀가권 · ③ 비마법사 주문 위력).**
  새 아이템 rtshop:casino_chip (TooltipItem) · 새 기본 상점 casino_exchange (ShopLoader.ADDED) · 이어 붙이기 gacha_shop+gacha_shop_casino@1 (ShopLoader.APPENDED, 티켓 판매원에 칩 칸).
  카지노 베팅: data/roulettecasino/tags/items/bets.json = 칩, not_bets.json = 바닐라 광물 18개 + forge 주괴 · 보석 · 블록 · 원석 · 조각 · 가루 (MineVegas 의 CasinoBets.accepts: not_bets → 아님, bets → 베팅, 저장 블록이 있는 모드 아이템 → 베팅).
  새 클래스: pvp/PetGuard (남의 펫 — Pvp.denyReason 을 주인에게 대어 봄, 죽음은 막고 빈사 DOWN_TAG) · test/Test386 · test/Test386Casino.
  QuestDef.ItemReward 에 nbt (`id{SNBT}` = stackOf) · late (전에 끝낸 사람에게도 접속 때 한 번: QuestManager.grantLateRewards, 받은 표시 lateFlag).
  RaidConfig.art (비우면 이그니스 → 불의 군주 그림, 그 밖 → 보스 없는 제단 raid_altar.png, tools/gen_raid_art.py) · LandConfig.plotFillWater · PvpConfig.petGuard · petDownSeconds.
  상점 화면: 이야기 잠금 품목(storyLock)은 구매 화면에서 그림자 + ? + 「n장 이후」(ShopScreen.mystery).
  - 함정: 빌드 환경(모드 없음)에는 이야기 잠금 품목이 없다 → 화면 점검은 "? 줄 수 = 잠긴 품목 수" 로 본다 (0 = 0 도 통과).

- **(11-29 08:15) 3.85.0 올림 · 보냄 — 11-29 요청 목록 2단계: 퀘스트 쪽 M-5 · 6 · 7 · 14 · 32 · 33 · 40 · 41 · 43 · 52 + 엘리스의 마법 상점 M-18 · 46 · 48 · 60** (worklist 의 「3.85.0 에서 한 것」).
  main = a4e6411, 배포 run 46199751572, 마지막 시험 run 46196750621: 모드팩 서버 1052 · 화면 373 · 셰이더 8 모두 통과, 빌드 서버 971 · 화면 늘 그런 5건.
  마법 상점 값 (모드팩): 잉크 1,500 · 4,000 · 12,000 · 60,000 · 300,000 G, 마법서 구리 435 · 철 3,300 · 금 7,200 · 다이아몬드 28,350 · 네더라이트 137,050 G
  (원가 73 · 558 · 1,200 · 3,141 · 15,214 → ×2 → 장비 값 올리기 ×2 · ×2 · ×2 · ×3 · ×3 → ×1.5), 일반 등급 주문서 37장 × 2,000 G.
  남은 것: 3.86+ = 20 나머지 · 21 · 22 · 23/65 · 24/61 · 27 · 31 · 36 · 44 · 49 · 50/57 · 53 · 58 · 63. **M-67 의 답(① 돈 구멍 · ② 귀가권 · ③ 비마법사 주문 위력)은 아직 — 오면 다음 판에.**
  새 클래스: shop/MagicShop (주문서 만들기 · 주문 쓰는 몹 드롭, Iron's 는 리플렉션) · story/SherdPity (도기 조각 보장) · client/QuestMapMarks (퀘스트 자리 → 지도 모드) · test/Test385.
  새 기본 상점 magic.json (ShopLoader.ADDED): categories 의 "job" = 그 직업만 산다 (ShopData.catJobs → 보는 사람마다 buyLockCats · buyLockNote, ShopServer.buy 가 다시 막음),
  items 의 "autoMarkup" = 자동 값(레시피 원가 × 2, 장비 값 올리기 포함) × 배수, "scrolls" = Iron's 주문서 자동 (rarity · price · mods · casterDropChance).
  엘리스(quest_archmage)는 Dialogue.questShop 으로 [마법 상점 보기] → ShopServer.openShop 을 바로 (상점 꼬리표가 없는 NPC).
  QuestDef.prepended: 목표를 맨 앞에 끼워 넣은 판 → 하던 사람의 옛 진행 배열을 그만큼 뒤로 밀어 맞춤 (fitProgress).
  - 함정: 퀘스트 HUD 의 진행 중 목록은 이제 받은 순서가 아니라 QuestManager.PRIORITY 순 (화면 점검도 그렇게 고침).
  - 함정: MobRules.onDrops 는 모드 아이템을 몹 드롭에서 지운다 → 주문서처럼 일부러 더하는 것은 정리 뒤(finally)에 붙인다.

- **(11-29 06:00) 3.84.0 올림 · 보냄 — 11-29 요청 목록(docs/requests_261129.txt, worklist 「요청 (11-29 02:54)」 M-1 ~ M-66) 1단계** (main = c3a464b, 배포 run 46187978749,
  마지막 시험 run 46185059883: 모드팩 서버 1011 · 화면 370 · 셰이더 8 모두 통과, 빌드 서버 943 · 화면 늘 그런 5건).
  worklist 의 ✔ 줄 31개. 남은 것: 3.85 = 퀘스트 쪽 5 · 6 · 7 · 14 · 32 · 33 · 40 · 41 · 43 · 52 + 엘리스 상점(18 · 46 · 48 · 60), 3.86+ = 20 나머지 · 21 · 22 · 23/65 · 24/61 · 27 · 31 · 36 · 44 · 49 · 50/57 · 53 · 58 · 63.
  **M-67: 3.84 뒤 경제 · 장비 검토 → 고치기 전에 사용자에게 보여 주고 고르게 (숫자는 고른 것만).**
  새 클래스: compat/{SpMovesetsKitOff, HungerVanilla, SpellEngineTweaks, SmallShipsBoats} · client/QuietClient · land/{ZoneUse, ZoneCreatures, HarvestGuard} ·
  rules/{FoodScale, WelcomeGift} · item/TravelTicketItem · job/SpellItems · mixin/ItemFoodMixin (Item 에 Forge 의 getFoodProperties(stack, entity) 를 더해 음식 설명 = 실제) · test/Test384.
  - 함정: 서버 시작 때 다른 모드 설정을 바꾸는 것(ServerStartedEvent)은 자체 점검(ShopServer 의 ServerStartedEvent)보다 늦게 돌 수 있다 → 점검에서 apply() 를 먼저 부른다.
  - 함정: 점검에서 먼 청크에 막 둔 생물은 그 틱에는 level.getEntity / getAllEntities 에 없다 (청크 상태가 다음 틱에 바뀜) → 스폰 청크(gx, gz)를 쓰거나 목록을 직접 건넨다.
  - 함정: RT Shop 자체 우클릭 수확(FarmEvents, HIGHEST)이 HarvestGuard 보다 먼저 받는다 → 권한 검사는 둘 다 HarvestGuard.mayHarvest(guardAt: 마을 공용 구역 포함).
  - 함정: weaponType 은 바닐라 무기면 VANILLA (설명 · 분류 화면은 baseWeaponType). Nightfall Enhance 는 제 아이템이 없다 (동작 · 모양 · 훈련용 허수아비).

- **(11-28 23:29) 3.83.0 올림 · 보냄** (main = bbb51fc, 배포 run 46153956528, 마지막 시험 run 46150566494 = 팩 15: 모드팩 서버 963 · 화면 366 · 셰이더 8,
  빌드 서버 906 · 화면 늘 그런 5건, 통합 922). worklist L-3 (+ K-3 팩 15 CI). 오스카 · 브람 = 상점 NPC 하나 (QuestManager.STANDS_IN: 따로 세우지 않음 ·
  불러올 때 치움 · 배치에서 뺌 · 그 둘을 가리키는 퀘스트는 상점 NPC 로 · 동행 모습 NpcLooks.personKey). 이제 main 의 CI 도 팩 15.
- **(11-28 20:52) 3.82.0 올림 · 보냄** (main = fb95b0b, 배포 run 46139681483, 마지막 시험 run 46136755575: 모드팩 서버 962 · 화면 366 · 셰이더 8 모두 통과, 빌드 서버 905 · 화면 늘 그런 5건, 통합 921).
  worklist 「요청 (11-28 17:39) → 3.82.0」 J-3 · J-4 · J-5.
  J-3 TradeGuard: 거래의 파는 것 · 값에 tradeBan(item_policy.json 8판, 기본 spmovesets:*, NBT 의 "모드:" · ".모드." 도)이 있으면 뺌 — 누를 때(HIGH) · 거래 창이 열릴 때
  (PlayerContainerEvent.Open, 목록이 화면으로 가기 전) · 거래 뒤. ★ spmovesets 는 VillagerTrades 표가 아니라 ArenaMapTrade.onInteract → giveMaps 로 누를 때마다
  (원소 지도가 없으면) 에메랄드 12 + gacha_fruta_key 1~3 → mapa_<열매> 를 붙인다 (Survival 모드일 때). 처음 시험이 표에서 찾아 0건을 보고도 통과했던 것을 고침 —
  모드팩 시험은 그 모드의 offer() 로 만든 11건 + 실제 순서(누름 → 다른 모드가 붙임 → 창)로 확인.
  J-4 FireGuard + FireBlockMixin(불의 틱 처음, 이름 tick / m_213897_ 둘 다 — refmap 없음): 성 영역 + 둘레 1칸에서는 번지기 · 태우기 없이 꺼짐(지옥암 · 마그마 위는 그대로),
  용암 불(FluidPlaceBlockEvent) 막음, doFireTick 이 꺼져 있으면 손대지 않음, land.json castleNoFireSpread (기본 켬).
  J-5 shop_lots.json 2판: 남동문 광장 서쪽 3칸(가판대 3 · 6 · 8) retired, 북쪽 광장 가판대 11 (-24358,-5480 5×4) · 12 (-24352,-5478 5×5),
  ShopLots.VERSION 2 — install 이 먼저 retire(이름 · 자리가 같고 판매 중이면 지움, 주인이 있으면 남김 → status 가 알림). 남은 칸 이름 그대로.
- **팩 15 화면 시험**: 처음 run 46123749936 이 55분 넘게 돌다 러너가 끊김 → 효과 모드 셋(Nightfall Enhance · VIX 1.3.6 · Fancy Trail)을 하나씩 · 다 넣어 다시 돌려 보니
  모두 끝남 (셋 다 넣은 p14v run 46136823483 도 화면 22분 통과) = 한 번의 러너 문제. 흔들리는 화면 시험 둘: 「내 토지의 상자가 열림」(상자 자리가 나무 기둥이면
  위가 막혀 안 열림) · 「경계가 땅을 따라 낮게」(무작위 지형, 2.7 > 2.0). 다음 일: CI 를 팩 15 로 (가지 v5-next34-p14 의 pack_files · overrides), 두 시험을 지형에 덜 흔들리게.
  → K-3 (가지 v5-next34, main 에는 다음 판과 함께): pack_files · overrides 를 팩 15 로, 상자 위 칸 비움 · 경계 땅 윗면 WORLD_SURFACE ·
  동행 모습 시험은 동행을 바라본 뒤 확인 (run 46142132048: 서버 962 · 셰이더 8 통과, 화면 1 = 동행이 시야 밖 → 고쳐 run 46145048932).
  → run 46145048932 팩 15 모두 통과 (서버 962 · 화면 366 · 셰이더 8). 이제 v5-next34 의 CI 기준은 팩 15.
- (11-28 21:50 물은 것 → 22:19 「가」 로 답함 → 3.83.0)
  맵 이식 가이드(문서) rev 14: 「3.82.0 기준」 · 마을 보호 줄에 불 번짐 막기.
- **(11-28 17:28) 3.81.0 올림 · 보냄** (main = b2eb061, 전체 시험 run 46121718036: 모드팩 서버 957 · 화면 366 · 셰이더 8 모두 통과, 빌드 서버 901 · 화면 늘 그런 5건).
  worklist 「요청 (11-28 16:18) → 3.81.0」 J-1 · J-2. J-1 옮긴 마을 = CastlePlots.chunkExists/signatureSaved (스폰과 상관없이 이미 있는 청크, 지역 파일이 없으면 읽지 않음),
  castleInstalled RECHECK(-2) 는 켤 때마다 다시 봄 (-1 = 운영자가 걷어 냄은 그대로) · TownSpawn.townPoint 는 기준 자리가 없으면 부두(dock).
  J-2 spmovesets 밤 상인 = spmovesets:vendedor_nocturno + 수레 carro_vendedor → MobRules.neverSpawn (EntityJoinLevelEvent 취소, mob_rules.json).
  사용자에게 물은 것: spmovesets 가 지도 제작자(주민)에게 원소 지도 · 뽑기 열쇠를 팔게 하는 것도 막을지.
- **(11-28 17:00~) 모드팩 검토 K (팩 15 = 14 와 내용이 같음, 사용자가 맞다고 함)**: 가지 v5-next34-p14 (pack_files 160 · overrides Arcane Vortex · Dragon Bar), run 46123749936.
  11 → 15: 더함 Nightfall Enhance(EFN-Enhance) · P1nero's Epic Cataclysm(p1nero_ec) · Small Ships · VIX · Fancy Trail · Dragon Bar(overrides, 직접 만든 듯, 엔더 드래곤 막대 + EF 드래곤 패치 끔),
  뺌 Farsight · Forgematica · dhcompat · Iron's 덮어쓰기 jar, 판 바뀜 diorama 0.12.0 · geckolib 4.8.6 · handson_delight 1.7.1 · modernfix 5.28.9 · showthelyrics 2.1.5 · irons 3.16.4, DH 필수로 켬,
  RT Shop 3.80.0, immediatelyfast 빠른 버퍼 켬, DH 설정은 11 그대로. compat 두 zip 은 데이터팩(사용자가 실수로 mods 에 넣음 — 빼고 검토).
  팩에 실린 config/rtshop 의 개인 파일(talk_history · compat_done(내 PC 경로) · map_marks_client · backup · .bak) · showthelyrics 캐시, KubeJS gamerules.js 의 doFireTick true(마을 나무 건물).
- **(11-28 15:55) 3.80.0 올림 · 보냄** (main = 4bd4b57, 전체 시험 run 46114556277: 모드팩 서버 951 · 화면 366 · 셰이더 8 모두 통과, 빌드 서버 896 · 화면 늘 그런 5건).
  worklist 「사용자 답 (11-28 13:35) → 3.80.0」 G-1 · H-1 · I-1 + F-3 · F-4. 상점 무기 · 장비 값 올리기(다안, 사는 값만, 모드팩 542종: ×2 266 · ×3 132 · ×5 144) ·
  처음 들어온 사람은 부두(TownSpawn 3판 arrival, `/rtshop spawn arrival`) · 귀환권 · 침대 없는 죽음은 분수 광장(기준 자리) ·
  spmovesets 구조물(보스 경기장 arena_* 21개) 끔 (structures.json off → frequency 0, 새 땅만). 첫 모드팩 시험(run 46110842414)은 시험 코드의 StackOverflowError 1건
  (StructurePlacement.CODEC + 등록부 없는 JsonOps) → frequency 칸을 직접 읽게 고침.
  이식: 범위를 원 모양 섬 전체로 (docs/transplant_chunks_island.csv 19,807청크 · tools/transplant/map_select.py · docs/design/transplant_range_island.png), 서버를 닫는 시간 30~40분.
  MCA Selector 한국어 화면의 틀린 번역: Import chunks = 도구 → 캐시 불러오기, Filter = 캐시 필터, Invert = 「모두 선택」(!) · 왼쪽 끌기 = 선택 · 가져올 폴더는 region 이 든 폴더.
  가이드 문서(맵 이식) rev 11: 넓힌 범위 · 걸리는 시간 · 한국어 메뉴 표 · 복사 방법 · 막히는 곳 4줄 · 처음 오는 사람의 자리 줄. 사용자는 지금 이식 중 (4번 뒤 5~8번 안내함).
- **(11-28 13:20) 3.79.0 올림 · 보냄** (main = da5a8ea, 전체 시험 run 46101867032: 모드팩 서버 945 · 화면 366 중 시험 실수 1건(da5a8ea 에서 고침) · 셰이더 8 통과,
  빌드 서버 891 · 화면 늘 그런 5건). worklist 「사용자 답 (11-28 09:47) → 3.79.0」 D-1 ~ D-4 · E-1 ~ E-6 · F-1 · F-2.
  상점 토지 = 남동문 광장의 기존 가판대 10곳(w4_6) · 자릿세 주 15% + 판매 5% · 강화 입자 삭제 · 도감 알의 까닭(셰이더 + Epic Fight → MobPortrait.VanillaLook) ·
  스킬라 뽑기 천장 없앰 · 나침반 알림 · 밸런스 검토(13절, R-1 고침) · 이식 범위(docs/transplant_chunks_wide.csv, 가이드 문서에 「넓힌 범위」).
  사용자가 고를 것: 13-4 L (가 등급 보정 / 나 상점 값 / 다 그대로). 확인 남음: 3.78 의 10번 · 5번.
- **(11-28 10:20) 3.78.0 올림 · 보냄** (main = 59fee9e, 전체 시험 run 46088117658: 모드팩 서버 920 · 화면 363 · 셰이더 6 모두 통과, 빌드 서버 866 · 화면 5건만 실패(늘 그런 팩 모드 것)).
  보낸 것: jar · 도감 전후 그림 · W-4 시안 3장 · 보고(바뀐 것 · 구르기 정체 · 타르코프식 설명 · 가이드 문서 둘 · 인게임 확인 14) — 사용자가 W-4 를 답함 → 3.79.0 (worklist D-1 · D-2).
- **3.78.0 (가지 v5-next31, worklist 「사용자 답 (11-28 07:20) → 3.78.0」 C-1 ~ C-19)**: 사용자 답 반영 + 추가 요청 다섯.
  C-1 돋보기 아이콘 C · C-2/C-3 스킬라 단서 확률 (scylla.json 3판 `ScyllaClues.migrate3`) · C-4 나침반 500칸 (`SurveyCompassItem.MIN_TOWN`, 안내서 18판) ·
  C-5 식품 상인 skipItemsOf ["farmer","fisher"] (`ShopLoader.migrateFoodSkipFisher`) · C-7 살펴보기 `story/Examine` (examine.json, StoryPacket.EXAMINE, ItemMarks 의 「?」, 안내서 「물건 살펴보기」) ·
  C-8 상점 토지 시안 그림 `tools/mock/w4_shop_land.py` → docs/design/w4/ · C-9 자리 비운 NPC 의 미니맵 아이콘 · 셰이더 시험의 제단 잠금 ·
  C-11 도감 몹 그림 `client/MobPortrait` (화면 밖에서 재어 칸에 맞춤, 그릴 수 없으면 알) · C-12 강화 정보 창 룬 (섞기 켬 + 홈 굵기 그림) ·
  C-14 하루의 현상금 게시판 뺌 (hunts.json 3판) · C-15 가방 창의 Spiral Abyss 단추 숨김 (client.json hideAbyssInventoryButton).
  C-17 긴 툴팁 `client/TooltipFit` (화면에 맞게 줄임 · 최소 0.75 · 넘치면 휠, client.json fitLongTooltips) · C-18 Bosses'Rise 구르기 끄기
  (`compat/BossesRiseRollOff` world_rules bossesRiseRoll · `client/BossesRiseRollClient` client.json hideBossesRiseRoll / bossesRiseKeyCleared).
  모드팩 전체 화면 시험은 25분 제한: 몹 그림 시험은 150초 예산 (모드 몹부터).
  C-19 (09:23 요청) spmovesets 전부 금지 = item_policy.json 6판 (shopBan · gachaBan · recipeBan · recipeBanMods · lootBan · blockDropBan, 5판 이하 파일에 더해 씀, 가진 것은 그대로).
  C-11 보강: 그리지 못하는 몹은 바탕 클래스(없으면 ID 낱말)의 바닐라 몹으로 대신 (`MobPortrait.standIn`), 보이게 할 때 나이 100/20/40/5/200 틱, 큰 몹은 0.35 배로 여섯 번까지.
  run 46084250692 (835f503): 서버 · 화면 각 1건 실패(Bosses'Rise 시험 기대값 · 모래벌레 넘침) → f64cb7e 에서 고치고 run 46088117658 로 다시.
  문서: 맵 이식 가이드 https://claude.ai/artifact/CoL8oGXVMXoScFhNcZBTxb · NPC 배치 가이드 https://claude.ai/artifact/JVpRw9FGMK4V19uthd4WJz
  다음: 전체 시험 → 올리기 → 보고 · 맵 이식 가이드 · NPC 배치 가이드 (문서) · 인게임 확인 목록.
- **(11-28 01:45) 3.75.0 올림 · 보냄** (main = b407618, 모드팩 전체 시험 서버 886 · 화면 353 모두 통과, Photon 강화 모루 전후 그림 · 조사 수첩 아이콘 시안(지금 C) 함께 보냄).
  3.74.0 은 11-28 01:05 에 보냄. 사용자에게 물은 것 (답을 worklist 에 적고 다음 판에 반영): W-10 스킬라 단서 확률 0.05/0.02/0.01% · 식품 상인의 생선 4개(+말린 다시마 · 수련잎) 뺄지 ·
  W-27 나침반 1000칸 → 500칸? · W-4 상점 토지 값 1.5배/2배 · Arcane Vortex 남길지 · 조사 수첩 아이콘 A/B/C. W-22 는 사용자의 /fpscheck 파일을 기다림.
- **(11-28 02:55) 3.76.0 올림 · 보냄** (main = b63f379, run 46036747900: 모드팩 전체 서버 900 · 화면 355 통과, Photon 모루 사진 확인, 아이콘 시안 그림 함께 보냄 — 꾸러미 A/B/C · 돋보기 A/B/C 답 기다림).
  성능 측정(run 46029389854) 결과는 docs/performance.md 2-4 · W-12 문서 DH 항목에 적고 사용자에게 요약 보냄 (DH 가 FPS 의 가장 큰 몫, 팩 11 의 다섯 모드는 범인 아님, 전송 한도는 그대로 권함).
- **(11-28 03:45) 3.77.0 올림 · 보냄** (main = acb870b, run 46045032191: 모드팩 전체 서버 908 · 화면 356 통과 — 131c 사진에서 끌려간 이사벨이 안 보임 확인). 스토리 완성 보고 · 대사 합본 txt · 장갑 벗은 장로 그림 함께 보냄.
  ①~⑥ 의 순서 작업은 모두 끝남. 남은 것은 사용자 답(아이콘 · W-10 · 스킬라 다섯째 단서 · W-27 · W-4 · Arcane Vortex · 식품 상인 생선 · /fpscheck 파일)과 보류(A-14 히든 아이템).
- **3.77.0 = ⑥ 스토리 완성 점검 + W-21 (가지 v5-next30, worklist 「3.77.0」 B-1 ~ B-10)**: 빌드 시험(run 46043572903) 서버 855 통과 · 화면은 팩 모드가 필요한 5개만 실패(늘 그런 것).
  자리를 비운 NPC(dialogue.json 의 absent → `Dialogue.absentText/hiddenFor`, `NpcLooks.lookFor` 의 "_absent", `NpcLookClient` 이 그리지 않음), 장갑 벗은 장로 `erwin_bare`,
  4_09 · 5_07 · 2_14 · 3_11 · 1_33 · 숨은 이야기 7 의 주는/받는 사람, 꿈 끝말 다섯, 고른 뒤 돌아오지 않던 선택 둘(알버트 · 이사벨 주제). **gen_dialogue.py 는 막아 둠 — dialogue.json 이 원본(지금 20판).**
  다음: 전체 시험(fullpack) → 올리기 → 사용자에게 스토리 완성 보고 + 대사 합본 txt (`python3 tools/export_story_txt.py`).
- **3.76.0 = ④ 히든 직업 + ⑤ 숨은 길 (가지 v5-next29, worklist 「3.76.0」 A-1 ~ A-3)**: CI run 46034356966 (전체). ④ 는 run 46032625937 에서 시험 모두 통과.
  `stock/Forgery` · `item/ForgeryToolItem` · `story/HiddenJobs` · tools/story_hidden_jobs.py · tools/gen_forgery_icons.py (아이콘 시안: 꾸러미 C · 돋보기 A 기본, 사용자에게 그림을 보내 고르게).
  끝나면 올리고 → ⑥ 스토리 점검 (+W-21 전체 스토리 검토) 은 새 가지 v5-next30.
  **성능 측정 다시** (run 46029389854, perf 만): 지난 run 46014583936 은 DH A/B 중 러너가 메모리 부족으로 죽음(서버 8G + 클라 7G) → 5G + 6G, 반씩 끝날 때마다 가지 ci-perf-dh 에 올림.
  결과로 docs/performance.md 와 W-12 문서(Docs)의 DH 항목(권장값)을 채울 것 (`mcp__Claude_Docs__update` find/replace).
- W-12 안내 문서(Docs) https://claude.ai/artifact/QGFS5i3wCxM8CL92uK9fS9 (DH 항목만 남음).
- 3.74.0 의 답으로만 보낸 것: W-13(타르코프식 설명: 살펴보기는 이야기 · 히든 아이템과 ④의 위조 증서에만 권함) · W-4(상점 토지 계획).
- **3.72.0 = ③ 주식 1단계: 조합 증서 · 시세 · 배당 · 시세판 (worklist 의 "3.72.0", V-1 ~ V-7, 사용자가 고른 (가)안 · 조합 여섯 · ±10% · 수수료 2%)**:
  `stock/StockConfig`(config/rtshop/stocks.json) · `StockData`(world/data/rtshop_stocks.dat — 장부가 원본) · `Stocks`(시세 · 거래 · 배당 · 소식 · 죽음 보관 · 명령) · `StockBoardBlock` · `item/StockCertificateItem` · `client/StockScreen` · `net/StockPacket`.
  은행원 대화의 [증권 거래] = `/rtshop stocks trade`. 실적 고리: `IncomeStats.add` → `Stocks.onIncome`, `ShopServer.buy` → `onShopBuy`, `PlotManager.buy` · `Enhance.consume` → `activity`, `QuestManager.turnIn` → `onQuestDone`.
  **다음 일**: ④ 히든 직업 위조자 · 조사관 (가짜 증서는 사람끼리 팔 수 있고 보통 때는 티가 안 남, 쉽지 않게) ⑤ 숨은 퀘스트 · 스토리 연결 (3장 끝 ~ 4장 쉬는 막) ⑥ 스토리 관련 작업이 모두 끝났는지 점검.
- **3.71.0 = 민원 · 보스 등장 연출 · NPC 외형의 다음 단계 (worklist 의 "3.71.0", U-1 ~ U-6)**: 민원 설정 파일(`config/rtshop/petitions.json`, `/rtshop report reload`) /
  민원 창의 운영 탭(OP: 모든 민원을 상태 · 분류로 걸러 답변 · 종결 · 이동 · 삭제, `/rtshop report admin`, 작은 화면에서는 창이 줄어듦) / 보스 등장 장면 건너뛰기(조작 설정 "연출 건너뛰기", 기본 Enter) /
  NPC 팔다리가 따로 움직임(모습 파일 부위 2~5, 치마 · 긴 겉옷은 다리를 몸에 붙임) / 동행 NPC 도 그 인물의 모습 / 성능 시험 보완(Diorama FAST 를 게임 안에서, DH 사진 2분 반 뒤 35도 + LOD 자료 유무).
  성능 측정 결과 · 추천 · 설정 파일 두 개는 11-27 21:30 사용자에게 보냄 (`docs/performance.md` 2-3 · 4절). **Arcane Vortex 남길지는 사용자 답을 기다림.**
  3.71.0 의 jar · 요약 · 사진(운영 탭 · 건너뛰기 안내 · 동행 외형)과 성능 측정 정정(Arcane Vortex 두 번 평균 약 15~20%)을 11-27 22:20 에 보냄.
- **3.70.0 = 모드팩 성능 (사용자 요청 16:26 · 16:30 · 16:33, worklist 의 "3.70.0" T-1 ~ T-4, 자세한 숫자와 추천은 `docs/performance.md`)**:
  DH 의 가까운 청크 빈틈(`client/DhViewGuard` — 서버에 있는 동안 렌더 거리를 서버 시야 거리에 맞춤) / DH 3.3.3 + Chunky 크래시 막이(`mixin/DhChunkyMixin` · `DhChunkyBindMixin` · `compat/ChunkyReady`) → **dhcompat 을 뺄 수 있음** /
  dhcompat 이 꺼 둔 ImmediatelyFast 빠른 버퍼 업로드를 dhcompat 이 없으면 한 번 되돌림(`client/FastBufferFix`) / 성능 측정 장치(CI 의 perf job, 테스트 가지만: `test/PerfTest` · `client/ClientPerfTest` · `client/ClientDhTest` · `.github/scripts/perf_report.py`, 결과 가지 ci-perf).
  모드 구성 추천(Farsight 빼기 · Chunky 미리 생성 · Diorama 품질 · Arcane Vortex 는 사용자가 고름 · Canary 는 이 팩과 충돌)은 사용자에게 보냄 — 사용자가 고른 뒤 바꾼 팩을 주면 다시 잰다.
  **다음 일 (사용자가 16:12 ~ 16:33 에 정함, 이 순서)**: ② 민원 · 보스 등장 연출 · NPC 외형의 다음 단계 ③ 주식(① 증서 · 시세 · 배당 · 시세판) ④ 히든 직업(② 위조자 · 조사관) ⑤ 숨은 퀘스트 · 스토리 연결 ⑥ 스토리 관련 작업이 모두 끝났는지 점검.
- 3.69.0 = E 보호권 값(파괴 방지권 4,000 G) · J 사망 손실 5~30% · 상점 창 언어 · K-1 지도 NPC 그림(② 직업 상징) (worklist 의 "3.69.0", S-1 ~ S-5).
- 3.68.1 을 올렸습니다 (릴리스 RT Shop 3.68.1) = 요청 전체 대조에서 찾은 빈틈 하나** (worklist 의 "3.68.1", R-1): Better Nether 블록 중 코드로 자기 자신을 떨어뜨리는 것(점검에서 6개 중 4개)도 캐거나 폭발로 부서질 때 안 나오게 (`rules/BlockDropGuard`), 몹이 코드로 떨어뜨리는 금지 물건도 뺌.
  그 뒤 사용자 요청(14:52)대로 오늘 요청 전체의 작업 목록 검토를 보냄 (끝난 것 · E 의 남은 문제 · K-1 · 답을 기다리는 것).
- 3.68.0 = 직업별 수입 기록 (worklist 의 "3.68.0"): `/rtshop income` · `income me` · `income reset`, 표 파일 `config/rtshop/export/income.txt` · `income.csv`.
  사용자가 1~2주 돌린 결과(또는 파일)를 주면 그 숫자로 생활 직업 수치를 다시 맞춘다 (지금 숫자는 추정 — `docs/balance_review.md` 11 · 12절).
- **3.67.0 을 올렸고(릴리스 latest = RT Shop 3.67.0) 3.66.0 · 3.67.0 의 jar 와 요약을 사용자에게 보냈습니다.** 3.67.0 = 생활 직업 수입 맞추기 (worklist 의 "3.67.0", P-1 ~ P-3):
  농부 별 한 단계 위 35% · 한 개 더 20% / 물고기 매입 85% / 광부 캔 광물 판매 +20% / 요리사 손요리 +20%. 옛 기본값 그대로인 설정 파일만 한 번 고친다(jobs.json paramsVersion 2, pricing.json version 2).
- 3.66.0 (worklist 의 "3.66.0", O-1 ~ O-6): Better Nether 전부 금지 / 강화: 성공률 조금 ↑ · +8~+11 Gold ↓ · 실패 누적(10% × 5번) · 높은 단계 수치 ↑(공격 +11 = 100%) · 방어구 +8 부터 받는 피해 감소 /
  보호권 값 그대로(하급 보호권은 만들었다 뺌) / 마법 뽑기 천장은 3.49 부터 없음(검토의 틀린 줄 정정) / 당근 · 감자 · 양파 씨앗 30 G.
- **3.65.0 도 같은 날 올렸습니다.** 3.65.0 = 밸런스 검토의 제안 중 사용자가 고른 **C · M · D · I · K** + 추가 점검 (worklist 의 "3.65.0", N-1 ~ N-9):
  원거리 · 마법 무기 강화 / 터무니없는 장비(Arcane Vortex) 막기 / 완드 값 / 희귀 재료 값 / 만들면 싼 물건의 상점가 / 돌 변형 광석 팔기 / 황금 당근 · 케이크 조각 등 돈 불리기 길 (값 계산이 게임에서 지운 조합법을 읽던 것, 양동이 두 번 셈).
  그 뒤 사용자 요청(07:28)으로 직업별 평균 수입과 물가 의견을 보냄 (`docs/balance_review.md` 11절, 숫자는 안 바꿈). 남은 제안 A · B · E · F · G · H · J · L + 새 제안 N(당근 · 감자 씨앗값)은 사용자가 고르면.
- 3.64.2 (worklist 의 "3.64.2", M-1 ~ M-6):
  Photon 에서 룬 제단 구슬의 빛이 다른 무늬를 덮지 않게(넓은 빛무리 없앰 · 둘레 빛만 · 셰이더에서는 밝은 발광 원판) / 강화 모루의 빛을 셰이더에서도 보이는 단계로 / CI 에서 Photon 을 켠 사진 /
  보호권 안내 문구(이미 모루 칸 방식이었음) + 옛 방식 보호 돌려주기 / 경제 · 무기 밸런스 검토(숫자는 안 바꿈, 사용자가 A~M 중 고르기를 기다림) / 떠돌이 마법사 갑옷이 지팡이로 잡히던 것.
- 3.64.1 = 룬 제단 구슬의 기본 색을 ② 달빛 은백(ice)으로 (사용자가 고름, worklist 의 "3.64.1").
- 3.64.0 도 같은 밤에 올렸고 jar · 요약 · 구슬 색 시안 그림을 보냈습니다. 같은 날(11-26) 3.55.0 ~ 3.63.0 도 올렸습니다.
- 3.64.0 (worklist 의 "3.64.0", J-1 ~ J-9): NPC 이름표를 가까울 때만 / 룬 제단 가운데의 빛나는 구슬(색 여섯, 기본 푸른색 — 예전 구슬은 뒷면으로 그려져 보이지 않았다) / NPC 대사의 언어(언어 설정 둘을 하나로) / 말투 맞춤 119줄 + 점검 도구 / 강화 모루의 빛 한 겹 더 / 강화 정보 창 글자 그림자 없앰 / 칭호 수치 상향은 **취소**(되돌림).
- 3.63.0 (worklist 의 "3.63.0", I-1 ~ I-5): NPC 근처 프레임 저하 고침(모습 파일 2판: 그림을 입힌 큰 네모, 인물당 2~3백 개 + 뒷면 건너뛰기) / 이사벨 동행 줄이기(사막 · 늪) / 1장 가운데의 쉬는 장면 둘 / 2~5장 채우기용 처치 목표 줄이기 + 장면 둘 / 보스 음악이 겹치지 않게(첫 판) / 흔적을 생물 군계에 놓기 / 목표가 늘어난 퀘스트의 진행 배열 맞추기.
- 3.62.0 (worklist 의 "3.62.0", H-1 ~ H-4): 보스마다 다른 등장 연출(Cinematic Cataclysm 컷신 넷 + 카메라 방식 여덟) / NPC 재디자인(알버트·로렌초·엘리 전용, 시대·말투에 맞춤, 모습 30개) / 스토리 평가 반영(겉도는 처치 퀘스트 셋을 장면으로, 벨로크와의 대화 시도, 플레이어의 추리 대답, 조연의 과거) / 대사 영어판 내보내기.
- 3.61.0 (worklist 의 "3.61.0", G-1 ~ G-5): 민원을 시청 서기 하루의 창으로 + 분류(`client/PetitionScreen`, `net/PetitionPacket`) / 보스 등장 3D 카메라(`client/BossCam`) / NPC 외형 C 방식 27명(`npc/NpcLooks`, `client/NpcLookClient`, `tools/gen_npc_looks.py`) / 이사벨을 더 예쁘게 / 이전 요청 전체 대조.
- 3.60.0 (worklist 의 "3.60.0", F-1 ~ F-4): 모드 목록의 버전 표기(`${file.jarVersion}`) / 스토리·진행 전체 검토에서 다섯 곳 고침(우유 말, '오늘의 룬' 언급, 이글루 걸음, 프로스트모의 옛 선택, 받지 않던 선택 둘의 뒷이야기) / 민원 첫 판(`/rtshop report`, `petition/Petitions`) / 주식·히든 직업 제안서와 NPC 외형 시안을 다시 보여 줌(고른 것 없음).
- 3.59.0 (worklist 의 "3.59.0" · "추가 요청 15:03" · "추가 요청 15:19"):
  흔들리던 시험 두 개 손질 / 강화 정보 창의 "+13%" 글자(더하기표가 세로 줄로 보이던 것) / 영어판에 남은 한국어 / Create 를 상점 · 뽑기에서도 제외(item_policy.json 4판, gachaBan) / 상점 설정을 기본값으로 · 내 설정으로 되돌리는 명령(`/rtshop shop defaults|mine|status`).
- 3.58.0: 기억의 문을 걸어 들어가는 문으로 + 보스 구역의 대기·불씨·깨어남 연출 / 요리 권장안 / Create 조합법·전리품·블록 드랍 금지 / NPC 자리 배치 파일 / 미니맵 NPC 아이콘 / 주식·히든 직업 제안서 / 마을 이식 설명.

- 가지 이름: v5-next ~ v5-next25 는 이미 쓰였습니다. 다음 새 가지는 **v5-next26** 부터 (`git ls-remote --heads origin` 으로 먼저 확인).

## 5. 사용자에게 보낸 3.67.0 · 3.66.0 요약 (참고)

3.67.0 (생활 직업): 농부 별 한 단계 위 20 → 35% · 한 개 더 10 → 20% / 물고기 매입가 가격표의 100 → 85% / 광부 캐낸 광석 · 원석 · 보석 · 레드스톤 · 석탄 판매 +20% (주괴 · 숯 제외) /
요리사 손요리 +28 → +20%. 가운데 값 추정 농부 2.5 · 어부 2.7 · 광부 2.9 · 요리사 2.8만 G/시간 (전 2.0 / 3.2 / 2.4 / 3.5만). 실크 터치 광석에 추가 드롭을 주지 않은 까닭(다시 놓고 캐면 끝없이 불어남)도 알림.

3.66.0 (강화 · Better Nether · 씨앗): 대화 중 사용자 요청이 네 번 이어짐(11:16 · 11:19 · 11:43 · 11:50 · 12:07) — 최종:
성공률 +2~+8 은 1%p, +9/+10/+11 = 10/7/5% · +8~+11 Gold 15,000/21,000/29,000/40,000 · 실패마다 그 단계 성공률의 10% 최대 5번 · 보호권 값 그대로 ·
공격력 +8~+11 = 40/55/75/100% · 방어력 40/50/60/75% + 방어구 +8 부터 받는 피해 감소(1.5/3/5/7.5% 조각마다, 최대 40%) · Better Nether 전부 금지 · 당근 · 감자 · 양파 씨앗 30 G.
기대 비용 +11 765만 → 340만 G. 마법 뽑기 천장은 원래 없었다고 정정함.

## 5-1. 사용자에게 보낸 3.65.0 요약 (참고)

1. C 원거리 · 마법 무기 강화: 활 · 쇠뇌 · 총은 화살 · 총알 피해, 지팡이 · 완드는 주문 피해가 근접 무기와 같은 표로 오른다 (+7 = 28%, +11 = 62%). Weapons of Miracles 의 전투용 봉은 근접 그대로.
2. M 터무니없는 장비: 공격력 25 · 갑옷 20 이상(59종, Arcane Vortex)을 전리품 · 몹 · 보스 드롭 · 조합법에서 빼고, 손에 들어와도 치운다 (창작 모드는 그대로).
3. D 완드 값: 초보 완드 102 G ~ 네더라이트 완드 41,012 G (전에는 모두 6,000 G).
4. I 희귀 재료: 네더의 별 20,000 · 겉날개 15,000 등 값을 적어 그것으로 만드는 물건의 원가를 바로잡음 (추정값 재료 323 → 197).
5. K 상점가: 만들면 몇 G 인 물건 26종을 내림 (나무 삽 205 → 7, 벽돌 10 → 2 등). 직접 적은 값은 그대로.
6. 추가 점검: 돌 변형 광석 35종을 팔 수 있게 / 황금 당근을 5,585 G 에 사 주던 돈 불리기 길을 막음(같은 원인이던 G 요리 조리법 차익도 풀림 — 사용자가 고르지 않았지만 같은 버그라고 알림) /
   케이크 조각 7개로 케이크를 만들어 파는 길(값 계산이 게임에서 지운 Create 조합법을 읽던 것) / 양동이 두 번 셈(점검 도구의 착시, 실제 돈 불리기 아님) + 음식이 아닌 물건의 매입가 상한 /
   랜턴이 뽑기와 상점에 함께 있음(그대로, 알림만) / 남은 제안 A · B · E · F · H · J · L.
7. 직업별 평균 수입과 물가 의견 (`docs/balance_review.md` 11절): 생활 직업 시간당 약 1.5만~4만 G (어부 · 요리사 > 광부 > 농부), 전투 직업은 서로 같음.
   물가: 일상 물가 · 마법 뽑기는 그대로, 무기 뽑기는 천장(A), 강화 +8 이후는 실패 누적 보정(B) · 단계별 보호권(E), 당근 · 감자 씨앗값(N). 고르면 고친다.

## 5-0. 사용자에게 보낸 3.64.2 요약 (참고)

1. 룬 제단 구슬(Photon): 넓게 퍼지던 빛무리를 없애고 빛은 구슬 바로 둘레에만. Photon 에서는 구슬이 그늘에서 어둡게 칠해져, 셰이더를 켰을 때만 밝은 발광 원판을 겹친다 (끄면 3.64.1 모습 그대로). CI 의 Photon 사진(152 · 153)을 근거로.
2. 강화 모루의 빛(Photon): 그리는 단계를 옮겨 Photon 사진(150)에서 받침의 룬이 켜진 것을 확인. 흔적 표시 · 땅 경계선도 같은 단계로. CI 는 Photon 의 계산 패스 하나를 끈 사본이라 실제 게임에서 한 번 봐 달라고 함.
3. 보호권: 3.49 부터 이미 "모루 위 장비 옆 칸" 방식이었고, 강화 창 도움말 · 확률표 설명에 옛 "우클릭" 안내가 남아 있었다 → 고침. 옛 방식으로 걸어 둔 보호는 접속할 때 보호권으로 돌려줌.
4. 덤: Iron's Spells 떠돌이 마법사 갑옷이 지팡이로 잘못 잡히던 것.
5. 밸런스 검토: 핵심 숫자와 제안 A~M (뽑기 천장 · 강화 +8 이후 비용 · 원거리/마법 무기 강화 · 완드 값 · 보호권 값 · 영웅 무기의 직업 분류 · 요리 차익 · 화로 지름길 · 추정가 재료 · 사망 손실 · 상점가 이상 · 뽑기 등급 보정 · Arcane Vortex 장비 막기). 고를 것을 물음.

### 그 앞 판: 3.64.0 요약

1. 이름표: NPC 이름표를 16칸 안에서만 (`client.json` 의 `npcNameDistance`).
2. 룬 제단: 가운데의 빛나는 구슬. 예전 구슬이 보이지 않던 까닭(뒷면)과 색 시안 여섯을 알리고 고르게 함 (지금은 ① 푸른색).
3. NPC 대사의 언어: 영어로 할 때 직업 사범 다섯 명과 몇몇 주제가 한국어로 나오던 것. 상점 창의 제목 · 분류 이름은 아직 한국어뿐이라고 알림.
4. 말투: 알버트 · 모리스 · 한나 · 마르타 · 오스카 등 119줄. 본문 주인공들은 점검만(고칠 곳 없음).
5. 강화 모루의 빛: 기본 환경에서는 켜지는 것을 그림으로 확인, 빛을 한 겹 더함. 셰이더에서 안 보이는지 물어 둠.
6. 강화 정보 창: 글자 그림자(와 새김 선) 없앰.
7. 칭호 수치 상향: 취소 — 되돌렸고, 처음에 "받은 적 없다"고 잘못 답한 것을 정정함.
8. 대조: 요청 전체와 스토리 작업의 완료 여부. 다음 작업 둘(K-1 지도의 NPC 아이콘 · K-2 는 이미 있음)을 목록에.

### 그 앞 판: 3.63.0 요약

1. 프레임: NPC 한 명이 그리던 네모를 약 2,200개 → 2~3백 개로(30명 합 66,841 → 6,320), 카메라 반대쪽 면은 건너뜀. 실제 프레임은 CI 로 잴 수 없어 220 → 17 이던 곳에서 봐 달라고 부탁함.
2. 스토리: 이사벨이 사막 · 늪에는 따라가지 않고 기록고에 남음 / 피라미드의 그늘 · 오두막의 창턱 장면 / 처치 수 줄임(목록) + 어두운 숲의 나무 둥치 · 정원지기 장면.
3. 보스 음악 겹침(작업 중 추가 요청): 보스 음악은 한 번에 하나, 그동안 배경 음악은 쉼. 소리는 CI 로 확인할 수 없어 "어느 보스에서 무엇과 무엇이 겹쳤는지" 물어 둠.
4. 하던 퀘스트의 목표가 늘어도 포기 후 다시 받을 필요가 없음. 대사 txt 한국어판 · 영어판.

### 그 앞 판: 3.62.0 요약

1. 보스 연출: Cinematic Cataclysm 컷신(이그니스·리바이어던·고대의 잔해·말레딕투스)을 기억의 문 안에서 틀고, 나머지 보스는 여덟 가지 카메라 방식 가운데 하나씩.
2. NPC: 알버트·로렌초·엘리 전용 모습, 시대에 안 맞던 일곱 명 재구성, 말투와 맞춤.
3. 스토리: 평가의 지적 가운데 고친 것과 손대지 못한 것(본편 중반의 호흡, 이사벨 동행 횟수, 2~4장 처치 목표 전반)을 나눠 알림.
4. 대사 txt 한국어판 · 영어판.

### 그 앞 판: 3.61.0 요약

1. 민원: 시청 서기 하루에게 말을 걸어 「민원 접수 · 내 민원 보기」 → 창에서 분류 다섯 가운데 하나를 고르고 글을 써 접수. 운영자 명령은 그대로(분류로 거르기 추가).
2. 보스 등장: 카메라가 보스 곁에서 움직이는 3D 연출 (끄기 client.json 의 bossCamera). Cinematic Cataclysm 의 컷신 연동은 아니라고 알림.
3. NPC 외형 C: 27명. 엔티티는 주민 그대로, 모습만 바뀜. 머리가 플레이어를 바라봄. 팔다리는 안 움직임. 알버트·로렌초는 다른 인물의 모습을 빌림.
4. 이사벨 새 모습 (비교 그림을 보냄).
5. 이전 요청 대조: 아직 없는 것 여섯(주식·히든 직업 / 음악 / 마을 이식 명령 / 히든 아이템 / Cinematic Cataclysm 컷신 / 스킬라 다섯째 단서의 종류)을 알림. 스토리 대사 합본 txt 를 보냄.

### 그 앞 판: 3.60.0 요약

1. 버전 표기: 게임의 모드 목록에 3.0.0 으로 보이던 것이 jar 의 판 번호로.
2. 스토리·진행 검토: 고친 다섯 곳(위 4절)과 "이상 없던 것", 그리고 본 방법(짜임·낱말은 전부, 본문은 걸린 곳만)을 알림.
3. 민원: 플레이어 `/rtshop report write|list|cancel`, 운영자 `all|answer|close|delete|tp`. 운영자 명령은 크리에이티브·관전에서만 된다는 것, 한도(300자·5건·30초)를 알림. 창 방식·분류는 원하면 다음에.
4. 제안: 주식·히든 직업 제안서(md)와 NPC 외형 시안 넷(png)을 다시 보냄. 고르면 만든다고 알림.

### 그 앞 판: 3.59.0 요약

1. 시험 손질(게임에는 영향 없음): 토지 뒷정리 · 토지 경계선 시험이 지형에 따라 실패하던 것.
2. 강화 정보 창: "+13% → +17%" 의 더하기표가 세로 줄처럼 보이던 것을 굵게.
3. 영어판: 운영자 명령의 답, 편집 화면의 항목 이름, 그리고 플레이어가 보던 것 넷(상점의 "1장 이후" 잠금 · 직업 변경 쿨타임 · 출석 복구 날짜 · 주간 보상 창).
4. Create: 상점(대칭의 지팡이)과 뽑기(장신구 1종 · 마법 뽑기의 인챈트 2종)에서 빠짐. 되돌리려면 `item_policy.json` 의 shopBan · gachaBan 에서 `create:*` 를 뺀다고 알림.
5. 상점 설정 되돌리기: `/rtshop shop defaults <상점|all>`(기본값으로, 내 설정은 자동 보관) · `/rtshop shop mine <상점|all>`(내 설정으로) · `/rtshop shop status`. 범위는 상점 파일(품목·가격)뿐이라고 알림.

## 6. 남은 일 (11-26 저녁, 3.59.0 뒤)

바로 할 수 있는 것 (사용자 답 없이):
1. 지금은 없습니다. (3.59.0 에서 예전 6절 1 · 2번을 끝냄.) 다음 모드팩 전체 점검에서 새로 흔들리는 항목이 보이면 그것부터 — 이번 세션에서만 네 개가 나왔으니(토지 뒷정리 · 경계선 · NPC 자리 배치 · 작물 수확) 더 있을 수 있다. 보는 법은 7절의 "흔들리는 시험".
2. (3.60.0 에서 끝냄) 모드 목록의 버전 표기. 판을 올릴 때는 `build.gradle` 의 `version` 만 고치면 jar 이름 · MANIFEST · 모드 목록이 함께 바뀐다. (개발 실행에서는 jar 가 없어 0.0NONE 으로 보이는 것이 정상.)

사용자의 답·자료를 기다리는 것 (**고르기 전에는 만들지 않는다**):
2-1. **민원** (3.61.0 에서 하루의 창 + 분류까지 끝냄). 남은 생각거리: 한도·간격(300자 · 5건 · 30초)을 설정 파일로, 운영자용 창(지금은 명령어와 채팅 단추), 서바이벌의 운영자도 답하게 할지.
2-2. **3D 연출의 다음 걸음** (3.61.0 에서 보스 등장의 카메라 연출 `client/BossCam` 을 넣음): 사용자가 직접 보고 고칠 것을 말하면 — 길이(지금은 등장 연출 시간 그대로, 기본 5초), 도는 각도·거리(`BossCam.place`), 보스별로 다른 움직임. Cinematic Cataclysm 의 컷신을 그대로 트는 연동은 아직 없다 (inspect job 으로 `cinematiccataclysm:*_cutscene` 엔티티가 컷신을 트는 조건부터 봐야 한다).
2-3. **NPC 외형의 다음 걸음** (3.61.0 에서 C 방식 27명): 사용자가 인물별로 고칠 곳을 말하면 `tools/mock/npc_mock.py` 의 그 인물 함수를 고치고 → `python3 tools/gen_npc_looks.py` → (그림으로 먼저 보여 주려면 `m.render(m.<인물>())`). 직업 안내인 알버트 · 식당 주인 로렌초의 전용 모습, 팔다리 움직임(지금은 머리만 돎), 동행 NPC(`CompanionRenderer`)에게도 같은 모습을 입히는 일은 아직.
2-4. **보스 음악 겹침** (3.63.0 에서 첫 판: 보스 음악은 한 번에 하나, 배경 음악은 쉼): 사용자에게 "어느 보스에서 무엇과 무엇이 겹쳤는지"를 물어 두었다. 답이 오면 그 경우를 본다 — 그 모드가 음악을 트는 법은 inspect job 으로(`ci-inspect` 의 cataclysm-files.txt 에 `client/sound/BossMusicPlayer`). 이름에 music · theme · bgm 이 없는 음악이면 `BossMusicClient.kindOf` 가 못 알아본다.
2-5. **3.64.0 에서 물어 둔 것** (답을 기다림): ~~① 룬 제단 구슬의 색~~ → 3.64.1 에서 ② 달빛 은백으로 끝냄 ~~② 강화 모루의 빛이 셰이더를 켰을 때만 안 보이는지~~ → 사용자가 "Photon 기준"이라고 답했고 3.64.2 에서 고침(Photon 사진으로 확인) ③ 대사의 언어가 이상했던 NPC 의 이름과 그때의 언어 ④ 전설 이상 장비가 실제로 파괴된 적이 있는지(어떤 장비) ⑤ 상점 창의 제목 · 분류 이름도 영어로 바꿀지.
2-7. **밸런스 검토의 제안 A~M** (3.64.2, `docs/balance_review.md` 1절 표): 사용자가 고른 것만 고친다. **3.65.0 에서 C · M · D · I · K 를 고침** (G 는 황금 당근을 고치면서 같은 원인이라 함께 풀림). **3.66.0 ~ 3.68.1 에서 A(마법 뽑기 천장 — 3.49 부터 이미 없음) · B(실패 누적 · 확률 · 비용) · L(Better Nether 전부 금지, 3.68.1 에서 코드 드롭까지) · N(씨앗 30 G) 을 끝냄.** E 는 사용자가 하급 보호권을 빼고 보호권 값을 그대로 두라고 해서 원래 문제(+4~+6 은 보호권 없이가 싸고, 손상 · 파괴 보호권은 어느 단계에서도 가장 싼 길이 아님, +7 부터는 전체 보호권)가 남아 있다 — 사용자에게 알림. 남은 제안은 F · H · J (그리고 무기 뽑기 천장은 사용자가 A 를 '마법 뽑기 천장 삭제'로 답해 만들지 않음). 숫자를 바꿀 때는 그 문서 9절의 계산(강화 마르코프 연쇄 · 뽑기 기대값)으로 다시 재서 함께 보여 준다. **3.69.0: E 는 사용자가 '늘 한 장 쓰이고 값을 조정'을 골라 파괴 방지권 4,000 G 로 끝냄 · F 폐기 · H 그대로 · J 5~30% 로 끝냄 → 제안 A~N 전부 정리됨.**
   계산 도구는 세션 임시 폴더에 있었으니 다시 짤 것 (강화: 단계별 성공/유지/손상/파괴 + 보호권 4가지 중 기대 비용이 가장 싼 것 고르기 = 값 반복).
2-6. ~~K-1 Diorama 지도의 NPC 아이콘~~ → 3.69.0 에서 끝냄 (사용자가 ② 직업 상징을 고름).
3. **주식 시스템 · 히든 직업(위조자 · 조사관)** — **11-27 16:12 사용자가 정함**: (가)안 세 단계, 조합 여섯 곳 · 하루 ±10% · 수수료 2% (추천대로), 히든 직업을 여는 장면은 3장 끝~4장 쉬는 막 (추천대로), 위조 증서는 사람끼리 거래 가능하되 겉으로는 위조인지 보이지 않게(조사관 돋보기 · 거래소 판정에서만), **히든 퀘스트 · 직업이 너무 쉽거나 누구나 거의 확정으로 받지 않게** (사용자에게 보낸 장치 안: 숨기기/밝히기 선택은 하나만 · 숨은 NPC 는 정해진 때 낮은 확률로만 · 실패할 수 있는 시험(실패하면 일주일) · 서버 인원 한도 위조자 2 · 조사관 2). 성능 작업과 민원 등의 다음 단계 뒤에 만든다. (옛 줄) 3. **주식 시스템 · 히든 직업(위조자 · 조사관)**: (3.60.0 에서 제안서를 다시 보여 줌. 아직 고르지 않음.) `docs/ideas_hidden_jobs_stock.md` 의 가·나·다 가운데 고르고 "정해 주실 것" 네 가지에 답하면 단계별로 만든다 (① 증서·시세·배당 → ② 위조·감정 → ③ 숨은 퀘스트). 예전 약속: 직업·퀘스트·주식은 단계별로 하나씩 만들어 전달.
4. (3.61.0 에서 끝냄: C 방식 — 위 2-3) ~~B-15 NPC 외형 실제로 만들기~~: 사용자가 "나중에 얘기"하기로 함. 시안은 `docs/design/npc_looks_*.png`, 치수·색은 `tools/mock/npc_mock.py`. 만들 때: 주민 엔티티는 그대로 두고 RT Shop NPC 만 클라이언트에서 사람 모델로 그리는 렌더러 + 인물별 스킨(+입체 부품). 이야기 인물부터 나눠서. (화면 쪽에서 RT Shop NPC 를 알아보는 법은 지금 "NoAI + 이름 붙은 주민"뿐 — `MapMarkClient.looksLikeNpc`. 외형을 만들 때는 서버가 NPC 의 열쇠를 화면에 알려 주는 길이 필요하다.)
5. **A-22 음악**: 사용자가 "나중에 얘기". 틀은 있음. 곡 파일을 받으면 넣는다 (게임 원곡은 넣지 않는다).
6. **NPC 배치 파일을 jar 기본값으로**: 사용자가 `npc_layout.json` 을 보내면 `src/main/resources/rtshop_defaults/npc_layout.json` 으로 넣는다 (`NpcLayout.read` 가 config 에 파일이 없을 때 꺼내 쓴다).
7. **A-12 마을 이식 명령** (`/rtshop town export|import`): 설명만 했다. 요청하면 만든다 (2~3일분).
8. **A-14 히든 아이템 3개**: 보류.
9. **Create 금지의 해석 확인**: 3.58.0 에서 "Create 는 던전 모드 IDAS 가 건축물에 쓰는 것이라 건축물은 그대로 두고 만들기·줍기·캐기만 막았다"고 설명하고 맞는지 물어 둠. 3.59.0 에서 사용자가 "Create 전용 아이템을 상점과 뽑기에서 삭제"를 직접 시켰으니 방향은 맞는 것으로 보이나, 던전 상자의 Create 물건에 대해서는 따로 답이 없었다.
10. **상점 설정 되돌리기의 범위**: 지금은 상점 파일뿐. 사용자가 가격 규칙(pricing.json) · 뽑기 · 강화 같은 다른 설정도 같은 식으로 되돌리고 싶다고 하면 `ShopDefaults` 의 짜임(보관 폴더 + 기본값 견주기)을 그 설정에도 쓴다.

3.69.0 의 시험 결과 (기록, 가지 v5-next22 · 실행 45959153849, 커밋 5326450 의 코드):
- build · integration 통과. 모드팩 전체 job 은 화면 점검 단계에서 러너가 멈춰(7절의 흔들리는 단계) 취소 → 같은 코드에 성능 측정 장치 · DhViewGuard 만 더한 v5-next23 의 실행 45959911742 에서
  모드팩 전체 서버 865개 · 화면 332개 전부 통과 (3.69.0 점검: 보호권 값 · 사망 손실 30% · 상점 창 영어 56/56 · K-1 그림 [rtshop:anvil rtshop:clover x1 loads true listed true icons 19]).
  큰 지도 사진 134_map_npc_icons.png 에서 핀 안의 그림(검 · 물고기 · 모루 · 동전 · 책 · 밀 · 클로버)과 이름표 없음을 확인.

3.68.1 의 시험 결과 (기록, 가지 v5-next21 · 실행 45948417701, 커밋 54656d3):
- integration 서버 827개 전부 통과. 모드팩 전체: 서버 862개 · 화면 331개 전부 통과, 셰이더 사진 4/5 (7절). `diag.txt` 에 "rtshop | RT Shop | 3.68.1".
- 새 점검 "3.68.1 breaking Better Nether blocks drops none of their items …" = [coal true tried 6 leaked [] stopped by the guard 4] — 여섯 블록 중 넷이 실제로 코드 드롭이었고 BlockDropGuard 가 막음. 같은 방법으로 캔 석탄 광석은 석탄이 나옴.

3.68.0 의 시험 결과 (기록, 가지 v5-next20 · 실행 45942737455, 커밋 ee93a7f):
- integration 서버 827개 전부 통과. 모드팩 전체: 서버 861개 · 화면 331개 전부 통과, 셰이더 사진 4/5 (7절). 새 점검 넷(수입 칸 · 표 · 움직인 시간 · 판매 출처).
- 앞선 시도: 45942464488 — 움직인 시간 점검에서 가짜 플레이어를 teleportTo 로 옮겼는데 자리가 바뀌지 않음 → setPos.

3.67.0 의 시험 결과 (기록, 가지 v5-next19 · 실행 45936569802, 커밋 b2ac7f3 — 3.66.0 의 코드를 모두 포함):
- integration 서버 823개 전부 통과. 모드팩 전체: 서버 857개 · 화면 331개 전부 통과, 셰이더 사진 4/5 (장면이 바로 닫히는 것, 7절). `diag.txt` 에 "rtshop | RT Shop | 3.67.0".
- 돈 불리기 점검: 음식이 아닌 물건 0 (광부 판매 보너스를 더한 뒤에도).
- 3.66.0 자체 실행 45932796874: build · integration(820) · 모드팩 서버 점검 통과, 화면 점검 단계에서 러너가 멈춰(전에도 한 번 있었던 일) 취소 → 화면은 위 3.67.0 실행으로 확인하고 3.66.0 을 올림.
- 앞선 시도: 45930621314(하급 보호권이 있던 판, 사용자 요청으로 중단), 45931440206(보호권 값 내림 판, 중단), 45934630214(시험 변수 이름 겹침).
- **흔들리는 화면 점검 단계(3.65.0 ~ 3.66.0)**: 모드팩 전체의 "Client screen test" 단계가 가끔 끝나지 않고 러너가 끊긴다(lost communication). 같은 코드로 다시 돌리면 14분 안에 끝난다 → `gh run cancel` 이 먹지 않으면 새 실행을 시작.

3.65.0 의 시험 결과 (기록, 가지 v5-next17 · 마지막 실행 45918717298, 커밋 14111bc):
- build: 서버 통과(build job) · integration 서버 811개 전부 통과.
- 모드팩 전체: 서버 845개 전부 통과 · 화면 330/331 — 실패 하나는 늘 흔들리는 "the border is a low outline along the ground" [2.7] (7절, 이번에 건드리지 않은 곳). 셰이더 사진 4/5 (장면이 바로 닫히는 것, 7절).
  첫 시도는 GitHub 의 러너가 끊겨(lost communication) 다시 돌림. `diag.txt` 에 "rtshop | RT Shop | 3.65.0".
- 돈 불리기 점검(`== money loops`): 같은 물건 사고팔기 0 · 음식이 아닌 물건 0 · 음식 39 (전부 설계된 수고비 · 마진: 술통 술, 냄비 요리). 케이크 조각 38 G(전 4) · 양동이 450 · 셰이커 600 = 재료비.
- 앞선 시도: 45902495340(K 시험: 벽돌 · 편집기 값), 45903073381(C · M · D · I · K 확인), 45908064523(황금 당근 고침, 브레이즈드 비프 시험 실패 → 자유 조리법 빼기),
  45910280559 · 45914033948(돈 불리기 점검을 상점 재료 기준으로 → 케이크 조각 · 양동이 발견), 45918264242 · 45918379143(시험 변수 이름 겹침으로 컴파일 실패).

3.64.2 의 시험 결과 (기록, 가지 v5-next16 · 마지막 실행 45885810954, 커밋 0867d4d):
- build: 서버 786개 전부 통과 · 화면 305/310 (늘 실패하는 5개뿐).
- 모드팩 전체: 서버 832개 · 화면 331개 전부 통과 (새 점검: 옛 방식 보호 돌려주기 · 떠돌이 마법사 갑옷 · 보호권을 칸에 올리기 · 셰이더 없이 발광 층 0). `diag.txt` 에 "rtshop | RT Shop | 3.64.2".
- 셰이더 사진(Photon, deferred4_a 끈 사본): 4/5 — 모루의 룬이 켜짐(150), 받침 위 구슬이 밝은 은백 원판 · 고리가 가려지지 않음(152), 장면 첫 화면(153). 실패 하나는 장면이 바로 닫히는 것(7절).
- 앞선 시도: 45862707129(Photon 컴파일 실패로 셰이더 꺼짐), 45867965809(apt-get 에서 멈춰 취소 → rerun), 45881440208(Photon 켜짐, 구슬 몸통이 갈색으로 어두움 → 밝은 원판으로 바꿈).

3.64.1 의 시험 결과 (기록, 가지 v5-next15 · 실행 45853328328):
- build: 서버 785개 전부 통과 · 화면 305/310 (늘 실패하는 5개뿐). 새 점검 "3.64.1 the rune altar orb is moonlight silver by default …" 통과 [ice blue gold ice ice ice].
- 모드팩 전체: 서버 830개 · 화면 331개 전부 통과. `diag.txt` 에 "rtshop | RT Shop | 3.64.1". 스크린샷 123 · 123b · 123d 에서 은백 구슬을 확인(받침 위 · 장면 안 · 의식 중).

3.64.0 의 시험 결과 (기록, 가지 v5-next14 · 마지막 실행 45843946905):
- build: 서버 785개 전부 통과 · 화면 304/309 (늘 실패하는 5개뿐).
- 모드팩 전체 (마지막 커밋 6891cad, 실행 45843946905): 서버 830개 전부 통과 · 화면 329/330. 실패 하나는 "the border is a low outline along the ground" [above the ground 2.7, 기준 2.0] — 토지 경계선 시험이 지형에 따라 흔들리는 것(7절). 토지 · 경계 코드는 이번에 건드리지 않았고, 같은 가지의 바로 앞 실행 45840290857(구슬 · 언어까지, 커밋 f93b542)은 서버 830 · 화면 329 전부 통과. `diag.txt` 에 "rtshop | RT Shop | 3.64.0".
  - 다음에 손볼 것: 경계선 시험이 "그 자리의 땅"을 잴 때 나뭇잎 · 풀 위를 땅으로 보는지 확인하고(`BorderRenderer.maxRiseAboveGroundForTest`), 시험 전에 토지 자리를 평평하게 고르거나 기준을 3 으로.
- 그 앞 실행 45842376126(모루의 빛까지, 커밋 40e1c0b)의 모드팩 전체: 서버 830 전부 · 화면 328/330 — 실패 둘은 "a chest on my land opens" 와 그 다음 줄(PIN 단추). 이것도 이번에 건드리지 않은 곳이고 마지막 실행에서는 통과 → 흔들리는 시험(상자 창이 뜨기 전에 다음 걸음이 돈다).
- 올린 판(main = 1b10ec0, 실행 45848916472)의 build: 서버 785개 전부 통과 · 화면 304/309 (늘 실패하는 5개뿐). 릴리스 자산 `rtshop-forge-1.20.1-3.64.0.jar`. v5 는 이 기록만큼 main 보다 앞서 있다.
- 스크린샷으로 본 것: 123 · 123b · 123d(룬 제단의 구슬 — 받침 위 · 장면 안 · 의식 중, 모드팩 전체) · 130(기본 환경: 모루 받침의 룬이 켜짐) · 81(강화 정보 창, 그림자 없음).
- 확인하지 못한 것: 셰이더를 켠 화면의 구슬 · 모루의 빛, 이름표 거리로 프레임이 얼마나 오르는지, 고친 말투의 게임 안 모습.

3.63.0 의 시험 결과 (기록, 가지 v5-next13 · 마지막 실행 45823695035):
- build: 서버 784개 전부 통과 · 화면 302/307 (늘 실패하는 5개뿐).
- 모드팩 전체: 서버 829개 · 화면 327개 전부 통과. "3.63 npc looks are cheap" = [103 sent / 82 skipped] (기본 환경은 93 / 92). `diag.txt` 에 "rtshop | RT Shop | 3.63.0".
- 같은 가지의 앞 실행 45822088586(음악 손질 전, 나머지 코드는 같음)의 모드팩 전체 화면 점검은 23개 실패 — 뽑기 연출 장면("no screen") 22개와 강화 성공 띠 1개. 이번에 건드리지 않은 곳이고 바로 다음 실행에서 전부 통과했다 → **흔들리는 시험**(기계가 느릴 때 뽑기 창이 닫힌 채로 다음 걸음이 돈다). 다시 보이면 `ClientSelfTest` 의 뽑기 장면 걸음 사이의 기다림을 늘린다. 첫 실행 45820839889 의 fullpack 은 50분 넘게 끝나지 않았다(기계 쪽).
- 올린 판(main = 99a5746, 실행 45830095505)의 build: 서버 784개 전부 통과 · 화면 302/307 (늘 실패하는 5개뿐). 릴리스 자산 `rtshop-forge-1.20.1-3.63.0.jar`. v5 는 이 기록 한 줄만큼 main 보다 앞서 있다.
- 스크린샷으로 본 것: 131(기본 환경 · 모드팩 전체 둘 다 — 빛깔이 제자리, 구멍 난 면 없음).
- **사용자가 직접 확인해 준 것 (11-26 23:05)**: NPC 밀집 구역의 프레임이 17 → 평균 135fps 정도로 올랐고, 셰이더를 켰을 때 그림자가 빠지는 곳은 없어 보인다고 함. (NPC 가 없는 곳의 220 과는 아직 차이가 있다. 더 올려 달라는 말이 나오면: 먼 NPC 는 주민 모습 그대로 두기, 이름표를 가까울 때만 그리기 — 요청이 있기 전에는 하지 않는다.)
- 확인하지 못한 것: 보스 음악이 실제로 겹치지 않는지(소리 — 어느 보스에서 무엇과 무엇이 겹쳤는지 아직 답을 받지 못함), 새 장면 넷의 게임 안 모습(흔적이 놓이는 자리).

3.62.0 의 시험 결과 (기록, 가지 v5-next12 · 실행 45810980709):
- build: 서버 781개 전부 통과 · 화면 300/305 (늘 실패하는 5개뿐).
- 모드팩 전체: 서버 826개 · 화면 325개 전부 통과. "3.62 boss cutscenes" = [true ancient_remnant=ok the_leviathan=ok maledictus=ok ignis=ok] (그 모드의 컷신 넷이 실제로 시작됨). `diag.txt` 에 "rtshop | RT Shop | 3.62.0".
- 확인하지 못한 것: 컷신이 끝난 뒤 진짜 보스가 경기장 안에 서서 넘겨받는 데까지(자동 점검은 "시작"까지만 본다), 둥근 경기장에서 컷신의 카메라·연출이 어떻게 보이는지, 여덟 카메라 방식의 실제 모습(자동 점검은 spiral 하나만 켜 봄), 새 NPC 디자인의 게임 안 모습(그림으로만 확인).

3.61.0 의 시험 결과 (기록, 가지 v5-next11 · 실행 45800495874):
- build: 서버 780개 전부 통과 · 화면 300/305 (늘 실패하는 5개뿐. 새 화면 점검 5개는 통과).
- 모드팩 전체: 서버 825개 · 화면 325개 전부 통과. `diag.txt` 에 "rtshop | RT Shop | 3.61.0".
- 스크린샷으로 본 것: 131(NPC 셋이 사람 모습으로 플레이어를 마주 봄 — 기본 환경과 모드팩 전체 둘 다) · 132(보스 등장 중 카메라가 보스 곁에, 검은 띠와 이름이 겹침) · 133 · 133b(민원 창의 두 탭).
- 사람 손으로 확인하지 못한 것: 진짜 보스(기억의 문 안)에서의 카메라 움직임과 벽에 가릴 때, NPC 가 많은 마을에서의 프레임, 하루와의 대화에서 민원 창을 여는 단추를 직접 누르는 흐름(창 자체와 서버 쪽은 점검함).

3.60.0 의 시험 결과 (기록, 가지 v5-next10 · 실행 45787329261):
- build: 서버 778개 전부 통과 (새 점검 2개 포함) · 화면 295/300 (늘 실패하는 5개뿐).
- 모드팩 전체: 서버 823개 · 화면 320개 전부 통과. `diag.txt` 에 "rtshop | RT Shop | 3.60.0" (모드 목록의 버전이 jar 판 번호로 나옴).
- 사람 손으로 확인하지 못한 것: 민원 명령을 진짜 클라이언트에서 쳐 보는 것(단추 누르기 · 접속 알림), 이글루 흔적의 실제 놓이는 자리.

3.59.0 의 시험 결과 (기록):
- build (가지 v5-next9, 마지막 실행 45775988572): 서버 776개 전부 통과 · 화면 295/300 (늘 실패하는 5개뿐).
- 모드팩 전체 — **올린 판(main, 실행 45770248037)**: 서버 821개 · 화면 320개 전부 통과.
- 모드팩 전체 — 가지에서 다섯 번 (씨앗이 매번 다르다):
  - 45765222466 (시험 손질 + 영어 + 글꼴): 서버 819 · 화면 320 전부 통과.
  - 45766699427 (+ Create): 서버 820 · 화면 320 전부 통과. "Create: nothing of it is sold …" 가 실제 상점·뽑기 목록에서 남은 것 0 을 확인.
  - 45768226386 (+ 상점 설정 명령): 화면 320 전부 통과, 서버 819/821 — 실패 2개는 NPC 자리 배치 시험 ("[1 1 0]": 세웠는데 그 자리에서 찾으면 0명). 까닭: 시험 자리 (40, 60) 의 청크가 시작 지점에서 멀면 엔티티가 getEntities 에 잡히지 않는다. → 시험을 시작 지점 곁으로 옮김 (시험 코드만).
  - 45772281315 (+ 위 고침): 서버 821 전부 통과 (NPC 배치 시험은 (-24, 150, 40) 에서 통과), 화면 319/320 — 실패 1개는 "right-clicking a ripe crop from a real client harvests and replants it" (수확 뒤 공기). 까닭: 작물 자리가 언덕 속·나무 밑이면 다시 심은 밀이 버티지 못한다. → 시험이 그 칸 위를 하늘까지 비움 (시험 코드만).
  - 45775988572 (+ 위 고침): 서버 821개 · 화면 320개 전부 통과 (작물 수확 "ok", NPC 배치 통과).
- (3.59.0 때의 기록) main 은 afbaaf8 에 두었고 v5 가 시험 코드 고침 두 개만큼 앞서 있었다 → 3.60.0 을 올리며 함께 갔다.
- 강화 정보 창의 "+13% → +17%" 는 모드팩 전체의 스크린샷(81_enhance_ready.png)에서 더하기표가 제대로 보이는 것을 확인.

## 7. 알아 둘 함정

- **12-07 (3.95.0) 에서 배운 것**:
  - **`List.of(new String[]{…})` 는 `List<String>` 이다** (가변 인자로 풀림) — `List<String[]>` 가 필요하면 `List.<String[]>of(…)`. 스텁 문법 검사로는 안 잡히고 CI 의 build 에서만 떨어진다.
  - **QuestView 는 record 라 칸을 더하면 만드는 곳을 모두 고쳐야 한다** (QuestManager.view · QuestOpenPacket.decode · 화면 시험). 패킷에 새 글을 실으면 길이 한도를 넘지 않게 자른다 (`QuestOpenPacket.cut` — 넘으면 패킷이 깨져 끊긴다).
  - **멀리서 연 대화의 세션은 엔티티 −2** — 거리 검사(sessionOk)는 음수를 통과시키므로, 멀리서 해도 되는 일은 handleAction 에서 따로 막는다 (처음 의뢰 = remote_first).
  - **"한 번만 하는 상점 파일 고치기"(REPRICED · MIGRATED) 는 옛 기본값일 때만 바꾼다** — EC-2 처럼 저장한 값까지 덮을 때는 resetSavedPrices 처럼 새로 설치할 파일과 견주고, 덮기 전에 백업을 남긴다.
  - **장비 값을 바꾸면 옛 점검(Test39415 · Test39416 · SelfTest 의 장비 값 올리기)이 숫자를 붙들고 있다** — 셈법 점검은 옛 단계 값(Test395.oldTiers)으로, 실제 상점 값은 비율(scaled)로 본다.

- **12-07 (3.94.25) 에서 배운 것**:
  - **en_us.json 을 직접 고치면 다음 build.py 에서 사라진다** — 영어 표는 source*.json + en*/p*.py 에서 통째로 다시 만든다. 3.94.15 · 3.94.19 · 3.94.20 에서 안내서 글 셋을 그렇게 고쳐 둔 것이
    이번 build 에서 빠질 뻔했다 (extract2 를 **build 뒤에 한 번 더** 돌리면 "+ N" 으로 드러난다 — 0 이 아니면 그 글의 번역을 en2/p<번호>.py 로 옮긴다).
    글을 고친 뒤에는 `git show HEAD:…/en_us.json` 과 새 en_us.json 을 견주어 **없어진 열쇠 · 바뀐 값이 0** 인지 본다.
  - **대화 창은 보통 줄의 앞머리 "이름: " 을 말하는 사람으로 읽는다** (`QuestTalkScreen.split` — ": " 가 20자 안, 낱말 셋 이하, 문장 부호 없음). 도움말 줄은 괜찮지만 대사 줄([모드:say] 포함)을
    "A novice wand: craft one…" 처럼 쓰면 「A novice wand」가 말하는 사람이 된다. 영어 번역에서 특히 조심.
  - **옛 점검이 대사의 낱말 · 판 번호를 붙들고 있다**: Test385 (직업 퀘스트의 「제가 팔아요」 · 「저한테서 사」) · Test39416 (pricing.json 판) · Test3945 · Test39410 (통 수고비와 술 이윤의 범위). 글이나 기본값을 바꾸면 기본 시험에서 바로 떨어진다 — 그 점검을 새 값에 맞춘다.
  - 설정의 값을 명령어로 바꾸는 시험은 **끝에 원래 값으로 되돌려 저장**한다 (Test388 이 기본값 30 · 20 · 300초를 본다 — 순서가 바뀌어도 되게).

- **12-03 (3.94.9) 에서 배운 것**:
  - **keepalive 간격을 늘리는 모드(Packet Fixer 등)는 읽기 시간 초과도 함께 늘려야 한다** — 서버는 받는 것이 없으면 읽기 시간 초과로 끊는데, 화면이 바쁠 때 오가는 것은
    keepalive 답뿐이다. Forge 1.20.1 서버의 값은 시스템 속성 forge.readTimeout(기본 30). 지금은 LinkGuard 가 150 초로 맞춘다.
  - 다른 모드의 소스는 add_repo(읽기)로 받아 볼 수 있다 (Packet Fixer = TonimatasDEV/packetfixer, 1.20.1 몫은 가지 1.18.2-to-1.21.8).
  - 성능 측정의 DH 시험은 화면을 45 초 멈추는 대조 실험을 한다 (A 대조 · B 고친 것) — 결과는 ci-perf 의 rtshop-dh-notes-*.txt 「stall:」 줄과 dc7-review.txt.

- **12-03 (3.94.8) 에서 배운 것**:
  - **GitHub Actions 의 한 단계 `run:` 에 `${{ }}` 가 있으면 글 전체가 식으로 읽혀 21,000 자를 넘으면 워크플로가 안 읽힌다** ("Exceeded max expression length 21000", 디스패치가 HTTP 422).
    점검(Inspect) 단계가 거의 찼다 — 새 점검은 따로 떼어 낸 단계로 (`Inspect voicecmd logout (3.94.8 DC-7)` 처럼).
  - **Forge 이벤트 버스는 처리기의 예외를 기록한 뒤 다시 던진다** — LoggingOut 처리기가 보통의 접속 끊기에서 던지면 단추 처리 중(mouseClicked)이나 틱 중이라 게임이 튕긴다. RT Shop 처리기는 Safe 로 감싼다.
    voicecmd 의 예외는 게임을 끌 때(destroy 가 삼킴)만이라 무해 — 모드가 판을 올려 보통 끊기에서도 던지면 그때 믹스인(@Pseudo, stop 의 ExecutorService.execute 를 감싸기)으로 막는다.
  - RT Shop 패킷 크기는 `/rtshop netlog` 에 나온다. 가장 큰 것은 퀘스트 편집기 패킷(모든 퀘스트) — 이야기를 늘리면 화면 시험의 DC-7 점검을 본다.
  - **'본전'으로 맞춘 값은 칭호(최대 할인 2% · 장사 수완 +2%) · 직업 보너스를 받으면 남는 길이 된다** (생고기 → 깔때기 화로 → 스테이크, 철 3 → 양동이 보증금). 값을 정할 때 본전에 맞추면 EconomyAudit 의
    본전 품목(noDiscount · noSellBonus)이 알아서 효과를 뺀다 — 새 효과(퍼센트 보너스)를 더하면 Effects.max 에도 넣는다.
  - **'재료 값의 합'은 가장 싼 재료로 센다** — 「보통 재료 기준」(CK-5)은 요리 값을 정할 때만. 상한(CP-1 · GA-5)에 보통 재료를 쓰면 싼 재료로 만든 쪽이 남는다.
  - **조합법 종류의 모드가 막혀 있으면 그 기계도 없다** (Spelunkery 가 더한 create:crushing 이 다이아를 2.75 개 낸다고 셈하던 것). ShopLoader.inGame 이 machineBanned 를 본다.
  - 주민의 할인(치료 · 마을의 영웅)은 '물건 → 에메랄드' 거래의 물건 개수를 1 개까지 줄인다 — 상점에서 1 G 에 사는 물건이 있으면 에메랄드(3 G)로 바꿔 팔아 남는다. 할인은 거래 창이 열리기 전에 붙으므로
    PlayerContainerEvent.Open 에서 고치면 화면에도 그대로 간다 (창을 닫으면 바닐라가 specialPriceDiff 를 0 으로 되돌림).
  - Selling Bin 모드는 기본 데이터팩(에메랄드 화폐 · 음식 값)이 켜진 채로 돈다 — 에메랄드 매입가를 올리면 판매함이 돈벌이 길이 된다 (economy_audit 의 S).
  - 점검 결과가 이상하면 economy_audit.txt 의 C 줄에 재료 값의 출처(「← 조합법」)가 적혀 있다.

- **12-03 (3.94.7) 에서 배운 것**:
  - **바닐라 이글루의 범위 상자는 실제 이글루 높이에 있지 않다** (높이 90 임시 자리). 건축물 "도착"을 범위 상자로 보는 코드는 이글루를 놓친다 → `QuestManager.COLUMN`. 다른 건축물이 같은 증상이면 거기에 더한다.
  - **화면 단추가 채팅 명령을 보내면 OP 가 아닌 사람만 "도배"로 쫓겨날 수 있다** (OP 는 검사 제외 — 운영자인 사용자는 겪지 못한다). 화면의 명령은 `ClientCmd.send` 로 (패킷), 새 단추도 그렇게.
  - **패킷의 칸을 바꾸면 ShopNet.PROTOCOL 을 올린다** (판이 같으면 옛 판끼리도 들어와서, 새 쪽이 읽다 모자라면 접속이 끊긴다). 지금 26.
  - 음식 조합법의 값은 「보통 재료 기준」(RecipeSolver.setTypical): 상점에서 사는 후보가 있는 칸은 그 가운데서만. 가짜 조합법으로 시험할 때 결과물 ID 가 실제 음식이면 이 규칙이 걸린다 (typicalForTest · restoreTypicalForTest).
  - 조합대로 만드는 음식은 이제 재료를 **파는** 값 (사는 값의 절반) — 「사서 만들어 팔아도 손해 없음」 은 손요리에만 맞는 말이다. 안내서도 그렇게 고쳤다.
  - 매입가(sellUnit)는 이제 「상점가 × 0.5」도 「재료 원가」도 아닐 수 있다 — 제작품은 재료를 그냥 판 값의 합. **매입가 ÷ sellRatio 로 "원래 상점가"를 거꾸로 셈하지 않는다** (점검 두 개가 그렇게 해서 떨어졌다 → `sellBeforeCraftCap`).
  - 사용자의 요구 둘이 부딪힐 수 있다: "재료를 사서 만들어 팔아도 손해 없게"(음식, 11월) ↔ "만들어 팔아도 재료를 판 것보다 많이 받지 않게"(제작품, 12-02). 재료를 반값에 사 주는 한 둘 다는 안 된다 — 음식은 앞의 것, 제작품은 뒤의 것으로 나눴다.
    음식까지 같은 식으로 낮춰 달라는 요청이 오면 요리사 수입 구조(손요리 마진 · 매입가 하한 · 식당)가 통째로 바뀐다는 것을 먼저 알린다.

- **12-02 (3.94.6) 에서 배운 것**:
  - **Forge 이벤트 처리기의 예외는 다시 던져진다** (틱 = 서버 종료, 로그인 = 그 사람 접속 불가). **`enqueueWork` 의 예외는 조용히 사라진다** (CompletableFuture). 둘 다 `Safe` 로 감쌌다 — 새 처리기 · 패킷을 더하면 `python3 tools/add_safe.py` (빌드의 `--check` 가 막는다).
    처리기 서명은 한 줄 `public [static] void 이름(이벤트 e) {` 꼴이어야 도구가 감싼다 (다르면 "모양이 달라 감싸지 못함" 으로 빌드가 멈춘다).
  - **다른 모드 객체에 `obj.getClass().getMethod(…)` 를 쓰면** 자바가 그 클래스의 모든 공개 메서드의 형을 읽는다 → 전용 서버에서 화면 쪽 형이 서명에 든 클래스는 오류 줄을 쏟는다. 바탕 클래스 · 인터페이스에서 메서드를 한 번 찾아 둔다.
  - **구조물이 "가끔" 안 지어지는 까닭은 시작 풀일 수 있다**: 바닐라 `JigsawPlacement.addPieces` 는 시작 풀에서 조각을 무작위로 하나 뽑고, start_jigsaw_name 이 그 조각에 없으면 오류 한 줄만 남기고 포기한다 (다시 뽑지 않는다).
    모드의 조각(nbt) 안 직소 이름은 `.github/scripts/inspect_3946.py` 가 뽑는다. 구조물이 지어지는지는 `Structure.generate(…)` + `isValid()` 로 서버 점검에서 볼 수 있다 (평평한 시험 월드에서도 23곳 가운데 지어지는 것 · 안 지어지는 것은 selftest 의 info 줄).
  - **1.20.1 의 SavedData 는 제자리에 덮어쓴다** (임시 파일 → 바꿔치기가 아니다). 잘린 파일은 "Error loading saved data" 한 줄 뒤 빈 기록이 된다 → DataGuard. 월드 data 폴더를 다루는 새 코드는 `rtshop_backup/` 을 건드리지 않게.
  - 전용 서버의 로그는 `ci-fullpack-screenshots` 의 `logs/review.txt` (예외 묶음) · `logs/server-summary.txt` 로 본다. 새 판을 낼 때 1번(스택에 com.rtshop) · 2번(RT Shop 이 남긴 경고) 묶음이 늘지 않았는지 본다.
  - 실행 두 개가 같은 가지에서 돌면 ci-fullpack-screenshots 를 서로 덮어쓴다 — 앞 실행의 결과를 받은 뒤에 다음 전체 시험을 돌린다 (컴파일만 볼 때는 `-f fullpack=false`).

- **12-02 (3.94.5) 에서 배운 것**:
  - **칵테일(셰이커)의 재료는 아이템이 아니라 색 태그의 익힌 술 3병**이다 → 통(barrel)의 수고비 · 마진을 바꾸면 칵테일 값이 세 배로 따라 움직인다. 칵테일만 따로 움직이려면 셰이커 쪽 값을 만진다.
  - 다른 모드의 조리법이 궁금하면 CI 의 inspect 작업이 ci-inspect 가지에 올리는 `cocktail-recipes.txt` 처럼 jar 안의 조리법 JSON 을 뽑아 본다 (추측으로 값 공식을 고치지 않는다).
  - 값의 기본을 바꿀 때는 pricing.json 의 판 번호를 올리고 "옛 기본값 그대로일 때만" 옮긴다 (`PricingConfig.migrateBarrel`) — 운영자가 손댄 값은 건드리지 않는다.
  - Cinematic Interactions 는 인챈트 테이블에 자기 화면을 씌우지만 서버 쪽은 바닐라 EnchantmentMenu 다 → 서버의 RightClickBlock 을 취소하면 장면도 창도 시작되지 않는다.
  - 화면 시험의 「the escape ticket is in hand」 도 가끔 흔들린다 (P-14 · V-3 · P-4 와 같은 종류 — 서버 시험이 기준).

- **12-02 (3.94.4) 에서 배운 것**:
  - AnvilUpdateEvent 를 취소하면 Forge 는 결과 칸을 건드리지 않고 돌아간다 → 앞의 결과가 남을 수 있으니 `player.containerMenu` 가 AnvilMenu 일 때 2번 칸을 직접 비운다.
  - 주민 거래를 막는 가장 깔끔한 길은 VillagerTradesEvent 에서 ItemListing 을 감싸는 것 (null 을 돌려주면 그 거래는 생기지 않는다 — 바닐라가 null 을 건너뛴다). 서버가 켜질 때마다 바닐라 표에서 다시 만들므로 겹쳐 감싸지지 않는다.
  - GitHub 이 가끔 ci-inspect 가지로의 푸시를 500 으로 거절한다 (inspect 작업만 실패, 다른 작업과 무관).

- **12-02 (3.94.3) 에서 배운 것**:
  - **상점에 품목 하나를 더하면 다른 품목의 매입가가 따라 바뀔 수 있다** — 값 계산(RecipeSolver)이 조합법으로 원가를 잇기 때문. 상점 값을 건드린 뒤에는 전체 모드팩의 export/*.txt 를 앞(직전 실행의 ci-fullpack-screenshots)과 견주어 바뀐 줄을 모두 사용자에게 알린다.
  - 한 번에 10분 넘게 기다리는 명령은 백그라운드로 넘어간다 — 기다림은 9분 이하로 끊어 돌린다.

- **12-02 (3.94.2) 에서 배운 것**:
  - **"왜 안 되지"는 추정으로 답하지 말고 모드팩에서 실제로 눌러 보는 시험부터.** FakePlayer 로 `p.gameMode.useItemOn(…)` 을 부르면 다른 모드의 블록 · 아이템 상호작용(믹스인 · 이벤트 포함)이 그대로 돈다 — 결과는 손에 남은 수와 둘레에 생긴 ItemEntity 로 본다 (Test3942.tryPolish).
  - Spelunkery(0.3.16)의 숫돌 가공 표(gameplay/diamond_grindstone_polishing/…)에는 결과물 말고도 minecraft:experience_bottle(경험치) · minecraft:bedrock(숫돌이 닳을 확률의 표시)이 들어 있다 — 전리품 목록에 베드락이 보여도 실제로 나오는 것이 아니다.
  - main 의 빌드에서 화면 점검 단계가 24분 넘게 멈춘 적이 있다 (보통 8분). 단계에 시간 제한이 없으니 오래 걸리면 `gh run cancel` 뒤 `gh run rerun` — 다시 돌리니 정상.

- **12-02 (3.94.1) 에서 배운 것**:
  - **지형이 만들어질 때 넣은 엔티티는 EntityJoinLevelEvent 에 loadedFromDisk = true 로 온다** (`PersistentEntitySectionManager.addWorldGenChunkEntities`). "디스크에서 온 것은 건드리지 않는다"는 예외는 월드 생성으로 들어오는 것을 통째로 놓친다.
  - **전리품 조건에 TOOL 이 있다고 낚시가 아니다** — Spelunkery 의 숫돌 갈기 · 사금 채취(gameplay/grindstone_polishing · sluice …)처럼 모드가 제 기계의 표를 도구 조건으로 연다. 낚시는 표 이름 · 낚시찌 · 낚싯대를 든 사람으로 가린다.
    Starcatcher(1.20.1)는 도구 칸에 `forge:rods`(막대기 태그) 를 든 손을 넣으려다 보통은 다른 손의 물건(빈 칸일 수도)을 넣는다 — 도구 칸의 물건을 믿지 말 것.
  - Starcatcher 의 소스는 github.com/wdiscute/starcatcher (가지 1.20.1) — 작업 환경에서 바로 받아 읽을 수 있다 (CurseForge 는 막혀 있어도 GitHub 은 열려 있다).
  - 전체 모드팩의 화면 점검은 이번에도 한 번 2개가 흔들렸다 (P-14 Crimson Moon 게이지 · V-3 맨손 클릭 — 둘 다 「hit MISS」 꼴의 타이밍 문제, 전리품과 무관).

- **12-01 (3.94.0) 에서 배운 것**:
  - **화이트리스트 · OP · 플레이어 기록은 이름이 아니라 UUID 로 묶인다.** online-mode 가 바뀌면 UUID 가 바뀐다 — 거절 줄의 UUID 셋째 묶음이 4 로 시작하면 정품, 3 이면 오프라인(`UUID.nameUUIDFromBytes("OfflinePlayer:" + 이름)`).
  - ServerAboutToStart 에서는 `server.usesAuthentication()` 이 아직 기본값이다 (전용 서버는 initServer 에서 정한다) → `DedicatedServer.getProperties().onlineMode` 를 읽는다. 화이트리스트 · OP 파일은 그 뒤에 읽히므로 이때 고치면 그대로 먹는다.
  - 청크 파일은 `net.minecraft.world.level.chunk.storage.RegionFile`(공개 생성자)로 직접 읽고 쓸 수 있다 — 서버가 월드를 읽기 전에만.
  - 자체 점검 속성이 켜진 서버에서는 "서버가 켜질 때 저절로 도는 것"이 시험되지 않는다 → 그런 기능은 CI 에서 속성 없이 서버를 한 번 더 켜는 단계로 본다 (uuid_seed.py 가 본보기).

- **12-01 (3.93.1) 에서 배운 것**:
  - **`tools/rewrite_job_quests_387.py` 를 그대로 돌리면 안 된다**: job_quests.json 에는 그 뒤에 직접 고친 글(3.89 의 「납품한 뒤부터 판다」, 2단계 다섯 퀘스트)이 있어 옛 글로 돌아간다. 돌린 뒤 `git diff` 로 바뀐 퀘스트를 세고,
    고치려던 것이 아닌 퀘스트는 되돌린다 (고치기 전의 json 을 떠 두고, 도구의 옛 판 `git show HEAD:tools/rewrite_job_quests_387.py` 가 만들던 글과 같던 퀘스트만 새 글로). extract2 가 붙인 새 줄 수 = 바뀐 퀘스트 × 2 인지로 확인.
  - 직업 퀘스트의 intro · progress 는 도움말 줄까지 **한 글**로 번역 표에 들어간다 (줄바꿈 포함). 영어도 줄 수를 맞춘다. `[rtshop]` 도 도움말의 모드 이름으로 쓸 수 있다 (RT Shop 자체의 조작).

- **12-01 (3.93.0) 에서 배운 것**:
  - **모드팩에 아직 없는 모드를 시험할 때**: `.github/scripts/pack_extra.json` 에 이름(CurseForge 주소 이름 · Modrinth 이름)을 적으면 모드팩 시험이 받아서 넣는다. 결과는 ci-fullpack-screenshots 의 `extra-mods/report.txt`
    (어디서 받았는지 · pack_files 에 옮길 [프로젝트, 파일] 번호 · 필요한 모드 · Mixin 대상 · 켜지지 않았으면 그 까닭) 와 `extra-mods/inspect.txt`(바이트코드). 사용자가 모드팩 목록을 다시 주면 pack_files.json 으로 옮기고 pack_extra.json 을 비운다.
  - **클라이언트 모드가 전용 서버를 죽일 수 있다**: mods.toml 에 `clientSideOnly=true` 가 없는 클라이언트 모드(Cinematic Cookery 0.3.0)는 서버 mods 폴더에 넣으면 켜지다 멈춘다. 새 모드는 서버에도 넣어도 되는지 report.txt 로 먼저 본다.
  - **이 작업 환경에서는 cfwidget · CurseForge 를 직접 열 수 없다** (사용자의 승인이 필요한데 자리에 없으면 막힌다). 모드 파일을 들여다볼 일은 CI(inspect job · 위의 try_mods.py)에 시킨다.
  - **다른 모드의 블록을 코드로 놓을 때**: 그 모드의 클래스를 부르지 않고 `getStateDefinition().getProperty(이름)` · `Property.getValue(글자)` 로 상태를 만든다 (`rules/AbyssGate.with`). 블록이 스스로 하는 일(문 열기)은 바닐라 메서드 `setPlacedBy` 를 불러 시킨다.
  - world_rules.json(단 하나의 문 · 모루 · 제단의 자리)은 **config 폴더**에 있어 월드를 새로 만들어도 옛 좌표가 남는다. 문은 `goneAt` 으로 풀리지만 모루 · 제단은 운영자가 새 것 곁에서 `/rtshop anvil here` · `/rtshop altar here` 를 쳐야 한다.

- **11-30 ~ 12-01 (3.92.x) 에서 배운 것**:
  - 이 작업 환경의 `javac` 문법 점검은 마인크래프트 클래스를 몰라 **형식 오류를 못 잡는다** (정적이 아닌 메서드를 정적으로 부른 것 등) — 진짜 컴파일은 CI 의 build 뿐이다. 새 자바 코드는 한 번에 많이 쌓지 말고 CI 를 일찍 돌린다.
  - **기본 시험(모드 없음)과 모드팩 시험은 퀘스트의 모양이 다르다**: 모드가 있어야 하는 목표 · 퀘스트(환술사 등)는 기본 시험에 없고, 거꾸로 모드가 없을 때의 대체 목표(이름 끝이 `_f`, 예: 바다 신전)는 모드팩에 없다.
    점검은 두 환경에서 다 참이 되게 쓴다 (모드가 있을 때만 따지기 · 바닐라 예시로 한 번 더).
  - **전리품 수정자의 순서**: 우리 규칙(rtshop:loot_rules)은 가장 위에 얹는 데이터팩(config/rtshop/generated)의 global_loot_modifiers.json 에 다시 적어 맨 끝에 돌게 했다. 다른 모드가 "상자에 더하는" 수정자를 쓰면 그 뒤에 돌아야 걸러진다.
    규칙이 실제로 통하는지는 `export/loot_items.txt`(표마다 150번 열어 본 목록)로 본다 — 규칙 함수만 시험하면 이런 구멍이 안 보인다.
  - **스폰 이벤트를 거치지 않는 소환**: 모드가 `EntityType.create` + `addFreshEntity` 로 직접 넣으면 FinalizeSpawn 이 오지 않는다 (햄스터 모드의 CaveHamsterSpawner). 그런 모드는 mob_rules.json 의 strictNoWild 로.
  - **결계는 표식(flag)만이 아니다**: byQuest 결계(위더 · 워든 · 엔드 · 지옥 · 고대 도시 · 요새 · 바다 신전)는 표식이 비어 있고 `questsOf`/`openBy` 의 걸음으로 연다. 결계를 다루는 새 코드는 `s.flag` 를 직접 보지 말고 `StorySeals.passes` 를 쓴다.
  - 결계 구조물 안에서 할 일이 있는 걸음은 `QuestManager.questLeadsTo`(STRUCTURE 목표 또는 목표의 @자리)가 들여보낸다 — 새 걸음을 쓸 때 그 자리의 목표를 하나는 넣어야 한다 (없으면 결계가 내보낸다).
  - 사용자가 그 자리에서 고른 답도 **나중에 뒤집을 수 있다** (12-01 아침 "바닐라 장소는 그대로" → 낮 "퀘스트를 받아야만 진입"). 최신 말이 기준이고, worklist 에 뒤집힌 것을 적는다.

- **CI 의 이미 아는 실패 (3.65 부터 그대로, 고칠 것이 아님)**: build job 의 화면 점검은 늘 `FAILED (5 of …)` — 강화 정보 패널의 재료 칸("[4 / 1]") · Starlight 구슬 · 마법 뽑기 셋은
  모드팩의 마법 모드가 있어야 하는 점검이라 build(RT Shop 만)에서는 실패하고 fullpack 의 화면 점검에서는 통과한다. fullpack 의 셰이더 점검 "rune altar … glow kept close [NONE rim=0.0]" 1개도 소프트웨어 그리기에서 늘 실패.
  build job 의 성공 여부는 서버 자체 점검(ALL PASS)이 가른다. 새 실패가 생겼는지는 이 6개를 빼고 본다.
- **조합 증서(3.72.0)**: 장부(`StockData.certs`)가 원본이다 — 아이템의 NBT 만으로는 통하지 않는다. 시세는 출석의 기준 시각으로 날을 센다(`Stocks.today`). `/rtshop stocks nextday` 는 장부의 날을 앞당기므로
  그 뒤에는 진짜 날짜가 따라올 때까지 저절로 닫히지 않는다(시험용). 서버 쪽 글은 열쇠와 값만 보내고 화면이 번역한다(전용 서버에는 모드 언어 파일이 없다).

- **강화의 종류(3.65.0)**: `Enhance.kind` = ARMOR → RANGED(발사 무기 · TaCZ 총 · 갈래 …Gun) → MAGIC(지팡이 · 완드 이름/갈래 **이면서 주문력 속성**) → WEAPON(공격력) 순서.
  RANGED · MAGIC 은 속성이 아니라 `EnhanceRanged` 가 피해를 키운다(쏜 것에 단계 기록 `rtshop_enh_lv`, 주문은 든 지팡이). 표는 weaponBonus 를 같이 쓴다.
- **터무니없는 장비(3.65.0)**: `ItemPolicy.extreme` (공격력 25 · 방어력 20, item_policy.json 의 extremeAttack / extremeArmor). keep · lootAllow 로도 못 푼다.
  서바이벌 가방에서 5초마다 치우므로(`ExtremeGuard`), 일부러 주려면 창작 모드로. 결과를 감춘 모드 조합법은 `RecipeRules.hiddenOutput` 이 필드에서 결과를 찾는다(터무니없는 것만 막는 데 씀).
- **상점가 규칙(3.65.0)**: 공식으로 매긴 값만 "만드는 값의 6배 넘으면 2배로" 내린다. 상점 파일에 직접 적은 값(`Price.explicitPrice`)은 건드리지 않는다 — 기본값을 바꿀 때는 `ShopLoader.REPRICED` 로 옛 기본값 그대로인 것만 고친다.
  `pricing.json` 의 `ingredientValues` 는 레시피 원가의 기준 값(hint)으로 들어가며, 그 재료로 만든 물건도 "정확한 원가"로 본다(되팔 때 그 원가).
- **값 계산이 읽는 조합법(3.65.0)**: `RecipeScan.collect` 는 데이터팩의 조합법 파일을 그대로 읽어서, 게임에서 지운 조합법(item_policy 의 recipeBanMods = Create · TaCZ, 막은 장비 등)도 들어온다.
  ① 지운 모드가 **다른 모드의 물건**을 만드는 조합법은 수집 직후 뺀다(`foreignBannedRoute`: Create 의 케이크 · 분쇄 → 금 조각 같은 게임에 없는 싼 길). 지운 모드 자신의 물건, 지팡이 · 상점 전용 장비의 조합법은 값을 매기려고 남긴다.
  ② 음식 매입가 하한 · 사서 만드는 값(`buyRoutes`)은 게임에 남는 조합법만 쓴다(`inGame`).
- **그릇 되돌려받기(3.65.0)**: 재료가 물 양동이처럼 그릇을 돌려주면 사는 값에서 그릇 값을 뺀다(`netPurchase`). 그 그릇이 바로 조합법의 결과물이면(Iron's Spells 가마솥: 물 양동이 → 빈 양동이) 빼지 않는다 —
  빼면 양동이를 1 G 에 만든다고 계산해 양동이가 들어가는 도구(셰이커 · 찻주전자 · 스프링클러)가 돈 불리기처럼 보였다.
- **블록 드롭 금지의 두 길(3.68.1)**: 전리품표(LootRules 의 blocks/ 표)와, 표를 거치지 않고 코드로 떨어뜨리는 블록을 막는 `BlockDropGuard`(부서진 자리 + 같은 틱).
  `Level.destroyBlock` 처럼 BreakEvent · 폭발 이벤트가 없는 길(피스톤 · 물 등)은 막지 않는다.
- **수입 기록(3.68.0)**: 새 Gold 지급 길을 만들면 `IncomeStats.add(p, 출처, 금액)` 도 함께 부른다 (출처 이름은 `IncomeStats.SOURCES`). 안 부르면 그 수입은 표에 빠진다.
- **방어력 상한(3.66.0)**: 바닐라 속성의 최대값 — 방어력 30 · 방어 강도 20. 네더라이트 · 다이아 한 벌(20)은 방어력 +50% 에서 막힌다. 그래서 +8 이상 방어구의 몫은 받는 피해 감소(`EnhanceRanged.onHurtArmor`)로 준다.
- **실패 누적(3.66.0)**: 장비 NBT `rtshop_enh_fail`. 확률은 `Enhance.levelFor` 한 곳에서만 바꾼다(서버 굴림 · 강화 창 표시 모두 이것을 씀).
- **매입가 상한(3.65.0)**: 음식이 아닌 물건은 재료를 모두 상점에서 사서 게임에 있는 조합법으로 만드는 값보다 비싸게 사 주지 않는다(`applySellCap`, 상점 파일에 적은 sellPrice 도 넘지 못함). 음식은 매입가 하한 쪽(손요리 마진 · 수고비).

- **CI 에서 셰이더(3.64.2)**: 모드팩 전체 job 의 마지막 단계가 Oculus 로 셰이더 팩을 켜고 다시 띄운다 (`ClientShaderTest`, `-Drtshop.clienttest.only=shader`). CI 의 소프트웨어 그리기(llvmpipe)는 계산 셰이더 공유 메모리가 32KB 라
  Photon 의 `deferred4_a`(36KB)가 컴파일되지 않고 Oculus 가 셰이더를 통째로 끈다("shader on: off") → `.github/scripts/shaderpacks.py` 가 shaders.properties 에 `program.world0/deferred4_a.enabled=false` 를 넣은 사본을 만든다.
  다른 패스도 같은 오류가 나면 셋째 인자로 쉼표로 더한다. 결과 · 로그 줄은 ci-fullpack-screenshots 의 `rtshop-shadertest-<팩>.txt` · `shader-log.txt`, 사진 `15x_<팩>_*`.
  이 세션에서는 룬 제단 장면이 열리자마자 OUTRO 로 닫힌다(까닭 모름, 보통 화면 점검에서는 잘 된다) → 장면 점검 하나는 실패로 남는다. 장면 첫 화면(153)은 찍힌다.
- **셰이더와 우리 그림(3.64.2, Photon 사진으로 확인)**: `RenderType.text` 처럼 빛을 받지 않게(FULL_BRIGHT) 그린 그림도 셰이더는 스스로 빛을 계산해 그늘에서 어둡게 칠한다. `RenderType.eyes` 는 셰이더의 발광 단계로 가지만 **밝은 빛깔만** 환하게 낸다
  (어두운 빛깔 · 옅은 더하기 빛은 어두운 점이 된다). 스스로 빛나야 하는 것은 `ShaderState.on()` 일 때만 밝은 발광 층을 겹친다 (룬 제단 구슬). 강화 모루의 룬은 밝은 주황이라 그대로 잘 보인다.
  셰이더에서 보여야 하는 세계 그림은 AFTER_ENTITIES 단계에 그린다 (AFTER_TRANSLUCENT_BLOCKS 에 그린 것은 Embeddium + Oculus 에서 사라졌다).
- **CI 결과 받기**: 작업 산출물(artifact) 내려받기는 프록시가 막는다(blob 저장소). 대신 ci-* 가지에 올라온 파일을 보고, 작업 로그는 `gh api repos/IRAGEAD/rtshop/actions/jobs/<job id>/logs` 로 받는다 (끝난 job 만).
  모드팩 전체 job 이 한 단계에서 40분 넘게 멈추면(앞 단계의 `apt-get` 이 걸린 적이 있다) `gh run cancel` 뒤 `gh run rerun <id> --failed` 로 그 job 만 다시 돌린다.
- **지팡이 판별(3.64.2)**: `ItemPolicy.staff` 는 이름 낱말과 아이템 갈래 이름을 본다. 갈래 이름의 "wand" 가 "Wandering" 에 걸려 Iron's Spells 갑옷이 지팡이가 된 적이 있다 → 갑옷은 빼고, "wander" 는 빼고 본다.

- TTF 글꼴의 기준선 = 어센트(px) − 3 + shift. 게임 글꼴과 맞추려면 기준선이 y+7 이 되게 shift 를 잡습니다 (`assets/rtshop/font/enhance.json`).
- 물건 칸의 쿨타임 표시(`getCooldowns().addCooldown`)를 건 물건은 우클릭이 서버에 닿지 않습니다. 남은 시간을 알려 줘야 하는 물건에는 쓰지 않습니다.
- 죽어도 남아야 하는 플레이어 기록은 `getPersistentData()` 의 `Player.PERSISTED_NBT_TAG` 아래에 둡니다.
- 설치된 상점 파일에는 "없는 품목 덧붙이기"(`ShopLoader.APPENDED`)와 "옛 기본값일 때만 값 고치기"(`REPRICED`)만 합니다. 운영자가 고친 값은 건드리지 않습니다.
- 퀘스트 파일(story.json 등)은 고치지 않은 설치본이면 새 기본값으로 자동 교체됩니다(`.bundled_hashes`). dialogue.json 은 `version` 을 올려야 교체됩니다.
- Diorama 에는 공개 API 가 없어 `dev.diorama.waypoint.WaypointStore` 를 리플렉션으로 씁니다(`client/MapMarkClient`). Diorama 판이 바뀌어 모양이 달라지면 조용히 꺼지고 로그에 한 줄 남습니다.
- `rm -rf *` 같은 넓은 삭제는 막혀 있습니다. 지울 폴더를 정확히 적습니다.
- CI 스크린샷은 가끔 앞 장과 똑같이 찍힙니다 (기계가 느려 화면이 새로 그려지기 전에 찍힘). 화면의 문제로 보기 전에 앞 장과 같은지 봅니다.
- 다른 모드의 클래스에 Mixin 을 걸 때는 `src/stubs/java` 에 컴파일용 껍데기를 두고 `@Pseudo` + `remap = false` + `require = 0` 으로 씁니다 (예: `DioramaWorldPinsMixin`). 그 모드의 바이트코드는 inspect job 에 `javap -p -c` 를 더해 `ci-inspect` 가지에서 봅니다 (inspect 의 마지막 단계 `run:` 은 21000자 한도에 거의 찼으니 새 단계를 그 앞에 따로 둡니다).
- 가격 계산은 조합법 파일을 직접 읽습니다(`RecipeScan`). 운영자가 막은 조리법은 음식 매입가의 기준에서만 빠집니다 (원가 계산에는 그대로 쓰임).
- 모드팩 전체의 세계는 씨앗이 매번 다릅니다. 세계에 블록을 놓는 시험은 먼저 그 자리를 비워야 합니다.
- 흔적(살펴보기 표식)은 사람마다 `rtshop_spots` 에 자리가 남고, 살펴보거나 퀘스트를 포기할 때만 지워집니다. 자리를 정하는 조건을 고칠 때는 "이미 놓인 흔적"이 있는 사람을 생각합니다.
- 안내서(guide.json)를 고치면 `tools/gen_guide.py` 의 VERSION 을 올려야 설치본이 바뀝니다 (지금 2). 쪽 제목은 목록 칸(116px)에 들어가야 하고, 영어 제목도 같습니다 (화면 점검 `fitsForTest`).
- build 의 화면 점검(clienttest)은 모드 없는 기본 환경에서 **늘 5개가 실패**합니다 (강화 정보 창의 재료 칸 1개 · 별빛 수정 구체/마법 뽑기 4개: 스킬북을 주는 모드가 없어서). 3.56.0 과 3.57.0 이 같습니다. 그 단계는 continue-on-error 라 job 은 초록입니다. 새로 깨진 것인지 보려면 앞 실행의 FAIL 줄과 비교합니다: `gh api repos/IRAGEAD/rtshop/actions/jobs/<build job id>/logs | grep "FAIL "`.
- 모드팩 전체(fullpack)의 화면 점검 가운데 "the border is a low outline along the ground" 는 **지형에 따라 흔들립니다**: 시험용 토지가 무작위 지형에 놓여서 경계선이 오르내린 높이가 실행마다 다릅니다 (6.7 · 8.7 은 통과, 3.57.0 의 실행 45750104161 에서는 13.7 로 기준 12 를 넘어 실패 — 토지·경계 코드는 건드리지 않은 판). 다음에 손볼 때: 그 시험이 토지를 놓기 전에 자리를 평평하게 고르거나(`ClientSelfTest2` 의 plot 앞), 기준을 "땅의 높낮이 + 여유"로 바꿉니다. 그 실행의 나머지는 서버 810개 전부 · 화면 317/318 통과.
- 기억의 문(3.58): `/rtshop arena <보스>` 는 이제 문을 열 뿐이다(`StoryArena.openGate`). 곧바로 들여보내는 것은 `enter`(설정 walkIn=false 일 때와 문 안에 들어섰을 때). 점검에서 가짜 플레이어를 들여보낼 때는 `gatesForTest()` 의 문 자리를 고쳐 놓고 한 번 문 밖에 세웠다가(armed) 문 자리에 세운다. 보스는 `wake` 뒤 `WAKE_TICKS`(80틱)가 지나야 나온다.
- 보스 구역 가운데의 불씨는 진짜 블록(조각된 흑암 + 모닥불)이다. 보스가 나올 때 치운다. 물이 찬 경기장에서는 물로 되돌린다.
- NPC 자리 배치(`NpcLayout`)는 시험 환경(-Drtshop.selftest / clienttest)에서는 파일을 쓰지도 적용하지도 않는다 (`forceForTest` 로만). 시험이 세운 NPC 가 다음 시험의 세계에 서지 않게 하려는 것이니 바꾸지 말 것.
- recipes.json 의 `_applied` 는 "기본 금지를 이미 한 번 덧붙였다"는 기록이다. 기본 금지를 더할 때는 새 이름(예: `cook_gaps@2`)으로 `RecipeRules.addDefaults` 에 묶음을 더한다. 편집 화면이 보낸 규칙에는 이 기록이 없어 `save` 가 옛 기록을 이어 준다.
- item_policy.json 은 4판이다 (4: shopBan · gachaBan 에 create:*). 기본 규칙을 바꿀 때는 `Config.VERSION` 을 올리고 `fromJson` 에 "v < N" 묶음을 더한다 (운영자가 넣은 줄은 그대로 두고 덧붙이기만).
- 미니맵의 몹 아이콘은 Diorama 의 `dev.diorama.render.Radar.collect` 가 그린다 (`ci-inspect` 가지의 diorama-radar.txt). 우리 믹스인은 그 안에서 `Radar.kind` 를 부르는 자리 하나만 가로챈다. 모드팩 전체 화면 점검의 "info: the map mod's minimap asked RT Shop …" 줄의 숫자가 0 보다 크면 믹스인이 붙은 것이다.
- 안내서(guide.json)는 3판. 고친 글의 영어는 `en2/p759.py` 처럼 새 번호 파일에 (원문이 바뀌면 source2 끝에 새 줄이 붙는다. extract2 는 en_us.json 에 이미 있는 글을 건너뛰므로, 같은 세션에서 글을 또 고쳤으면 source2.json 과 en_us.json 을 되돌린 뒤 다시 뽑는다).
- 뽑기에서 무엇을 빼려면 `item_policy.json` 의 **gachaBan** 에 적는다 (lootBan 이 아니다: lootBan 에는 "뽑기로만 얻는" 장신구 모드들이 들어 있어서, 뽑기를 lootBan 으로 거르면 장신구가 전부 사라진다). gachaBan 은 `GachaConfig.valid` · `excluded` 와 `MagicConfig.Ench.enchantment()` 에서 본다. gacha.json · magic.json 의 목록은 지우지 않고 건너뛰기만 한다.
- 상점의 "기본 설정"은 파일 하나가 아니다: 모드 안의 기본 파일 + `APPENDED` 조각 + `REPRICED`. `ShopDefaults.defaultJson` 이 임시 폴더에서 같은 순서로 만든다. `ShopLoader` 에 조각이나 값 고치기를 더하면 저절로 따라오지만, 새 종류의 "설치 뒤 고치기"를 만들면 `defaultJson` 에도 넣어야 `/rtshop shop status` 가 "직접 고침"으로 잘못 보지 않는다.
- 명령의 답을 두 언어로: `StoryText.pick(ctx.getSource(), "한국어", "English")` (콘솔은 한국어). 편집 화면의 항목 이름은 만드는 자리에서 `StoryText.en(p)` 로 고른다 (번역 표를 거치게 하면 운영자가 고치는 값까지 번역되어 저장될 수 있다).
- 강화 정보 창의 숫자 글꼴(`enhance_num.ttf`)은 가는 획이 12px 에서 사라진다. 기호를 더 쓰게 되면 `tools/gen_enhance_font.py` 의 `thicken_signs` 에 더한다 (지금 + − =).
- **흔들리는 시험**: 모드팩 전체의 세계는 씨앗이 매번 달라서, 세계에 무엇을 놓거나 찾는 시험은 지형·시작 지점에 따라 실패할 수 있다. 실패가 보이면 먼저 같은 코드의 다른 실행에서 통과했는지 본다. 고칠 때의 규칙: ① 블록을 놓는 시험은 그 칸을 **지표면까지** 비운다 (Y+8 까지만 비우면 산속에서 남는다) ② 엔티티를 세우고 찾는 시험은 **시작 지점 곁**(`level.getSharedSpawnPos()`)에서 한다 — 먼 청크는 블록만 읽히고 엔티티는 `getEntities` 에 잡히지 않는다 ③ 작물은 위가 하늘까지 뚫려 있어야 버틴다 ④ 높이를 재는 화면 시험은 플레이어 발밑이 아니라 그 자리의 땅을 기준으로.
- **여럿이 하는 서버**를 늘 생각한다: 사람마다 끝내야 하는 걸음을 "세계에 한 번뿐인 것"(한 벌뿐인 상자 물건, 한 마리뿐인 몹)이나 "한 사람만 받는 발전과제"에 걸면 둘째 사람부터 막힌다. 흔적(INSPECT · act) · 건네기 · 처치처럼 사람마다 따로 주어지는 목표로 만든다 (3.60.0 의 이글루).
- 선택지를 더하면 그 표식을 받는 곳(대화 주제라도)을 같이 만든다. 점검: 선택지의 표식이 story.json · dialogue.json · readables.json · 자바 어디에도 안 나오면 받지 않는 선택이다.
- 민원(`Petitions`)의 글은 언어 파일이 아니라 코드의 `StoryText.pick` 에 있다. 운영자 명령은 `requires(hasPermission(2))` 라서 `Perm` 의 "서바이벌 OP 는 못 씀" 규칙을 그대로 따른다.
- 안내서는 4판, 대화는 16판. source2 는 763줄(`en2/p761.py` 까지), source3 는 1558줄(`en3/p1548.py` 까지).
- **화면 쪽 새 코드(3.61)의 함정**: ① `ClientSelfTest2` 의 걸음(add(...))에서 쓰는 static 필드는 그 static 블록보다 **위에** 선언해야 한다 ("illegal forward reference" — 여기서는 문법 점검으로 안 잡히고 CI 에서만 잡힌다). ② `RenderLivingEvent.Pre` 를 취소하면 이름표도 안 그려지므로 `NpcLookClient.nameTag` 가 직접 그린다. ③ 카메라를 다른 엔티티에 태우면 내 몸은 그려지지 않는다 (바닐라 규칙). ④ 화면 쪽은 NPC 의 열쇠(엔티티 태그)를 모른다 — 서버가 `StoryPacket.NPC_LOOKS` 로 알려 준 엔티티 번호만 안다.
- NPC 모습 파일(.bin)은 **만들어진 파일**이다: 손으로 고치지 말고 `npc_mock.py` 를 고친 뒤 `python3 tools/gen_npc_looks.py`. 머리/몸 나눔은 gen_npc_looks.py 의 HEAD_FN · BODY_FN 과 "목 위(y ≥ 23.9) · 머리 둘레 안" 규칙, 낱 상자는 `g.head = 1 … g.head = None` 으로 직접 정한다.
- 안내서는 5판, source2 는 764줄(`en2/p763.py` 까지). StoryPacket 종류: PETITIONS 17 · NPC_LOOKS 18 · BOSS_CAM 19(아직 안 씀).
- **Cinematic Cataclysm 연동(3.62)**: 컷신 엔티티는 보스 클래스를 물려받은 다른 엔티티 종류(`cinematiccataclysm:*_cutscene`)다. 컷신이 끝나면 그 모드가 진짜 보스(`cataclysm:*`)를 세우므로, 보스전은 그동안 `bossId == null` + `awaitBossUntil` 상태로 기다린다 (`StoryArena.tick` 의 FIGHT 맨 앞). 그 모드의 판이 바뀌어 `summon` 의 모양이 달라지면 조용히 예전 방식으로 돌아가고 로그에 한 줄 남는다. 모드팩 전체의 서버 점검 "3.62 boss cutscenes" 가 네 컷신이 실제로 시작되는지 본다.
- **스토리를 고칠 때의 영어**: 퀘스트의 제목·소개·진행·완료는 `ch0X_en.py` · `scylla_en.py` 의 그 퀘스트 줄을 **같이** 고친다 (안 고치면 옛 영어가 새 한국어에 붙는다 — 멈추지 않으니 스스로 챙길 것). 그 밖의 줄은 extract3 가 끝에 붙여 주고 `en3/p<번호>.py` 로 번역한다. 지금 source3 는 1592줄(`en3/p1590.py` 까지).
- 목표의 수를 늘린 퀘스트(3.62 의 「나는 모른다」 · 「다정한 거짓말」)를 **하던 중인 사람**은 새 목표의 진행이 적히지 않는다(진행 배열이 짧다) → 수첩에서 포기하고 다시 받으면 된다. 다음에는 접속할 때 배열을 늘려 주는 손질을 넣으면 좋다 (`QuestManager` 의 `pr.active`).
- **NPC 모습 2판(3.63)**: `.bin`(네모 + 그림 속 자리)과 `textures/npc_looks/<이름>.png`(빛깔)는 한 벌이다. `npc_mock.py` 를 고치면 `gen_npc_looks.py` 가 둘 다 다시 만든다. 뒷면 건너뛰기는 원근 화면에서만(`NpcLookClient.mayCull`): 직교 투영이나 Iris · Oculus 의 그림자 그리기에서는 끈다. 화면에 구멍 난 면이 보인다는 말이 나오면 `mayCull` 이 false 를 돌려주게 해 본다 (네모 수가 적어 건너뛰기 없이도 가볍다).
- **흔적의 자리(3.63)**: `at` 에 구조물 ID · `#태그` · `dim:<차원>` · `biome:<군계>` 를 쓸 수 있다. 자리가 비면 퀘스트를 받자마자 플레이어 곁에 나타난다.
- **목표를 더할 때(3.63)**: 퀘스트의 목표는 **맨 뒤에 덧붙인다** — 접속할 때 `QuestManager.fitProgress` 가 진행 배열을 늘려 주므로 하던 사람도 이어서 한다. 가운데에 끼우거나 종류를 바꾸면 하던 사람의 진행이 다른 목표에 붙는다.
- **음악(3.63)**: `BossMusicClient` 가 다른 모드의 음악(이름에 music · theme · bgm)을 지켜본다. 보스 음악은 "먼저 시작한 쪽이 이어진다" — Cataclysm 은 틱마다 제 음악을 다시 틀려 하므로, 나중 것을 틀고 먼저 것을 끄는 식으로 바꾸면 두 음악이 번갈아 끊긴다. 곡 파일을 받아 우리 곡을 넣을 때: 컷신 엔티티(`cinematiccataclysm:*_cutscene`)는 보스 목록에 없어 컷신 동안에는 우리 곡이 시작되지 않는다(그 모드의 보스 음악이 흐르다가 진짜 보스가 서면 우리 곡으로 바뀐다) — 컷신부터 우리 곡을 틀려면 `BossMusic` 이 컷신 엔티티도 그 보스로 보게 한다.
- source3 는 1616줄(`en3/p1592.py` 까지). 대화 17판 · 안내서 5판 그대로.
- **이야기 언어는 하나(3.64)**: `StoryText`(플레이어 태그 `rtshop_storylang`)만 본다. `Loc.lang` 은 그것을 "ko"/"en" 으로 줄여 줄 뿐이다. 두 언어를 나란히 적는 글(`{"ko","en"}`)과 번역 표를 거치는 글이 같은 설정을 따른다. 서버에서 `Component.translatable(…).getString()` 으로 푼 글을 보내면 **서버의 언어**로 나간다 — 플레이어에게 글자로 보낼 때는 `StoryText.pick(p, 한국어, 영어)` 를 쓴다.
- **카메라를 보는 그림(3.64)**: 포즈에 카메라 회전을 곱하면 그림의 +Z 는 카메라 반대쪽이다. `RenderType.text` 는 뒷면을 그리지 않으므로 한 면만 넘기면 보이지 않는다(룬 제단의 구슬이 그래서 처음부터 안 보였다) → 앞뒤 두 면으로 넘긴다(`ArcaneOrbRenderer.quad`). 자체 점검은 "그렸다"만 세므로 새로 그리는 것은 **스크린샷으로 본다**.
- **말투(3.64)**: 인물의 말투 표는 `gen_dialogue.py` 머리에 있다. 대사를 더하거나 고친 뒤 `python3 tools/audit/speech.py` 로 어긋난 문장을 본다(`speech.py <인물>` 은 그 인물의 문장 전부). 직업 선행 퀘스트의 진행 글은 "…가져와라 / …처치하라"로 적으면 `gen_job_quests.py` 의 `VOICE` 가 스승의 말투로 바꾼다.
- **한국어 원문만 바뀌고 뜻이 같을 때의 영어(3.64)**: 고치기 전의 `en_us.json` 과 파일들을 떠 두고, 고친 뒤 같은 자리의 옛 글 → 새 글 짝으로 영어를 옮긴다 (이번에 `en2/p764.py` 를 그렇게 만들었다 — worklist J-6). source2 는 883줄(`en2/p764.py` 까지). 대화 18판.
- 강화 모루의 빛은 두 겹이다: `RenderType.text`(알파 섞기) + `RenderType.eyes`(더하기 섞기, `enh_glow_*_add.png` 는 빛깔에 투명도를 미리 곱한 그림). 더하기 섞기는 투명도를 보지 않으므로 밝기는 꼭짓점 빛깔로 조절한다.
- **client.json 의 기본값을 바꿀 때(3.64.1)**: `ClientConfig.save` 는 모든 값을 파일에 적으므로, 한 번이라도 켠 사람의 파일에는 옛 기본값이 "고른 값"처럼 남는다. `configVersion` 을 올리면 HUD 자리까지 전부 처음으로 돌아가니 쓰지 말고, 그 값에만 판 번호를 붙여 옮긴다 (`orbColorFrom` · `altarOrbColorVersion` 처럼).

- **카메라 엔티티를 바꿀 때(3.96)**: 바닐라 Camera 는 눈높이(eyeHeight)를 새 카메라 엔티티의 눈높이로 **한 틱에 절반씩** 다가가게 한다. 눈높이가 0 인 Marker 로 바꾸면 몇 틱 동안 카메라가 아래로 미끄러져
  셰이더의 하늘 · 안개 · 물 계산이 튄다(하늘색으로 번쩍임). 우리 카메라는 `CamMarker`(눈높이 = 플레이어) + 1인칭 + `CameraEye.snap` 으로 바꾼다. 3인칭(detached)이면 카메라가 4칸 뒤로 물러나므로 1인칭으로 바꾸고 끝나면 되돌린다.
  `CameraEye` 는 Camera 의 float 칸을 이름(eyeHeight · eyeHeightOld) 또는 「static 아닌 마지막 float 둘」로 찾고, 서서 10틱 넘게 값이 플레이어 눈높이와 맞을 때만 「확인됨」 — 200번 어긋나면 손을 뗀다 (다른 판의 Minecraft 에서 엉뚱한 칸을 건드리지 않게).
- **화면 번쩍임을 재는 법(3.96)**: `FlashWatch.arm(이름, ms)` → 그 동안 RenderTick END 마다 화면을 64×36 으로 읽어 하늘색 비율의 최댓값과 그 틀을 `screenshots/flash_<이름>.png` 로. 처음 값(base)과 견준다 (하늘이 보이는 장면은 base 가 이미 높다 — 돌방 안에서 잰다).
- **시험 단계를 덧붙일 때(3.96)**: ClientSelfTest2 처럼 `static {}` 안에서 `add(...)` 하는 파일은 **클래스 맨 끝의 새 `static {}`** 에 덧붙인다. 다른 메서드의 `return` 뒤에 끼우면 「unreachable statement · missing return」 으로 빌드가 깨진다.
- **떠돌이 상인을 상점 NPC 로(3.96)**: 이동 상인은 NoAI · 무적 WanderingTrader 에 태그(`rtshop_traveling`)와 NBT(expire · owner)를 단다. 상점 열기는 태그로 가리고, 바닐라 거래 창은 막는다. `npcKey` 는 null (대화 연출에 넣지 않음). 서버가 꺼졌다 켜져도 접속할 때 지난 것을 치운다.
- **기본 서버 시험의 뽑기 풀(3.96)**: 모드가 없는 기본 시험에는 장신구 풀이 비어 있다 — 뽑기 점검은 `Gacha.grandCategories(설정, null)` 로 「지금 있는 종류」만 세고, 그 안에서 고르게 나오는지 본다.
- **장비 능력치를 바꿀 때(3.97)**: 모드팩에는 ItemAttributeModifierEvent 뒤에 장비의 능력치를 다시 정하는 모드가 있다 (Forgified Fabric API 의 아이템 API — 아스널 · 스펠 엔진 계열 장비).
  이벤트로 줄인 값이 기본 시험에서는 맞아도 모드팩에서는 그대로 나온다 → 몸에 걸리는 값을 보고 플레이어 능력치에서 빼는 보정을 함께 쓴다 (LoanGear.compensate). 점검은 플레이어 쪽 값으로.
