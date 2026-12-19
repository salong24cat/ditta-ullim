# PocketCass 독립 데모 앱 (`work/pocketcass-demo`)

디따울림(`com.wavepocket.radio`)과 **완전히 별개의 독립 데모 앱**으로, 편입 전에 단독 설치해
보고 판단하기 위한 PocketCass 카세트 플레이어 화면입니다. 디따울림 저장소는 건드리지 않았습니다
(`work/ditta-ullim-v1211-impl` git 상태 clean, 커밋 `1fa50ff` 그대로).

## v1.0.4 변경 — 투명 셸 카세트 (앨범 아트를 유리창 가득 크게)

방 주인: "화면이 데크 안에 들어가면 화면이 너무 작아." → v1.0.3의 불투명 라벨 카세트를 **투명 셸**로 바꿔, 앨범 아트가 유리창을 거의 가득 채우는 큰 그림이 되게 했습니다.
레퍼런스 사진 `attachments/2026-12-20/1000064966-89403220c1b1423dadbd4012d487d664.jpg`.

뒤 → 앞 그리기 순서 (`drawLabeledCassette`, `clipPath(bodyPath)` 안):
1. **앨범 아트 (크게)** — `DeckGeometry.albumArtRect(cassette)` = 카세트 몸통 전체(유리창의 94%×94%, 면적 88.4%). 작은 라벨 박스 없음. 곡이 바뀌면 그림만 교체.
2. **반투명 유리 시트 1장** — 안개 유리 질감: 세로 그라데이션(`GLASS_SHEET_ALPHA_TOP 0.15` → `GLASS_SHEET_ALPHA_BOTTOM 0.09`) + 가로로 옅게 번지는 띠 6줄. 셸 자체 색은 `SHELL_FILL_ALPHA = 0.05`(거의 투명).
3. **투명 카세트 셀** — 흰 반투명 선(`SHELL_LINE_ALPHA 0.50`)만: 바깥/안쪽 림 2겹 + 유리창 프레임, 모서리 나사 4개(십자 홈), 윗변 슬롯 2개, 좌우 가장자리 가로 리브 14줄, 가로 구분선 2줄(v 0.282 / 0.560), 하단 밴드(레일·리벳 6·사선 가이드·캡스턴 롤러 2·둥근 구멍 4·네모 노치 2·테이프 헤드 창·중앙 원형 캡).
4. **릴 두 개 (비대칭)** — 큰 릴 왼쪽(u 0.270) · 작은 릴 오른쪽(u 0.715), 세로 v 0.470. 진한 검정 원판(테이프 팩, 진행률에 따라 큰 릴 r 0.272→0.100·작은 릴 0.100→0.272 ch) + 흰 꽃 허브(가운데 검은 톱니 6개·축·붉은 인덱스 눈금, `REEL_HUB_RADIUS_FACTOR 0.062`) + 위에 얇은 투명 커버.
5. **텍스트** — 좌상단 `PocketCass`(세리프), 우상단 스킨 이름(모노, 어두운 태그 + 스킨 색 밑줄), 하단 왼쪽 `TYPE I · NORMAL POSITION`, 하단 오른쪽 `SMOKE EDITION · C-60`(스킨별), 아래쪽 가운데 곡명(수제 필기체 느낌 = `FontFamily.Cursive`), 가운데 유령 라벨 격자(4×2)+음각 `PocketCass`.
6. **유리 반사광** — 대각선 1자루(옅은 띠 + 밝은 선) + 얇은 선 하나. (데크 유리창의 고정 반사광은 v1.0.3 그대로.)

- v1.0.3에서 불투명하던 요소 제거: 라벨 판 색 그라데이션·하단 스크림 밴드·중앙 검은 릴 창·좌측 세로 레버 막대(`drawLeverBar`). 날아가는 오버레이(`FlyingCassetteOverlay`)도 같은 `drawLabeledCassette`를 씁니다.
- 스킨 3종: 허브 톤·에디션 표기·밑줄 색이 다름 (XMAS 60 · CHF60 · MIXTAPE).
- 그대로: 화면 세로 고정, 헤더, 3단 케이스 스택, 하단 5버튼 바, 진행 레일, 삽입 연출(INSERT 1850/REINSERT 1100/TRACK_SWAP 920ms)·소리·설정 토글·데크 비율 1.60·유리창 배치·카세트 유리창 94%.

### 빌드 산출물 (v1.0.4)

