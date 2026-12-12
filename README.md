# 디따울림 · Ditta-Ullim

나만의 감성 음악 플레이어 **디따울림**의 공식 페이지입니다.
GitHub Pages로 배포되며, 앱 아이콘·최신 빌드·업데이트 소식을 한곳에서 보여 줍니다.

- 페이지: https://salong24cat.github.io/ditta-ullim/
- 저장소: https://github.com/salong24cat/ditta-ullim

## 구성

```
index.html          랜딩 페이지 (HTML/CSS 한 파일, 외부 라이브러리 없음)
assets/icon.png     원본 아이콘 (1254×1254)
assets/icon-512.png 파비콘·공유 미리보기·히어로용 축소본
assets/icon-180.png apple-touch-icon (180×180)
assets/icon-64.png  브라우저 탭 파비콘 (64×64)
```

## 파일·내용 수정 방법

`main` 브랜치에 파일을 올리면 1~2분 안에 페이지에 반영됩니다.

1. **업데이트 노트 추가** — `index.html`의 `<!-- 업데이트 노트 -->` 안에 있는 예시 주석을 풀어
   `<li class="note">` 항목을 추가하고, 맨 위 "최신 빌드 상태" 카드의 버전·날짜·문구를 고칩니다.
2. **APK 배포** — `assets/`에 apk 파일을 올리고 `DOWNLOAD — APK` 주석 아래 카드의
   `href`를 `assets/파일명.apk`로, `download` 속성을 붙이고 `tag` 문구를 "다운로드"로 바꿉니다.
3. **웹앱 연결** — 웹앱 주소가 생기면 `다운로드` 구역의 `웹앱` 카드 `href`에 주소를 넣습니다.
4. **음악·리소스** — 샘플 음원·테마 파일을 `assets/`에 두고 링크를 추가합니다.
5. **아이콘 교체** — 새 아이콘을 `assets/icon.png`로 덮어쓰고, 같은 크기로 축소본 3종
   (`icon-512` · `icon-180` · `icon-64`)을 다시 만들어 함께 올립니다.

## 배포

- GitHub Pages: `main` 브랜치 루트(`/`)를 그대로 게시.
- ZIP을 받아 직접 수정하려면: `Code ▸ Download ZIP`.
- 커밋 예시:

```bash
git add -A
git commit -m "update: v0.2 APK 링크 추가"
git push origin main
```
