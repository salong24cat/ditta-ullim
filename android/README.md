# 디따울림

디따울림은 로컬 음악과 인터넷 라디오를 한곳에서 재생하는 Android 앱입니다. BitChord와 별도로 개발한 네이티브 Android 프로젝트입니다.

- 앱 ID: `com.wavepocket.radio`
- 현재 소스 버전: `1.1.2` (versionCode `21`)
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

## 1.1 기능 업데이트 (2026-12)

1차 글래스 UI 위에 청취 경험을 넓히는 기능 묶음을 별도 모듈로 추가했습니다.

- **10밴드 이퀄라이저** (`AudioEqualizerManager.kt`): `android.media.audiofx.Equalizer`를 재생 서비스의 ExoPlayer 오디오 세션에 연결합니다. 기본·재즈·클래식·보컬·저음 강조 프리셋과 슬라이더 커스텀 곡선, `SharedPreferences` 저장. 기기가 5밴드처럼 적은 밴드를 제공하면 10밴드 곡선을 로그 주파수로 보간해 매핑하고, 이펙트를 만들 수 없는 기기·출력에서는 재생을 막지 않고 “미지원”으로 표시합니다.
- **LP 턴테이블 모드** (`LpTurntableView.kt`): 재생 화면의 앨범 아트 카드를 탭하면 반투명 글래스 레코드·홈·톤암이 있는 LP 뷰로 바뀝니다. 재생 중에만 33⅓ 회전이 돌고, 톤암이 판 위로 내려옵니다.
- **자연음 믹서** (`AmbientNoiseEngine.kt`): 외부 음원 파일 없이 `AudioTrack`으로 핑크/브라운 노이즈를 실시간 합성해 빗소리·파도·장작불을 음악 위에 겹칩니다. 레이어별 볼륨과 전체 볼륨을 따로 저장합니다.
- **재생 속도·A-B 구간 반복** (`PlaybackSpeed.kt`): ExoPlayer `PlaybackParameters`로 0.8×·1.0×·1.25×·1.5× 재생, 재생 중 A 지점과 B 지점을 잡아 그 구간만 반복합니다.
- **앱 내 청취 영수증** (`ListeningReceipt.kt`, `ListeningReceiptDialog.kt`): 5초 이상 들은 곡·방송을 기기에 기록해 “이번 달 / 전체” 많이 들은 TOP 20을 영수증 스타일 글래스 시트로 보여 주고 텍스트로 공유합니다.
- **한글 태그 보정·JSON 백업** (`BackupAndTagUtils.kt`): CP949/EUC-KR 바이트를 라틴-1로 읽은 태그(`ÇÑ±Û`)와 UTF-8 바이트를 Windows 코드페이지로 읽은 태그(`í•œê¸€`)를 복구합니다. 방송국·FTP 서버·플레이리스트·즐겨찾기·예약·EQ 설정을 JSON으로 내보내고 불러옵니다. FTP 비밀번호는 Keystore에만 두고 백업에 넣지 않습니다.

검증 도구: `tools/kotlin_syntax_check.py`(tree-sitter Kotlin 구문 검사), `tools/kotlin_import_check.py`(아이콘·Material3 import 점검), `tools/kotlin_local_function_order.py`(지역 함수 선언 순서 점검). 단위 테스트는 `app/src/test/`에 추가했습니다.

## 1.1.1 재생·화면 수정 (2026-12-13)

- **로컬 파일 재생 실패 수정**: 기기 안의 `content://`·`file://` 곡을 재생할 때 LAN 미디어 서버(`127.0.0.1`/Wi‑Fi IP) 발행이 실패하면 재생이 통째로 막히던 구조를 없앴습니다. Cast 수신기가 아닌 한 원본 `content://`·`file://` Uri를 ExoPlayer에 그대로 넘기고, LAN 서버는 Cast 출력일 때만 사용합니다. 재생 전 `openAssetFileDescriptor`/`openInputStream`으로 파일 접근을 먼저 확인하고, SAF 영구 권한을 다시 요청하며, 실패하면 '파일 다시 찾기'로 곡을 다시 연결할 수 있습니다. FTP 파일도 다운로드 후 캐시 `file://` Uri로 바로 재생합니다.
- **라디오 스트림 재생 실패 수정**: `DefaultHttpDataSource`에 `setAllowCrossProtocolRedirects(true)`와 20/30초 타임아웃, User‑Agent를 지정한 `DefaultMediaSourceFactory`를 재생 서비스에 연결해 http→https 리다이렉트에서 끊기던 스트림을 재생합니다. `.m3u`/`.pls` 방송 주소는 첫 스트림 주소를 읽어 재생합니다(`PlaybackSupport.kt`).
- **재생 버튼·오류 표시**: 재생 중인 항목이 없거나 오류 상태에서 ▶를 누르면 마지막 곡/방송을 다시 준비해 재생합니다. 재생 오류는 하단 내비바 위 빨간 글래스 배너로 즉시 노출되고, 오류 코드를 한국어 안내로 바꿔 보여 줍니다.
- **앨범 아트 표시 개선** (`ArtworkLoader.kt`): 내장 커버가 없으면 같은 폴더의 cover/folder/album 아트를 찾고, URI별 메모리 캐시와 1024px·380KB 다운스케일로 큰 커버에서도 목록·미니 플레이어·풀 플레이어에 표시됩니다. 목록 썸네일은 비동기로 읽습니다.
- **중복 플레이어 제거·단일 풀스크린 플레이어**: 라디오 탭의 거대한 NOW PLAYING 카드를 없애고 방송국 목록·녹음·페이드만 남겼습니다. 모든 탭 하단에 글래스 미니 플레이어(진행 헤어라인·이전/재생/다음·썸네일)를 고정하고, 탭하면 어느 탭에서든 한 화면에 들어오는 풀스크린 플레이어가 열립니다(볼륨 바가 내비바에 잘리지 않도록 화면 높이에 맞춘 앨범 아트 크기 + 스크롤 안전장치).
- **내 음악 탭 재구성**: 플레이리스트·파일 추가·FTP·Telegram·검색을 상단 1줄 아이콘 바로 접고, `N곡 · 전체 재생` 한 줄 아래에 얇은 트랙 리스트(썸네일 + 제목 + 아티스트/포맷)를 두어 한 화면에 7~9곡이 보입니다. 재생 중인 곡은 에메랄드 포인트와 미니 이퀄라이저로 강조합니다.
- **오디오 출력 전환**: Cast·블루투스 스피커로 출력이 바뀌면 현재 곡을 새 출력에 맞춰 다시 준비합니다(로컬 곡 → LAN URL, Cast → 기기 내 Uri). 페이드 도중 화면이 닫혀도 볼륨이 0으로 남지 않도록 복원 처리했습니다.
- **버튼 터치 영역**: 48dp 최소 터치 영역이 겹치던 작은 아이콘 버튼을 정확한 크기의 `TapIcon`으로 바꿔 미니 플레이어·방송국 행·목록 행의 오터치를 없앴습니다.