| 항목 | 값 |
|---|---|
| APK | `downloads/pocketcass-demo.apk` (10,777,236 bytes) |
| SHA-256 | `5e188b61a9e9db4c2e591a8e8b070652eccb55cf1e865b7daaf8a34eaf68fee8` |
| 이전 APK 백업 | `downloads/pocketcass-demo-v1.0.3.apk` (10,777,236 bytes, SHA-256 `bbb975e55182634d75f5e322a60106c6e18976349aa689bacc948675fc5ed395`) · v1.0.0~v1.0.2 그대로 |
| versionCode / versionName | `5` / `1.0.4` |
| 서명 인증서 SHA-256 | `51ff40233b982acfeef6f10dbae4bf093224b680acb1bf73ee213f27ce2595a4` (동일 키) |
| 소스 백업(v1.0.3) | `work/pocketcass-demo-v1.0.3-backup/` |
| 단위 테스트 | 29개 통과 (기존 27 + 앨범 아트 ≥ 유리창 85% · 투명 셸 알파/비대칭 릴 2개) |
| 미리보기(정적 목업) | `work/pocketcass_transparent_shell.png` (레퍼런스 사진 | v1.0.3 | v1.0.4 나란히) · `work/pocketcass_transparent_shell_deck.png` — 생성 `work/pocketcass_transparent_preview_v104.py` |
| 미검증 | 에뮬레이터 없음 — 실기기 렌더/터치 미검증. 필기체는 앱에서 시스템 커시브(`FontFamily.Cursive`), 목업은 Caveat 폰트로 흉내. |

## v1.0.3 변경 — 기기(데크 판)를 가로로 눕힌 넓은 판으로

방 주인 확정: "세로로 서 있는 카세트 플레이어 기기(Device/deck 판) 전체를 가로로 눕힌 넓은 판으로. 그것만." 기준 목업 `work/pocketcass_wide_preview.png`.
화면 방향(세로)·헤더·3단 케이스 스택·하단 5버튼 바·진행 레일·곡 정보는 v1.0.2 그대로이고, **데크 판과 그 안 구성만** 가로로 재배치했습니다.

- **기기 몸체**: 세로(폭:높이 0.685) → **가로 폭:높이 1.60** (`DeckGeometry.DECK_ASPECT`). 모서리 라운드 4.84%·안쪽 얇은 홈·모서리 나사 4개. 금속 그레이 그라데이션.
- **유리창**: 몸체 상단의 가로 창 — 좌우 여백 5%, 높이는 몸체의 55% (`WINDOW_LEFT 0.050 · WINDOW_TOP 0.070 · WINDOW_WIDTH 0.900 · WINDOW_HEIGHT 0.550`), 회색 베젤 6px 상당, 대각선 유리 반사광 유지.
- **카세트**: 유리창의 94%를 가득 채움(좌우·상하 3% 여백), 비율은 유리창 비율에 맞춘 `CASSETTE_ASPECT = (0.900 × 1.60) / 0.550 ≈ 2.618`.
  - **앞면 전체가 현재 곡 앨범 아트** — 카세트 몸통의 둥근 사각형(라운드 = 카세트 높이의 5%) 클립 안에서만 그려 몸통 밖(데크 판)으로 1px도 넘지 않습니다(`drawLabeledCassette`의 `clipPath(bodyPath)` → `drawArtworkCropped`).
  - 유리창 안 상단 좌 `PocketCass`(세리프) · 우 `XMAS 60`(굵은 산세리프), 상단 얇은 띠 글자 `SIDE A · TYPE I · NORMAL POSITION · XMAS 60`(밴드 없이 흰 작은 글씨 + 그림자), 중앙 검은 라운드 사각 릴 창(폭 40%·높이 38%·y 31%·라운드 = 높이의 42%) 안에 좌우 릴 두 개(검정 원판 + 흰 꽃 허브), 하단 곡명(굵은 흰 글자 + 그림자) — 모두 바로 선 글씨.
  - 유리창 왼쪽 안쪽에 좌측 세로 막대(이젝트 레버/플랩 모서리): 카세트 안쪽 왼쪽 1.8%, 폭 4.5%, 위아래 6% 여백.
  - 비행 오버레이(`FlyingCassetteOverlay`)도 같은 `drawCassette`/`drawLabeledCassette`를 사용해 같은 클립으로 그립니다.
- **몸체 하단**: `P O C K E T C A S S` 브랜드 글자 · `FRONT LOADING · AUTO STOP` · 통풍 슬릿 7개 · 슬림 프론트 슬롯/플랩(몸체 하단 중앙 40% 폭, 삽입 연출의 플랩·크래들 클립) · 우하단 원형 홈 · 오른쪽 가장자리 중단 초록 LED(재생 시 광무리).
- **레이아웃**: 세로 화면 유지. 데크 영역(weight 0.52)이 화면 폭을 쓰고 그만큼 아래 스택(weight 0.48)이 위로 당겨짐. 곡 전환 때 스택 카드가 데크 위를 덮지 않도록 `CassetteCaseStack`의 박스에 `clipToBounds()` + 데크 컨테이너 `zIndex(1f)`.
- **그대로 유지(무변경)**: 삽입 타임라인(INSERT 1850 / REINSERT 1100 / TRACK_SWAP 920ms), `InsertSoundSynth`·`넣는 소리` 토글, 눈 내림 토글, 세로 화면, 데크 탭 재삽입·롱프레스 스킨 전환, 앨범 아트 뷰·미니 플레이어, 헤더·5버튼 바·진행 레일·트랙 행. 디따울림 저장소(`salong24cat/ditta-ullim`) 미접촉.

