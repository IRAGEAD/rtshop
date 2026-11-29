# 모드팩 성능 (3.70.0 ~, 사용자 요청 11-27 16:26 "모드팩의 성능을 최적화하는 것을 최우선 작업", 16:30 "최적화를 최대한 진행하되, 퀄리티 감소를 최소화")

## 1. 재는 법 (CI 의 perf job, 테스트 가지에서만)

- (3.88: Arcane Vortex 는 사용자가 모드팩에서 뺐다 — 아래의 noav 측정은 그때의 기록) 모드팩 전체(`pack_files.json` + overrides 의 Arcane Vortex · Iron's Spells)로 **실제 지형의 새 세계**(perfworld, 씨앗 20261127)를 만든다.
  모드팩 overrides 의 다른 파일(dhcompat, 설정 파일)은 CI 에서 받을 수 없어 **각 모드의 기본 설정**으로 잰다.
- 서버: `test/PerfTest` (-Drtshop.perftest=true) — 시작 지점에 RT Shop NPC 24 명 → 가만히 30초(idle) → 멀리 14×14 청크 생성(worldgen) → 몹 150 마리(mobs).
  결과 `rtshop-perf-server.txt` (단계별 MSPT 평균 · p95 · 최대, 청크 생성 속도, 메모리, Arcane Vortex 가 건 고리 목록).
- 클라이언트: `client/ClientPerfTest` (-Drtshop.clienttest.only=perf) — 같은 세계를 싱글플레이로 열어
  마을(NPC 24 명) 앞에서 고개를 돌리며 30초 → 초당 12칸으로 새 땅을 날며 60초 → 몹 60 마리 곁에서 30초 → 큰 지도 사진(162_perf_map_<변형>).
  결과 `rtshop-perf-client-<변형>.txt` (FPS: 그린 화면 수로 소수점까지, 내장 서버 MSPT, 엔티티 · 청크 수).
  변형은 **한 가지씩만** 바꾼다: base(팩 그대로, Chunky 포함) · noav(Arcane Vortex 뺌) · nofs(Farsight 뺌) · dfast(Diorama 지도 품질 FAST) · addons(AI Improvements + Clumps 더함).
- CPU 몫: JFR(Java Flight Recorder) 표본을 `.github/scripts/perf_report.py` 가 모드별로 모은다
  (스레드 무리 server · render · worldgen · dh · other, '포함'/'자기' 몫, 바쁜 메서드, 무거운 모드마다 **무엇이 부르나 · 어디서 시간을 쓰나**).
- DH 빈틈: `client/ClientDhTest` (-Drtshop.clienttest.only=dh) — 전용 서버(시야 6, 한낮으로 멈춤)에 렌더 거리 12 로 접속해 90 칸 올라 찍고(170), RT Shop 의 맞춤을 켜고 다시 찍는다(171).
- 결과는 `ci-perf` 가지 (사진 160 · 161 · 162 · 170 · 171, `chunky-check.txt`). CI 는 그래픽 카드가 없는 소프트웨어 그리기(llvmpipe)라 FPS 의 절댓값은 의미가 없고,
  **같은 실행 안의 변형끼리** 비교한다. 내장 서버 MSPT 는 CPU 로 재는 값이라 변형 사이 비교에 가장 믿을 만하다.

## 2. 찾은 것

### 2-1. 3차 실행 45974223631 (base · lean = Arcane Vortex + Farsight 뺌, 같은 세계)

| 장면 | base 내장 서버 MSPT | lean | 차이 |
|---|---|---|---|
| 마을 (NPC 24) | 72.1 | 51.8 | -28% |
| 날기 (새 땅) | 93.6 | 63.9 | -32% |
| 몹 60 | 80.6 | 62.7 | -22% |

- **Arcane Vortex**: 마을 장면 내장 서버 스레드의 **14.2%** (자기 11.8%: `NativeAgent.Mixin.MixinHooks.invoke/enter`, `Mixin.Protection.AttributeGuard.bind`).
  Arcane Vortex 는 자체 '네이티브 에이전트'(JVMTI, Windows 에서는 DLL)로 바닐라 메서드 수십 곳에 고리를 걸어 **보호 장비를 입은 플레이어**를 지킨다
  (ProtectDisarm · ProtectUse · MotionGuard · UseGuard · CooldownGuard · AttributeGuard: 인벤토리 변경 · 아이템 사용 · 움직임 · 속성 값을 매번 검사).
  RT Shop 이 터무니없는 장비를 막아 보호가 켜질 일은 거의 없지만 검사 비용은 모든 엔티티 · 모든 호출에 든다. 자기 클래스를 바꾸는 다른 모드를 감시하는 장치(코드 지문 · 원본 복원)도 있어
  **RT Shop 이 안을 고치는 것은 위험** → 남길지(날개 등 콘텐츠) 뺄지는 사용자가 고른다.
- **Diorama**: 배경 스레드 CPU 의 **70~77%** (`TileBaker.trace/blocked`, `VoxelReader`) — 지도 조각을 굽는 일. 설정 `quality`(FANCY/FAST) · `gpuBaking`.
  (3차의 lean 은 설정 파일을 못 찾아 FANCY 그대로였다 → 4차에서 따로 잰다.)
- **Canary**(Lithium 이식): 이 모드팩과 함께 켜지지 않음 (accessories 의 mixin 오류 "Interface mixin contains a non-public method") → 넣지 않는다.
- Distant Horizons 서버 쪽: DH 스레드의 60% 이상이 `ChunkPosQueue.popClosest/addItem` (청크 갱신 대기열, 배경 스레드).
- 지형 생성: 바닐라 기후 표(`Climate$RTree`)와 Spelunkery(18~23%)가 대부분 → **Chunky 로 미리 만들어 두면 플레이 중에는 들지 않는다.**
- 전용 서버(플레이어 없음): 마을 · 몹 장면 MSPT 1~2 ms (여유 많음), 시작 80초, 메모리 GC 뒤 1.3 GB.

### 2-2. 6차 실행 45982255494 (base, 화면 스레드까지)

- 클라이언트 base: 마을 내장 서버 MSPT 74.9 · 날기 83.6 · 몹 88.6 (변형 비교는 7차: 6차는 crash 폴더가 없을 때 `ls` 가 2 를 돌려 base 뒤에 멈췄다).
- **Arcane Vortex 가 바닐라 · 다른 모드 메서드 1,360 곳에 고리를 건다** (perf 결과의 "arcanevortex hooks"):
  `Entity.isRemoved` · `LivingEntity.getAttribute` · `Entity.setDeltaMovement` · 블록 엔티티 틱(시간 정지) · 청크 불러오기/내리기 · 다른 모드의 엔티티(Iron's Spells · Cataclysm …) · DH 의 설정 모음까지.
  → 마을 장면에서 **내장 서버 스레드의 자기 시간 14.4%**, **화면 스레드의 자기 시간 14.1%** (가장 큰 단일 모드). 부르는 곳: `getAttribute → MixinHooks.invokeReturn`, `isRemoved → MixinHooks.invoke`, `tickBlockEntities → TimeStopHooks`, `LevelRenderer → TimeStopAtlas`.
- 화면 스레드의 다른 무게: SP Movesets 8.9% (기술 효과 클래스마다 매 틱 클라이언트 처리), Epic Fight 5.2%, Diorama 4.6% (레이더), TACZ 4.6% (모든 엔티티 그리기를 감쌈), Punchy 4.3%, RT Shop 1.3%.
- 배경 스레드: diorama-baker 86% · Entity Culling 11%.

### 2-3. 7차 실행 45990016076 (모드팩 11, 변형 하나씩) — 내장 서버 MSPT (괄호는 base 대비)

| 변형 | 마을 | 날기 | 몹 | FPS(그린 화면 수) 마을 · 날기 · 몹 |
|---|---|---|---|---|
| base (팩 그대로, Chunky 포함) | 68.9 | 71.8 | 74.4 | 1.41 · 2.20 · 1.76 |
| noav (Arcane Vortex 뺌) | 50.6 (-27%) | 51.7 (-28%) | 59.9 (-19%) | 1.75 · 2.19 · 1.77 |
| nofs (Farsight 뺌) | 67.2 (-2%) | 78.5 (+9%) | 79.8 (+7%) | 1.58 · 2.14 · 1.65 |
| addons (AI Improvements + Clumps 더함) | 58.1 (-16%) | 63.0 (-12%) | 76.2 (+2%) | 1.51 · 1.92 · 1.69 |
| dfast (Diorama FAST) | — | — | — | 설정 파일을 못 찾아 건너뜀 (아래) |

- 흔들림: 같은 base 가 실행마다 마을 69~75 · 날기 72~94 · 몹 74~89 (3차 · 6차 · 7차) → **±5~13% 안의 차이는 우연일 수 있다.**
- **Arcane Vortex 가 유일하게 분명한 몫**: 3차(lean)와 7차(noav) 모두 -19~-32%, 마을 FPS +24%.
- Farsight: 속도 차이는 흔들림 안. 다만 DH 와 하는 일이 겹치고 빈틈을 부추겨 빼기를 권함 (사용자도 DH 를 남기기로 함).
- AI Improvements + Clumps: 마을 · 날기는 좋아졌으나 몹 장면은 그대로 → 흔들림일 수 있음. 함께 켜지는 데 문제는 없음 → '선택'.
- DH 빈틈: 고치기 전 렌더 거리 12 · 유효 12 (서버 6), 고친 뒤 6 · 6 ✔. 사진 170 · 171 은 먼 풍경이 아직 없을 때(접속 1분 뒤, 지평선 쪽 12도) 찍혀 차이가 안 보였다
  → 3.71.0 에서 2분 반 기다린 뒤 35도로 내려다보고, DH 가 고리(150칸) · 먼 곳(320칸)에 LOD 자료를 갖고 있는지 DH API 로 적게 고침.
- dfast: Diorama 는 설정을 바꾸기 전에는 설정 파일을 만들지 않는다 → CI 가 파일을 찾아 고칠 수 없었다.
  → 3.71.0 에서 RT Shop 이 세계를 열기 전에 게임 안에서 FAST 로 바꿔 저장하고(`ClientPerfTest.beforeWorld`, 리플렉션: `dev.diorama.Settings.get()` · `quality` · `save()` · 비공개 `file()`), CI 가 끝난 뒤 되돌림.

### 2-4. 3.75 의 실행 46029389854 (모드팩 11 · W-22 "FPS 가 예전보다 더 떨어진다" 대조) — CI 의 화면은 소프트웨어 그리기(llvmpipe)라 FPS 는 서로 견주는 데만

| 변형 | FPS 마을 · 날기 · 몹 | 내장 서버 MSPT 마을 · 날기 · 몹 |
|---|---|---|
| base (팩 11 그대로, DH 켬) | 2.6 · 2.7 · 2.4 | 44.4 · 43.9 · 56.4 |
| old5 (11 에서 바뀐 다섯 모드를 10 의 판으로) | 2.5 · 2.9 · 2.7 | 43.0 · 43.8 · 50.8 |
| **nodh (Distant Horizons 만 뺌)** | **5.0 · 11.8 · 6.0** | 50.9 · 44.5 · 55.0 |
| noav (Arcane Vortex 만 뺌) | 2.6 · 2.8 · 2.7 | 40.8 · 39.8 · 44.2 |

- **팩 10 → 11 의 다섯 모드는 범인이 아니다** (old5 ≈ base, 흔들림 안).
- **FPS 를 가장 크게 먹는 것은 Distant Horizons** — 빼면 마을 ×1.9 · 날기 ×4.4 · 몹 ×2.5. (그래픽 카드가 있는 컴퓨터에서는 차이가 이보다 작지만 방향은 같다.)
  팩 11 에서 DH 는 '선택' 모드라, 켠 사람만 이만큼 느려진다. 서버 쪽(MSPT)은 DH 와 상관없이 비슷.
- Arcane Vortex: 이번에는 서버 MSPT -8~-22% (3차 · 7차와 같은 방향), FPS 는 그대로.
- DH 서버 전송 한도 A/B (A = 팩 그대로 500 KB/s · 요청 20, B = 한도 없음 · 요청 50): 진짜 청크 수(C:)는 A 194 → B 187 로 같고, **LOD 자료 탐침이 DH 안에서 NullPointerException**
  (`getColumnDataAtBlockPos` 의 뒤 인자 Short 에 null) 이라 LOD 수를 못 셈 → 결론 없음, 권장값은 그대로(500 KB/s). 탐침은 3.77.0 에서 고침 (인자가 가장 적은 함수 · 상자 인자에 0).
  사진 170/171 _A · _B: 렌더 거리를 6 으로 낮춘 뒤 바깥이 비어 보임 — CI 의 소프트웨어 그리기에서는 DH 가 LOD 를 그리지 못하는 것으로 보임 (실제 컴퓨터에서 볼 것).

## 3. RT Shop 이 고친 것 (3.70.0)

1. **DH 의 가까운 청크 빈틈** (사용자 16:33): 원인 = 서버가 보내는 거리(서버 시야 거리)보다 내 렌더 거리가 넓으면, 그 사이 고리에는 진짜 청크도 DH 의 LOD 도 없다
   (DH 는 렌더 거리 바깥부터 LOD 를 그린다. Farsight 가 바닐라의 '유효 렌더 거리'를 늘려 부추긴다).
   → `client/DhViewGuard`: RT Shop 서버가 지도 표시 패킷에 서버 시야 거리("view")를 실어 보내고, DH 가 있으면 서버에 있는 동안 렌더 거리를 그 값으로 낮춘다 (나가면 되돌림).
   client.json 의 `dhMatchServer` 로 끈다. 싱글플레이는 내장 서버가 내 렌더 거리를 그대로 쓰므로 해당 없음.
2. **DH 3.3.3 + Chunky 크래시** (`mixin/DhChunkyMixin`, `DhChunkyBindMixin`, `compat/ChunkyReady`): DH 는 청크가 바뀔 때마다(`SharedApi.applyChunkUpdate`)
   `IChunkyAccessor.tryRunFirstTimeSetup` 을 부르고, 거기서 '연결했음' 표시를 먼저 한 뒤 Chunky 에 연결한다. 세계를 여는 동안(시작 지점 청크)에는 Chunky 가 아직 등록 전
   (Chunky 는 ServerStartingEvent 에서 등록)이라 `IllegalStateException: Chunky is not loaded` → "Exception during promotion of chunk to FULL status" 로 튕겼다.
   → Chunky 가 등록될 때까지 설정을 건너뛴다('연결했음' 표시도 하지 않아 다음 청크 때 다시 시도). 모드팩의 **dhcompat 이 막던 문제를 RT Shop 이 대신 막으므로 dhcompat 을 뺄 수 있다.**
3. **ImmediatelyFast 빠른 버퍼 업로드 되돌리기** (`client/FastBufferFix`): dhcompat 은 켤 때마다 `config/immediatelyfast.json` 의 `fast_buffer_upload` 를 false 로 썼다.
   dhcompat 이 없으면 RT Shop 이 한 번 true 로 되돌린다 (다음 실행부터, 다른 값은 그대로, 한 번 한 뒤에는 플레이어 선택을 존중). client.json 의 `restoreFastBuffer` 로 끈다.

## 4. 추천 (사용자에게 보낸 것, 11-27 21:30)

1. **Arcane Vortex**: 가장 무거운 단일 모드 (서버 -19~-28%, 마을 FPS +24%). RT Shop 이 안을 고칠 수는 없음(감시 장치) → **남길지(날개 등 장신구) 뺄지 사용자가 고름** (답 기다리는 중).
2. **Farsight 빼기** (DH 와 겹침, 빈틈을 부추김). **dhcompat 빼기** (RT Shop 3.70.0 이 DH + Chunky 크래시를 대신 막음, dhcompat 은 성능 옵션을 끔).
3. **Distant Horizons 를 필수로** (팩 11 매니페스트에서 required false), 팩의 RT Shop 3.64.1 을 최신으로.
4. **Chunky 로 미리 생성**: `/chunky radius 3000` → `/chunky start` (지형 생성이 서버 · 탐험 렉의 큰 몫).
5. 설정 파일 두 개 (화질 그대로, `overrides/config/` 에 교체):
   - `DistantHorizons.toml`: `numberOfThreads` 4 → 3, `threadRunTimeRatio` 1.0 → 0.6 (게임에 CPU 를 양보), `[server] realTimeUpdateDistanceRadiusInChunks` 256 → 128. 보이는 거리 · 화질은 그대로.
   - `immediatelyfast.json`: `fast_buffer_upload` true (dhcompat 이 끄던 것, RT Shop 3.70.0 도 한 번 되돌림).
6. AI Improvements + Clumps: 효과가 흔들림 안이라 '선택'. Canary 는 이 팩과 함께 켜지지 않음.
