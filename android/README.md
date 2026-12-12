# 디따울림

디따울림은 로컬 음악과 인터넷 라디오를 한곳에서 재생하는 Android 앱입니다. BitChord와 별도로 개발한 네이티브 Android 프로젝트입니다.

- 앱 ID: `com.wavepocket.radio`
- 현재 소스 버전: `1.0.14` (versionCode `18`)
- 최소 지원: Android 8.0 / API 26
- 빌드 대상: Android SDK 36, JDK 17

## 주요 기능

- 로컬 음악 라이브러리: MP3·FLAC 등 오디오 파일 가져오기, 제목·아티스트·앨범 아트 표시, 곡명·아티스트·파일명 검색
- 플레이리스트: 곡 관리, 셔플, 한 곡 반복·전체 반복, 하트 즐겨찾기, Android 공유 메뉴로 플레이리스트 정보 공유
- FLAC 정보: 가능한 파일의 샘플레이트와 비트 깊이 표시
- 인터넷 라디오: 사용자가 등록한 방송국 재생, 방송국 이름 검색, Cast 출력
- 녹음: 직접 MP3 스트림 녹음 및 완료된 녹음 파일 내보내기. HLS/AAC 스트림 녹음은 지원하지 않습니다.
- 예약 재생: 지정 시각에 방송 자동 재생. Android 12 이상에서는 정확한 알람을 위해 ‘알람 및 리마인더’ 접근 허용이 필요합니다. 재부팅 뒤 미래 예약을 복원합니다.
- 취침 타이머: 15·30·45·60·90분 프리셋, 남은 시간 표시와 취소
- FTP/FTPS: 서버 파일 탐색 및 앱 캐시를 이용한 재생
- Telegram Saved Messages: 사용자가 등록한 Telegram API ID/Hash로 저장 메시지의 오디오 가져오기
- 데이터 복구: 저장 데이터가 손상된 경우 이전 백업에서 복구하는 로직
- 앱 테마: 설정에서 클린 글래스(우주·에메랄드 글래스), Soft Neo-Brutalism, Modern Memphis, Windows 95 × Arcade 테마 선택

## 1.0 글래스 리디자인 (2026-12)

- 배경: 딥 블랙·보라·핑크 + 청록·블루·에메랄드가 은은하게 스며드는 우주 그라데이션(`Modifier.cosmicCanvas()`)
- 질감: 카드·리스트 행·모달·하단 내비게이션 바에 반투명 다크 틴트 + 상단 좌측→하단 우측으로 흐르는 1dp 유리 하이라이트 테두리(`Modifier.glass()`)
- 재생 화면: 큼직한 정사각 앨범 아트, 곡명·아티스트, 얇은 시크 바, 흰색 이전/재생·일시정지/다음 아이콘 컨트롤
- 목록 화면: 우주 그라데이션 위 리스트 + 하단 글래스 미니 플레이어(탭하면 재생 화면으로 이동)
- 시트: 취침 타이머·플레이리스트·방송국 선택은 하단에서 올라오는 어두운 반투명 글래스 시트(`GlassSheet`)
- 아이콘: `res/drawable-nodpi/ic_launcher_art.png` (풀블리드 아트) + 어댑티브 아이콘 그라데이션 배경
- 스플래시: 앱 실행 시 아이콘이 발광하며 확대되고 약 1.2초 뒤 페이드아웃·축소되며 본 화면이 드러나는 Compose 애니메이션

기본 방송국 목록은 비어 있습니다. 앱에 등록하는 방송은 사용자가 이용 허가를 확인한 방송만 사용해 주세요.

## 빌드

필요한 환경은 JDK 17 이상과 Android SDK Platform 36입니다. Android Studio에서 이 폴더를 열거나 프로젝트 루트에서 실행하세요.

```bash
./gradlew :app:assembleDebug
```

Debug APK는 다음 위치에 생성됩니다.

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Telegram 설정

Telegram Saved Messages 기능을 사용하려면 Telegram 개발자 페이지에서 발급한 API ID와 API Hash를 앱의 Telegram 설정에 입력해야 합니다. 자격 증명은 앱에서 Android Keystore를 사용해 암호화해 저장하며, 소스 ZIP에는 사용자별 자격 증명이나 서명 키를 넣지 않습니다.

## 프로젝트 구조

- `app/src/main/java/com/wavepocket/radio/`: Kotlin 앱 코드
- `app/src/main/java/org/drinkless/tdlib/`: TDLib Java 바인딩
- `app/src/main/res/`: 앱 아이콘 및 리소스
- `app/src/main/jniLibs/`: TDLib 네이티브 라이브러리
- `app/src/test/`: 단위 테스트
- `gradle/` 및 `gradlew*`: Gradle Wrapper