### 빌드 산출물 (v1.0.3)

| 항목 | 값 |
|---|---|
| APK | `downloads/pocketcass-demo.apk` (10,777,236 bytes) |
| SHA-256 | `bbb975e55182634d75f5e322a60106c6e18976349aa689bacc948675fc5ed395` |
| 이전 APK 백업 | `downloads/pocketcass-demo-v1.0.2.apk` (10,777,236 bytes, SHA-256 `b1e845a060e3f3945f09d5d222ddfeff7a9cfcdecd8617bede7e3ab9c629303e`) · v1.0.1 · v1.0.0 그대로 |
| versionCode / versionName | `4` / `1.0.3` |
| 서명 인증서 SHA-256 | `51ff40233b982acfeef6f10dbae4bf093224b680acb1bf73ee213f27ce2595a4` (동일 키) |
| 소스 백업 | `work/pocketcass-demo-v1.0.2-backup/` |
| 단위 테스트 | 27개 통과 (기존 24 + 라벨⊂몸통·카세트≥유리창 90%·둥근 클립 3개) |
| 미리보기(정적 목업) | `work/pocketcass_label_fix.png`(승인 목업 vs v1.0.3 나란히) · `work/pocketcass_wide_deck_steps.png`(4컷) — 생성 `work/pocketcass_wide_preview_v103.py` |

## 빌드 산출물 (v1.0.2)