기본 방송국 목록은 비어 있습니다. 앱에 등록하는 방송은 사용자가 이용 허가를 확인한 방송만 사용해 주세요.

## 1.1.2 컴파일·실사용 버그 수정 (2026-12-13)

- **컴파일 오류 수정**: `buildPlaybackItem`이 호출하던 지역 함수 `ensureLocalFileReadable`가 선언보다 위에서 호출되어 빌드가 실패했습니다. 파일 수준 함수 `resolveReadableLocalUri`로 옮겨 선언 순서와 무관하게 동작하도록 했고, 같은 유형의 오류를 잡는 `tools/kotlin_local_function_order.py` 검사를 추가해 0건을 확인했습니다.
- **삼성 내 파일에서 불러온 곡 재생** (`AudioImport.kt`): 삼성 내 파일 등 일부 문서 제공자는 `takePersistableUriPermission`을 지원하지 않아, 앱을 다시 켜면 저장해 둔 `content://` URI가 열리지 않았습니다. 이제 선택한 파일을 `filesDir/imported_audio/`로 복사해 그 사본을 재생하고, 이전 버전이 저장한 `content://` 곡도 읽을 수 있을 때 사본으로 자동 이전합니다. 태그를 읽지 못하면 파일명으로 곡을 추가합니다.
- **이퀄라이저 실제 적용** (`AudioEqualizerManager.kt`, `ScheduledPlaybackService.kt`): 오디오 세션 ID가 확정되는 `onAudioSessionIdChanged`·`STATE_READY`·재생 시작 시점과 1.5초 주기 재시도에서 `android.media.audiofx.Equalizer`를 실제 세션에 붙입니다. 밴드를 움직이거나 프리셋을 고르면 이펙트가 켜지고 밴드 레벨이 즉시 반영됩니다.
- **백업 내보내기·불러오기** (`BackupAndTagUtils.kt`, 설정 화면): 결과 안내가 설정 탭에 표시되지 않아 아무 일도 일어나지 않은 것처럼 보였습니다. 설정 탭에 안내 줄과 Toast를 추가하고, SAF 쓰기가 거부되면 앱 전용 폴더에 저장하며, 불러오기 파일 선택은 모든 파일을 고를 수 있게 했습니다. 복원 후 첫 플레이리스트를 선택 상태로 맞춥니다.
- **스피커 연결 시 무음** (`ScheduledPlaybackService.kt`): 오디오 장치가 추가·제거되면 `AudioDeviceCallback`으로 오디오 속성을 다시 적용해 새 출력으로 라우팅하고, 중단된 페이드로 0이 된 볼륨을 복원합니다. 앱에서도 같은 상황을 감지해 볼륨을 되돌립니다.
- **다음 곡·이전 곡·셔플**: 곡을 탭하면 그 곡부터 플레이리스트 전체를 재생하도록 바꿔 대기열을 만들고, 다음/이전 버튼이 대기열 끝에서 순환하며, 앞부분에서 누르면 다시 시작합니다. 셔플은 대기열이 1곡이어도 켜집니다.
- **앨범 아트 영구 캐시** (`ArtworkLoader.kt`): 내장·폴더 커버를 `filesDir/artwork_cache/`에 저장해, 앱을 다시 켜거나 문서 권한이 만료돼도 목록·미니 플레이어·풀 플레이어에 즉시 표시합니다.
- **가독성**: 네 가지 테마의 보조 텍스트 색을 밝히고, 재생 화면의 안내 라벨·목록 순번·플레이스홀더 아이콘의 투명도를 올렸으며, 다이얼로그 입력 필드의 테두리·라벨 색을 밝혔다.
- **재생 안정성**: 액티비티가 백그라운드로 갈 때 컨트롤러를 해제하지 않아 재생 정보가 초기화되지 않고, 다시 돌아왔을 때 서비스 상태에서 곡·아트워크·대기열을 복원합니다. 시크 시 위치를 즉시 반영하고, 페이드가 중단돼도 볼륨이 0으로 남지 않습니다.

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
