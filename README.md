# 디따울림 · Ditta-Ullim

**Android용 음악·인터넷 라디오 앱.** 로컬 MP3/FLAC 재생, Chromecast 출력, FTP/FTPS 탐색,
Telegram Saved Messages에서 음악 가져오기를 한곳에서 다룹니다.

흩어져 있던 나의 소리 — 폰에 담긴 곡, NAS에 쌓인 음악, 지금 흐르는 라디오, 텔레그램에 모아 둔 선곡 — 를
한 화면에서 이어 듣는 것이 목표입니다. 이 저장소는 디따울림의 공식 페이지(GitHub Pages)입니다.

- 페이지: https://salong24cat.github.io/ditta-ullim/
- 저장소: https://github.com/salong24cat/ditta-ullim

## 기능

| 기능 | 설명 |
| --- | --- |
| 로컬 MP3 · FLAC 재생 | 폰에 저장된 음원을 원음 그대로. MP3는 가볍게, FLAC은 손실 없이 재생 |
| 인터넷 라디오 | 방송 주소를 등록해 골라 듣기. 아침 뉴스부터 늦은 밤의 재즈까지 |
| Chromecast 출력 | 거실 TV·스피커로 폰의 재생을 그대로 전송 |
| FTP · FTPS 탐색 | NAS·서버에 있는 음악을 옮기지 않고 둘러보고 재생 |
| Telegram 음악 가져오기 | Saved Messages(저장한 메시지)에 모아 둔 음악을 앱으로 가져오기 |

## 페이지 구성

```
index.html          랜딩 페이지 (HTML/CSS 한 파일, 외부 라이브러리 없음)
assets/icon.png     확정 아이콘 원본 (1254×1254, 변경하지 않음)
assets/icon-512.png 파비콘·공유 미리보기·히어로용 축소본
assets/icon-180.png apple-touch-icon (180×180)
assets/icon-64.png  브라우저 탭 파비콘 (64×64)
assets/bg.png       배경 비주얼 원본 (1920×1080)
assets/bg.jpg       페이지에 실제로 쓰는 경량 배경 (약 130KB)
```

## 파일·내용 수정 방법

`main` 브랜치에 파일을 올리면 1~2분 안에 페이지에 반영됩니다.

1. **업데이트 노트 추가** — `index.html`의 `<!-- 업데이트 노트 -->` 안에 있는 예시 주석을 풀어
   `<li class="note">` 항목을 추가하고, "최신 업데이트 · 빌드 상태" 카드의 버전·날짜·문구를 고칩니다.
2. **업데이트 히스토리** — `<!-- 업데이트 히스토리 / 로드맵 -->` 구역의 `<ol class="timeline>` 맨 위에
   `<li class="tl-item done">` 항목을 추가합니다. 완료는 `done`, 예정은 `next`.
3. **APK 배포** — `assets/`에 apk 파일을 올리고 `DOWNLOADS` 주석 아래 카드의 `href`를
   `assets/파일명.apk`로, `download` 속성을 붙이고 `tag` 문구를 "다운로드"로 바꿉니다.
4. **웹 플레이어 연결** — 주소가 생기면 `다운로드` 구역의 `웹 플레이어` 카드 `href`에 넣습니다.
5. **음악·리소스** — 샘플 음원·테마 파일을 `assets/`에 두고 링크를 추가합니다.
6. **아이콘 교체** — 새 아이콘을 `assets/icon.png`로 덮고 축소본 3종
   (`icon-512` · `icon-180` · `icon-64`)을 같은 방식으로 다시 만듭니다.

## 배포

- GitHub Pages: `main` 브랜치 루트(`/`)를 그대로 게시 (`.nojekyll` 포함).
- ZIP으로 받아 직접 수정하려면: `Code ▸ Download ZIP`.
- 커밋 예시:

```bash
git add -A
git commit -m "update: v0.2 웹 플레이어 링크 추가"
git push origin main
```