| 항목 | 값 |
|---|---|
| APK | `downloads/pocketcass-demo.apk` (10,777,236 bytes) |
| SHA-256 | `b1e845a060e3f3945f09d5d222ddfeff7a9cfcdecd8617bede7e3ab9c629303e` |
| 이전 APK 백업 | `downloads/pocketcass-demo-v1.0.1.apk` (10,777,236 bytes, SHA-256 `c07a6c852d0163f925f5de0406dea894bc8307aa785bd5e76ce7d04127d06101`) · 그 전 `downloads/pocketcass-demo-v1.0.0.apk` (10,728,084 bytes, SHA-256 `3975ab024d06e930acd19da05b961c6d4c436abc28fd15d605cd80f77eb79426`) |
| 패키지 | `com.wavepocket.pocketcass` |
| versionCode / versionName | `3` / `1.0.2` |
| 화면 방향 | **세로(포트레이트) 그대로** — `AndroidManifest.xml`에 `screenOrientation` 없음(추가·변경 없음), `configChanges` 유지 |
| minSdk / targetSdk / compileSdk | `26` / `35` / `36` |
| 앱 이름(런처 라벨) | `PocketCass` |
| 서명 | `work/toolchain/ditta-ullim-pocketcass.jks` (alias `ditta-ullim`) → v2 `true`, v3 `true` |
| 인증서 SHA-256 | `51ff40233b982acfeef6f10dbae4bf093224b680acb1bf73ee213f27ce2595a4` (기존과 동일) |
| 권한 | 없음 (androidx가 자동 추가하는 `com.wavepocket.pocketcass.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 서명 권한만 존재) |

패키지가 `com.wavepocket.radio`와 다르므로 같은 서명 키여도 별개 앱으로 인식되어
**기존 디따울림 앱을 삭제하지 않고 나란히 설치**됩니다 (런처에 디따울림 / PocketCass 두 아이콘).
같은 서명 키로 versionCode 2를 올렸으므로 기존 PocketCass 1.0.0 위에 덮어 설치됩니다.

중간 산출물: `dist/pocketcass-demo-aligned.apk`, `dist/pocketcass-demo-signed.apk`(+`.idsig`).
v1.0.1 소스 백업: `work/pocketcass-demo-v1.0.1-backup/`.

## 가로 카세트 (v1.0.2 변경 — 화면 방향·레이아웃은 그대로)

방 주인 정정: 전체 가로 화면 재구성은 취소, **카세트(테이프)만 가로(긴 변 수평)** 로 통일.
화면 방향(세로 포트레이트)과 헤더·3단 케이스 스택·데크 패널 크기/비율·하단 5버튼·곡 행 배치는 v1.0.1 그대로입니다.
바뀐 것은 데크 내부와 카세트 자세뿐입니다.

- **데크 내부(`DeckGeometry.kt`)** — 데크 보드 비율(0.685)은 유지하고 내부만 조정:
  - 가로 유리창: `WINDOW_LEFT 0.070` · `WINDOW_TOP 0.150` · `WINDOW_WIDTH 0.860` · `WINDOW_HEIGHT 0.460` (유리창이 가로 직사각형)
  - 가로 카세트: `CASSETTE_WIDTH_FACTOR 0.94` (유리창 폭 대비 긴 변) · `CASSETTE_ASPECT 1.56`(가로:세로) — 높이 = 폭 / 1.56. 유리창 안에 위아래 여유를 두고 안착
  - 앞면 슬롯: `SLOT_LEFT 0.045` · `SLOT_WIDTH 0.910` (카세트 가로 폭 0.94×0.860=0.808 보다 넓음) · `SLOT_TOP 0.845` · `SLOT_HEIGHT 0.100`
  - 슬라이드는 카세트 높이 기준 수직 이동(양수 = 아래로 돌출). `cassetteRectInWindow` = 유리창 중앙 + `slide × 카세트 높이`. **회전 없음**
  - 카세트 앞면 라벨: 앨범 아트웍을 가로 라벨(라벨 상단 띠 `SIDE A · TYPE I · NORMAL POSITION · 테마`, 중앙 반투명 릴 창, 아래쪽 밴드 곡명 실크스크린 `TITLE_Y_FRACTION 0.630` · 크기 `0.082 × ch` · 폭 `0.580 × cw`)으로 인쇄. 릴 창 안 **좌우 릴 두 개가 나란히**(진행률에 따라 좌우 테이프 감김 두께 변화), 허브 회전은 찰깍 이후 재생 중에만
  - 가로 카세트 아래 긴 변에 헤드 몰딩·롤러·나사(`drawHeadAssembly`), 유리창 아래 빈 앞판에는 음각 워드마크 `POCKETCASS / FRONT LOADING · AUTO STOP`
  - 빈 베이 가이드 레일도 가로 카세트 자리 위·아래에 가로로 배치
- **삽입 자세**: 스택 현재 곡 케이스 칸(가로:세로 1.56의 가로 사각형)에서 출발해 데크 유리창 안까지 **처음부터 끝까지 가로 자세** — `FlyingCassetteOverlay`의 `-90°` 회전을 제거(도착 배율은 `targetRect.width / FLY_BASE_WIDTH`). 세로로 돌아서는 동작은 어디에도 없음
- **유지**: 타임라인(INSERT 1850ms · REINSERT 1100ms · TRACK_SWAP 920ms) · 두 단계 삽입/정지 · 클립 · 플랩 탁-탁-찰깍 · 화면 흔들림 · `InsertSoundSynth` 합성음 · 설정 스위치(눈 내림·넣는 소리) · 데크 탭 재삽입/롱프레스 스킨 · 앨범 아트 뷰(⏏) · 미니 플레이어(접기)
- **미리보기**: `work/pocketcass_horizontal_cassette_steps.png` (세로 화면 위 가로 카세트 4컷: 가로 배치 · 슬롯 열림 · 가로 삽입 중 · 안착·닫힘), 생성 `work/pocketcass_horizontal_preview.py` (정적 목업, 실제 기기 렌더 아님 캡션)

## 프론트 로딩 카세트 삽입 연출 (v1.0.1 신규)

옛 카오디오/카스테레오식 **프론트 로딩**: 데크 유리 패널은 제자리에 있고, **앞면 아래 가로 슬롯/플랩 + 크래들 클립**만 움직입니다.
위로 열리는 탑 로딩 리드는 없습니다. 시퀀스는 `CassetteLoadSequence.kt`(순수 Kotlin)에 타임라인·프레임 계산이
모두 있고, Compose는 `withFrameNanos` 루프로 경과 시간(ms)만 넘겨 `CassetteLoadFrame`을 받아 그립니다.

### 타임라인 (INSERT, 1850ms · 카세트 화면 진입 시 1회 자동)

| 구간 | ms | 동작 |
|---|---|---|
| ① FLAP_OPENING | 0–260 | 앞면 가로 플랩이 아래 힌지(`rotateX -32°`)로 바깥쪽 젖혀져 슬롯이 열림. 크래들 클립은 올라간 상태(1), 베이 비어 있음 |
| ② 비행 | 260–860 | 좌측 스택의 현재 곡 케이스가 사라지며(fade, 스택 살짝 settle) 카세트가 오버레이로 날아옴. 첫 22%에만 세로 자세(-90°)로 돌아서고 이후 **세로 자세 그대로 수평 이동**(회전 없음) → 데크 앞 슬롯 높이(`slide 0.42`, `scale 1.06`)로 이동. 820–860 크로스페이드로 데크 안 카세트에 인계 |
| ③ INSERTING(삽입) | 860–1480 | 모터가 빨아들이는 두 단계: 860–1160 `slide 0.42→0.16`(부드럽게) → 1160–1210 **살짝 걸리듯 정체** → 1210–1480 `0.155→0`(overshoot 후 안착), `scale 1.06→1.0` |
| ④ SEATING(안착·클립) | 1480 / 1440–1560 | 안착 딤 반동(0.26). 슬롯 상단 **테이프 크래들 램프(클립)** 가 1440–1560 내려와 카세트를 물고(살짝 더 눌림) |
| ⑤ CLOSING(플랩 닫힘) | 1560–1697 | 1560–1590 `flap 1→0.30`(첫 "탁") → 1590–1620 `0.30→0.38` **살짝 반동** → 1620–1650 `0.38→0.05`(둘째 "탁") → 1650–1680 **약 2프레임 정지** → 1680–1697 `0.05→0` (**찰깍**). 1697부터 60ms 화면 흔들림(±1.6/±1.1dp) |
| ⑥ 완료 | 1697–1850 | 릴 회전 시작 · 초록 재생 LED 0→1 · 딤 반동 잔향 · 1850에 버튼 활성화 |

- ①~⑤ 동안 실제 전송 버튼(5개)은 비활성(알파 0.4)이고 접근성 트리에서 숨김(`clearAndSetSemantics`), 끝나면 활성화.
- 끝나면 TalkBack에 `카세트를 넣었습니다`를 한 번 안내(`liveRegion = Polite`).
- 시퀀스 중 화면 아무데나 터치 = 즉시 끝 상태로 점프(스킵, 소리도 정지). 화면이 백그라운드(`ON_STOP`)로 가면 취소 후 끝 상태.
- 시스템 애니메이션 끔(`ValueAnimator.areAnimatorsEnabled() == false`)이면 시퀀스를 생략하고 소리도 내지 않음.

### 재삽입 (REINSERT, 1100ms · 데크 탭)

데크 탭 = 짧은 재삽입: 클립 해제(0–80) · 플랩 절반(0.55) 열림(0–150) → 카세트가 슬롯 밖으로 `slide 0→0.17`(60–300) → 모터가 빨아들여 `0.17→0`(300–560) → 클립 물림(520–620) → 플랩 `탁(680) → 반동(710) → 탁(850) → 정지(850–870) → 찰깍(887)` → LED(887–1100). 1100ms.
**데크 롱프레스 = 스킨 순환(XMAS 60 → CHF60 → MIXTAPE)** — 기존 탭 스킨 순환을 롱프레스로 옮겼습니다(탭은 재삽입). 롱프레스에 햅틱.

### 곡 전환 브리프 삽입 (TRACK_SWAP, 920ms)

`⏮⏭`·자동 다음 곡·스택 스와이프로 곡이 바뀌면 새 곡 표지를 단 테이프가 **짧게** 들어옵니다.
플랩 열림(0–110) → 이전 곡 테이프가 `slide 0→0.42`로 빠져나오며(30–220) 최대로 나온 동안 짧게 페이드 아웃/인하며 표지 교체(220–320, 교체 시점 260ms) → 새 곡 테이프가 `0.42→0` 빨려 들어감(300–560) → 클립(520–620) → 플랩 `탁(660) 반동(690) 탁(820) 정지(820–840) 찰깍(857)` → LED(857–920). 920ms(0.9초 내외).

### 카세트 라벨 = 현재 곡 앨범 아트웍

- 데크로 들어가는 카세트의 앞면 라벨은 **그 곡의 앨범 아트웍 전체**(`DemoArtwork`가 만든 로컬 비트맵)를 그대로 인쇄합니다.
  스택의 케이스 표지와 같은 방향(앨범 아트를 90° 눕힌 방향)이고, 날아가는 오버레이·데크 안(삽입 중/안착 후/재생 중)·재삽입 모두 같은 그림입니다.
- 라벨 위에는 반투명 릴 창(테이프 팩·회전 허브), `SIDE A · TYPE I · NORMAL POSITION · 테마` 띠, 세로 곡명(`silkTitle`)이 읽히고,
  가독성을 위해 라벨 위·아래에 어두운 스크림 밴드(위 0.46, 아래 0.74 알파 그라데이션)를 얹습니다.
- 스킨 3종은 셸 색(스모키/크림/베이지)·허브·상단 표기로 구분됩니다.
- 이미지 비용: 표지 8장은 앱 시작 시 `DemoArtwork.create()`로 **한 번만 만들어 `remember`에 캐싱**하고(네트워크·디스크 디코딩 없음),
  덱/오버레이·텍스트 측정 캐시(`textCache`)를 재사용해 곡 전환 시 추가 디코딩이 없습니다.

### 소리 합성 (외부 음원 없음)

- `InsertSound.kt`: `InsertSoundSynth`가 16bit PCM 44.1kHz 모노 버퍼를 직접 합성(순수 Kotlin, 테스트 대상).
  **모터 윙 0–250ms**(52Hz 허밍 + 피치 상승 + 로우패스 바람소리) → 첫 "탁"(1760Hz 래치) → 둘째 "탁"(1480Hz) → 마지막 **"찰깍"**(3.3kHz 금속 클릭 + 880Hz 몸체 + 하강 150→58Hz 쿵).
  클립 시작 시각은 모터 윙 시작(INSERT 860ms / REINSERT 300ms / TRACK_SWAP 300ms)이고, 클릭 오프셋은
  `CassetteLoadTimeline.clickOffsetsMs(mode)` (INSERT: 730/790/837ms · REINSERT: 380/550/587ms · TRACK_SWAP: 360/520/557ms).
- `InsertSoundPlayer`: `AudioTrack`(MODE_STATIC) · `USAGE_MEDIA`/`CONTENT_TYPE_SONIFICATION`(STREAM_MUSIC) · **오디오 포커스 요청 없음** · 권한 없음.
  무음/진동 모드(`ringerMode != RINGER_MODE_NORMAL`)에서는 재생하지 않아 소리가 새지 않습니다. 스킵·백그라운드·화면 해제 시 즉시 정지.
- 설정 `넣는 소리` 스위치를 끄면 소리만 나지 않고 **애니메이션·진동(찰깍 하틱)은 그대로** 동작합니다.

## 화면 구성 (앱 진입 시 `PocketCassScreen` 바로 표시)

- 가로: 좌(47%) 3단 케이스 컬렉션 패널 + 우(53%) 데크 패널. 세로: 데크 → 케이스 스택 → 트랙 행.
- 헤더 `POCKETCASS` / `CASSETTE COLLECTION` + 설정 톱니(⚙) → 설정 다이얼로그.
- 좌측 3단 입체 스택: 가운데 현재 곡이 투명 플라스틱 케이스로 정면 펼침, 위(이전 곡)·아래(다음 곡)는
  사다리꼴 스파인 + 라벨. 곡이 넘어가면 스택이 위로 밀려 올라가며 새 곡이 자리 잡음(이전 곡으로 갈 때는 아래로). 세로 스와이프로도 곡 이동.
- 우측 데크(프론트 로딩): 음각 다크 매트 하우징 + 가로 유리창(반사광) + 앞면 아래 가로 슬롯/플랩/크래들 클립 + 상단 초록 LED.
  유리창 안 카세트는 **가로 자세(긴 변 수평, v1.0.2)** — 라벨은 현재 곡 앨범 아트웍(가로 라벨), 가로 곡명이 실크스크린처럼 인쇄됨. 좌우 릴 두 개가 나란히 보임.
  릴은 찰깍 이후 재생 중에만 회전, 테이프 양 감김 두께는 진행률에 따라 변함.
  데크 탭 = 짧은 재삽입, 롱프레스 = 스킨 순환(XMAS 60 → CHF60 → MIXTAPE).
- 하단 5개 메탈 물리 버튼: ⏮ ▶/⏸(**재생 중 초록** + 초록 밑줄·글로우) ⏹ ⏭ ⏏. 시퀀스 중에는 알파 0.4 비활성.
- 하단 트랙 행: 곡명 · 아티스트 · `n / 총곡수` · ▲▼ · `접기` 알약 버튼.
- 눈 내림(`SnowfallBackground`) — 설정의 `눈 내림 효과`가 켜져 있을 때만 컴포지션에 포함.
- ⏏ → **앨범 아트 뷰(심플)** 모드: 큰 앨범 아트, 곡명·아티스트·`n / 8`, 진행 레일, ⏮ ⏸ ⏹ ⏭,
  `카세트 넣기` 필 버튼으로 복귀(진입 시 로딩 연출 재생). 뒤로 가기로도 카세트 화면 복귀(연출 재생).
- `접기` → **미니 플레이어**: 아트 썸네일·곡명·아티스트·`n / 8`·▶/⏸·`펼치기` 필 버튼·진행 레일(펼치면 연출 재생).

## 시뮬레이션 플레이어

- 실제 오디오 없음. `DemoPlayer`(순수 Kotlin): 2.5초(`DEFAULT_TICK_MS = 2500`)마다 한 틱 진행,
  곡이 끝나면 다음 곡(8곡 → 1곡 반복), ⏮⏭ 감싸기 이동, ⏹ 정지(일시정지 + 위치 0), 재생/정지 토글.
- 샘플 8곡(크리스마스 분위기 임의 제목·아티스트, 20~27.5초 길이): `sampleTracks()` 참고.
- 앨범 아트 8장: 외부 네트워크·파일 없이 `DemoArtwork.create()`가 Android Canvas로 그림
  (512px, 그라데이션 + 방사형 별/레코드/줄무늬/눈송이 + 하프톤 + 굵은 제목 + 아티스트 태그). 앱 시작 시 8장을 모두 미리 만들어 둠.

## 설정 (접근성 포함)

- 헤더 ⚙ → `PocketCassSettingsDialog`: `눈 내림 효과` 행, 그 아래 `넣는 소리` 행.
- 저장: `PocketCassSettings` — `wavepocket_pocketcass` SharedPreferences / 키 `snowfall_enabled`, `insert_sound_enabled`(기본 켜짐).
  키·기본값 로직은 `PocketCassSettingsState`(순수, `PocketCassPrefsStore` 인터페이스)로 분리해 JVM 단위 테스트 가능.
- 행: `heightIn(min = 52.dp)`, `semantics { contentDescription = "넣는 소리"; stateDescription = "켜짐"/"꺼짐"; role = Role.Switch }`,
  Switch 자식은 `clearAndSetSemantics {}`로 중복 초점 제거. 앱 재실행 후에도 유지.

## 소스 파일

`app/src/main/java/com/wavepocket/pocketcass/`

| 파일 | 역할 |
|---|---|
| `MainActivity.kt` | 진입점(edge-to-edge), `DemoPlayerUiState`, 앱 상태·모드(CASSETTE/ALBUM/COLLAPSED), 카세트 화면 `entryKey`(진입마다 증가, `cassetteEntryPlayed`로 중복 재생 방지), 앨범 아트 뷰, 미니 플레이어, 설정 다이얼로그(눈 내림·넣는 소리) |
| `PocketCassUi.kt` | `PocketCassScreen`(프론트 로딩 시퀀스 구동·스킵·생명주기·소리·하틱·liveRegion·플라잉 오버레이·화면 흔들림), `SnowfallBackground`, `CassetteCaseStack`(현재 케이스 알파·settle·케이스 rect 콜백), `TransportButtonBar`(enabled 알파 0.4·접근성 숨김), `TrackInfoRow`+`CollapsePill`, `PocketIconButton` 등 |
| `CassetteLoadSequence.kt` | **신규** — `CassetteLoadMode`(INSERT/REINSERT/TRACK_SWAP), `CassetteLoadStage`, `CassetteLoadTimeline` 상수, `CassetteLoadFrame`, `CassetteLoadSequence.frameAt`(순수 프레임 계산), `CassetteLoadController`(중복 방지·스킵·요청) |
| `DeckGeometry.kt` | 보드·가로 유리창·앞면 슬롯·가로 카세트 안착/슬라이드 사각형 비율(드로잉·오버레이·테스트 공용). v1.0.2에서 가로 카세트 기준으로 변경 |
| `InsertSound.kt` | **신규** — `InsertSoundSynth`(모터 윙 + 탁-탁-찰깍 PCM 합성), `InsertSoundPlayer`(AudioTrack 정적 재생) |
| `CassetteDeckView.kt` | 프론트 로딩 데크 드로잉: 고정 유리 패널/반사광, 앞면 슬롯/플랩(아래 힌지 rotateX)·크래들 클립·LED·딤, 라벨=앨범 아트웍 카세트(`drawLabeledCassette`), `FlyingCassetteOverlay`, `combinedClickable`(탭/롱프레스) |
| `PocketCassSettings.kt` | `PocketCassPrefsStore`/`PocketCassSettingsState`(순수) + SharedPreferences 어댑터(`snowfall_enabled`, `insert_sound_enabled`) |
| `DemoPlayer.kt` | 시뮬레이션 플레이어 순수 로직 + 샘플 8곡 |
| `CaseStackGeometry.kt` | 스택 슬롯 비율 좌표·크기·드래그 판정 (Canvas와 테스트가 공유) |
| `DemoArtwork.kt` | 로컬 코믹 앨범 아트 8장 생성 |
| `DemoPalette.kt` | `Accent`(#2FE3B4)·`SecondaryAccent`(#A98BFF)와 `rememberDemoRhythm()`(PCM 없이 96BPM 비트 펄스) |

가져오지 않은 디따울림 전용 코드: 재생 서비스/Media3·Cast·NAS/FTP/SMB·Telegram(TDLib)·권한 요청·라이브러리·레코더 등.
Gradle 의존성도 `compose-bom 2024.12.01`, `core-ktx 1.15.0`, `activity-compose 1.10.0`,
`lifecycle-runtime-ktx 2.8.7`(activity-compose를 통해 `lifecycle-runtime-compose`의 `LocalLifecycleOwner` 사용),
material3, material-icons-extended, junit 4.13.2 뿐입니다.

## 단위 테스트 (총 29개 = v1.0.2 24개 + v1.0.3 기하 검증 3개 + v1.0.4 투명 셸 검증 2개)

- v1.0.4 추가(`DeckGeometryTest.kt` 8개로): ① `albumArtRectFillsWindow_over85Percent_notTrappedInSmallLabel` — 앨범 아트 렉트가 유리창 폭·높이·면적의 85% 이상(실제 94%·94%·88.4%)이고 카세트 몸통 전체(작은 라벨 박스 아님), 유리창 안에 포함 ② `transparentShell_fillAlphaIsLow_andOnlyWhiteLinesDefineShell` — 셸 채움 알파 ≤0.12(0.05)·유리 시트 0.09~0.15·흰 선 알파 0.50이 채움보다 훨씬 큼, 큰 릴 왼쪽·작은 릴 오른쪽 비대칭(진행률 0 → 큰 릴 우세, 진행률 1 → 작은 릴 우세), 모든 진행률에서 두 릴(투명 커버 포함)이 몸통 안. 기존 `roundedBodyClip` 테스트는 v1.0.4 셸 요소(유령 격자 가운데·헤드 창 가운데·나사 4·둥근 구멍 4·캡스턴 2 몸통 안)로 갱신, 데크 비율 1.60·유리창 포함·카세트 90% 이상 채움 단언은 그대로 유지.

- v1.0.3 추가(`DeckGeometryTest.kt` 6개로): ① 데크 몸체 1.55~1.7 가로 판·유리창 좌우 5%·높이 55%·카세트가 유리창 폭/높이 90% 이상(≤96%) 채움·사방 여백 균등 ② 라벨(앨범 아트) 렉트가 카세트 몸통 렉트 안(경계 포함) — 모든 slide/scale 조합과 INSERT/REINSERT/TRACK_SWAP 전 프레임(10ms 간격) + 비행 오버레이 기준 캔버스 ③ 라벨과 몸통이 같은 라운드 클립(반지름 >0, ≤ 짧은 변/2, 높이의 5%)을 쓰고 라벨=몸통 경계, 릴 창·좌측 세로 막대가 몸통 안.

- `CassetteLoadSequenceTest.kt` (7): 단계 순서(열림→삽입→안착→닫힘→완료), 타임라인 길이·플랩/비행/삽입/릴 시작, 두 단계 삽입·정체·클립·딤, 프론트 로딩 사운드 타임라인(모터→탁→탁→찰깍), 플랩 반동·1프레임 정지·찰깍·흔들림(±2dp, 60ms), 컨트롤러 스킵·중복 재생 방지·애니메이션 꺼짐, 재삽입(0.9~1.2초)·곡 전환 브리프(0.9초 내외)·표지 교체.
- `PocketCassSettingsTest.kt` (2): 넣는 소리 기본값 켜짐·토글 영속·키 규격, 눈 내림과 독립 토글.
- `InsertSoundSynthTest.kt` (2): 클립 길이·레벨·결정성·모터/정적 구간, 각 모드의 클릭 에너지가 오프셋에 위치·찰깍이 가장 무거움.
- `DeckGeometryTest.kt` (3): 보드·가로 유리창·앞면 슬롯 배치와 가로 카세트가 유리창 안에 들어가는지(가로 > 세로, 비율 1.56), 슬롯이 카세트 가로 폭보다 넓은지, 슬라이드가 아래로 움직이고 어떤 slide/scale에서도 가로 자세 유지·오버레이 도착지 일치, INSERT/REINSERT/TRACK_SWAP 모든 프레임(10ms 간격)에서 데크 카세트가 항상 가로 자세인지.
- 기존 `DemoPlayerTest.kt` (7), `CaseStackGeometryTest.kt` (3).

## 빌드·검증 명령 (이 환경에서 실제 사용)

```bash
export JAVA_HOME=/workspace/work/toolchain/jdk
export ANDROID_HOME=/workspace/work/toolchain/android-sdk
export GRADLE_USER_HOME=/workspace/work/toolchain/gradle-home
export PATH=$JAVA_HOME/bin:$PATH   # apksigner가 java를 쓰므로 필요
cd /workspace/work/pocketcass-demo
JVM='-Xmx1024m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=64m -XX:MaxDirectMemorySize=256m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1'
./gradlew --no-daemon --console=plain -Dorg.gradle.jvmargs="$JVM" \
  -Pkotlin.compiler.execution.strategy=in-process -Pkotlin.incremental=false -Porg.gradle.workers.max=1 \
  testDebugUnitTest assembleRelease

BT=/workspace/work/toolchain/android-sdk/build-tools/36.0.0
$BT/zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk dist/pocketcass-demo-aligned.apk
$BT/apksigner sign --ks /workspace/work/toolchain/ditta-ullim-pocketcass.jks --ks-key-alias ditta-ullim \
  --ks-pass file:/workspace/work/toolchain/ditta-ullim-pocketcass.storepass \
  --out dist/pocketcass-demo-signed.apk dist/pocketcass-demo-aligned.apk
cp dist/pocketcass-demo-signed.apk /workspace/downloads/pocketcass-demo.apk
$BT/apksigner verify --verbose --print-certs /workspace/downloads/pocketcass-demo.apk
$BT/aapt dump badging /workspace/downloads/pocketcass-demo.apk | head -5
```

- 로그(v1.0.4): `work/toolchain/gradle_pocketcass_demo_test_v104.log`, `work/toolchain/gradle_pocketcass_demo_build_v104.log` (최신은 `..._test.log`/`..._build.log`도 있음)
- 로그: `work/toolchain/gradle_pocketcass_demo_build.log`, `work/toolchain/gradle_pocketcass_demo_test.log`
- 정적 검증(`work/pocketcass-demo/tools/`): `kotlin_syntax_check.py` 17/17 OK · `kotlin_import_check.py` 0 problems · `kotlin_local_function_order.py` 0 problems
- 미리보기(v1.0.2): `work/pocketcass_horizontal_cassette_steps.png` — **세로 화면 위 가로 카세트 4컷**(가로 배치·재생 중 / 슬롯 열림 / 가로 삽입 중 / 안착·닫힘), 생성 스크립트 `work/pocketcass_horizontal_preview.py` (PIL, 정적 목업 · 실제 기기 렌더 아님을 캡션에 명시)
- 이전 미리보기(v1.0.1): `work/pocketcass_loading_steps.png` — 프론트 로딩 4컷(슬롯 열림 / 앞쪽에서 삽입 중 / 안착·클립 / 플랩 닫힘), 생성 스크립트 `work/pocketcass_loading_preview.py`
- 이전 미리보기(v1.0.0): `work/pocketcass_demo_preview.png`, `work/pocketcass_demo_mockup.png` (생성 `work/pocketcass_demo_preview.py`)
- 단위 테스트: 24개 통과 (실패 0)
