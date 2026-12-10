# cool-theme-kit-jetbrains — Claude Code 작업 메모

Cool Theme Kit(VS Code, `D:\dev\projects\cool-theme-kit`)의 **Cool Icons**(유리 스타일 파일·폴더 아이콘, 역할 표시, 흔한 이름)를
PyCharm·JetBrains IDE 에서 쓰게 하는 플러그인. 2026-11-26 만듦.

## 방향
- **목표는 Cool Theme Kit(VS Code)과 같은 화면(2026-11-26 사용자 결정)**: 두 저장소는 방향이 같고 서로 참고해서, VS Code 와
  PyCharm 을 번갈아 써도 같은 화면처럼 보이게 한다. 부분마다 원본은 한 곳(Cool Icons = Cool Theme Kit, 색·UI 아이콘·글꼴 =
  JetBrains 자체)이고 다른 쪽이 따라간다. 여기서 무엇을 바꾸든 VS Code 쪽 모양과 비교하고, 새 기능은 Cool Theme Kit 에 이미 있는
  것을 같은 모양으로 옮기는 일부터 한다. 부분별 표·일부러 다른 것·아직 다른 것(아이콘 설정 일부, 모르는 이름, 한글 대체 글꼴)·
  나란히 비교하는 방법은 `../cool-theme-kit/docs/SAME_SCREEN.md`(두 저장소의 공통 문서, 바꾸면 거기서 고친다).
- 아이콘과 "어떤 이름에 어떤 아이콘"은 **여기서 만들지 않는다**. Cool Theme Kit 이 VS Code 용으로 만든
  `dist/a-file-icon-vscode-icon-theme.json` + SVG 를 `gradlew syncIcons` 로 복사한다(`src/main/resources/coolicons/`, 커밋함).
  아이콘을 바꾸려면 Cool Theme Kit 에서 고치고 `bun run build` → 여기서 `syncIcons`.
- 이름 맞추기는 VS Code 규칙 그대로(`CoolIcons`): 파일 이름 → 긴 확장자부터 → 언어 id → 기본 파일 아이콘. NFC + 소문자.
- 소스·테스트·리소스 루트와 제외 폴더는 IDE 아이콘을 남긴다(폴더의 역할을 보여 주는 유일한 표시). 콘텐츠 루트 = root folder 아이콘.
- 다크/라이트: VS Code 테마의 light 아이콘 = `<x>.svg`, dark = `<x>.svg` 또는 `<x>_dark.svg`. JetBrains `IconLoader` 가 다크 테마에서
  `_dark` 를 알아서 고른다. `syncIcons` 가 이 규칙이 깨지면 실패한다.

## 환경
- conda env `cool-theme-kit-jetbrains` = OpenJDK 25 + Gradle 9.3(wrapper 생성용). 빌드는 `gradlew`(Gradle 9.3.1).
- 프로필 없는 셸(Claude Code, Git Bash): `E=/c/Users/siwon/miniconda3/envs/cool-theme-kit-jetbrains; export JAVA_HOME="$(cygpath -w $E/Library)"`
  (`gradle` 은 `gradle.bat` 만 있다).
- 대상 IDE: `gradle.properties` `localIdePath`(이 PC 의 PyCharm 2026.3, 받지 않음). 폴더가 없으면 `pycharm(platformVersion)` 을 받는다.
  PyCharm 2026.3 은 Java 25 필요, 바이트코드는 `release = 21`. 플러그인 `org.jetbrains.intellij.platform` 2.20.1.

## 명령
| 목적 | 명령 |
|---|---|
| 플러그인 zip (`build/distributions/`) | `./gradlew buildPlugin` |
| 단위 테스트 | `./gradlew test` |
| 샌드박스 IDE (폴더 열기) | `./gradlew runIde -PrunIdeProject=<폴더>` (샌드박스는 `java.exe` 창, 끄면 gradle 도 끝남) |
| 아이콘 다시 복사 | `./gradlew syncIcons` (먼저 `../cool-theme-kit` 에서 `bun run build` → `bun run export:jetbrains` → `VSCODE_PROFILE=Python-Data bun run export:jetbrains-icons`, 마지막은 팩 조합 테마까지 약 6~11분. 프로필이 `gradle.properties` `vscodeProfile` 과 다르면 `syncIcons` 가 실패) |

## 구조
- `CoolIcons`: `mapping.tsv` 읽기 + 이름 맞추기(플랫폼 서비스 없이 도는 순수 조회, 단위 테스트 대상).
  `CoolIconResolver`: 파일/폴더 → 아이콘(루트 규칙, 언어 체인, 역할 표시 설정). `CoolFolderIcon`: 닫힌/열린 폴더.
- 세 곳에서 아이콘을 준다: `CoolPsiIconProvider`(PSI, `order="first"`), `CoolFileIconProvider`(에디터 탭·최근 파일),
  `CoolProjectViewDecorator`(Project 뷰 노드). PyCharm 의 `.py` 는 아이콘 제공자를 묻지 않고 자기 아이콘을 그려서
  Project 뷰는 데코레이터가 있어야 바뀐다(2026-11-26 샌드박스에서 확인).
- Atom Material Icons 와 같이 켜면 서로 덮어쓴다. README 에 끄라고 적어 둠.

## VS Code 와 맞춘 것 (2026-11-26)
목표는 VS Code 의 Cool Theme Kit 와 같은 화면. 일부러 다른 곳은 소스·테스트·리소스 루트·제외 폴더의 IDE 아이콘뿐.
- **펼친 폴더 = 열린 폴더 아이콘**(VS Code `folderNamesExpanded`·`folderExpanded`·`rootFolderExpanded`, `mapping.tsv` 에 함께 복사).
  IDE 트리는 노드에 아이콘 하나만 묻고 펼침 여부를 안 알려 준다(`NodeRenderer` 가 `PresentationData.getIcon(false)` 고정).
  그래서 `CoolFolderIcon` 이 그릴 때 정한다: 트리는 자기 `CellRendererPane` 에 렌더러를 행 위치로 놓고 그리므로 렌더러 y 의 행이
  펼쳐졌는지 본다(`DefaultTreeUI` 바이트코드로 확인). 트리 밖(탭·팝업)은 닫힌 폴더. `ReplaceableIcon` 이라 선택 행의 어두운
  아이콘·비활성 아이콘으로 바뀌어도 둘 다 유지. `CoolFolderIconTest` 가 Swing `JTree` 를 그려서 지킨다.
- **언어 id**: JetBrains id 를 VS Code id 로 옮긴다(`CoolIcons.VSCODE_LANGUAGE_IDS`, 소문자가 같으면 필요 없음), 없으면 기반
  언어(PostgreSQL → SQL)로. `textmate` 는 파일의 언어가 아니라 빼 둠.
- **역할 표시 켜고 끄기**: Settings | Appearance & Behavior | Cool Theme Kit(`CoolIconsSettings`, `coolThemeKit.xml`) = VS Code
  `roleMarks`(기본 켬). 끄면 `files/role-<역할>-<x>` → `files/<x>`(표시 아래 아이콘). VS Code 에서 끈 결과(확장자 아이콘)와 같은지
  `CoolIconsParityTest` 가 모든 역할 이름으로 확인. 화면 문구는 `messages/CoolThemeKitBundle(_ko).properties`(한국어 필수).
- **아이콘 스타일(2026-11-27)**: VS Code `iconStyle`(glass 기본, glossy, tile, flat. `CoolIconsSettings.STYLES`, 순서도 VS Code 와 같게).
  2026-11-29 Cool Theme Kit PR #101 부터 glass = 타일 없는 맑은 유리이고, 그 전의 glass(타일)는 `tile` 이다(`coolicons-tile/` = 옛
  `coolicons/` 와 같은 SVG 인 것을 확인). 같은 날 #104 로 유리의 제 색 테두리를 뺐다(html·md 가 깨져 보임): 지금 유리 = 75% 불투명 +
  위쪽의 약한 빛. JSVG 는 아이콘(안쪽 `<svg>`)을 쓰는 `<use>` 에 거는 마스크를 틀리게 그려서, 그런 그림은 Cool Theme Kit 이 넣지 않는다
  (그쪽 CLAUDE.md "광택·유리 스타일").
  `bun run export:jetbrains-icons`(Cool Theme Kit `src/scripts/jetbrains/exportIconVariants.ts`)가 glass 말고 생성기에 있는 모든
  스타일을 `out/jetbrains-icons/<style>/` 에 만들고, `syncIcons` 가 `gradle.properties` `iconStyles`(flat,glossy,tile)의 각 스타일로
  플러그인이 가진 모든 svg 를 `coolicons-<style>/` 로 복사한다(파일 이름의 설정 해시 `~<n>` 는 뗌). 이름 → 아이콘은 모든 스타일이
  같아서(`syncIcons` 가 확인) `mapping.tsv` 는 하나. 폴더 색은 스타일마다 `folder-color.txt` 와 `CoolFolderColorTest` 가 따로 있고,
  glass·glossy·flat 은 기본 폴더 색 칠을 바꾸고 tile 은 색을 다시 계산한다(`CoolFolderColor.recolor(svg, color, style)`).
  glossy 는 Cool Theme Kit PR #96 으로 2026-11-27 main 에 들어갔다: 이제 `../cool-theme-kit` 체크아웃(main 이후)으로 `syncIcons` 를
  돌린다(main 빌드로 동기화해도 리소스가 그대로임을 확인). 다른 브랜치의 아이콘이 필요하면 그 worktree 를 빌드하고
  `-PcoolThemeKitDir=<worktree>`.
- **아이콘 연결(2026-11-27)**: VS Code `filesAssociations`·`foldersAssociations`·`languagesAssociations` = `CoolAssociations`
  (설정 화면의 표 세 개). VS Code 생성기 규칙 그대로: `*.x`/`**.x` = 확장자, 그 밖 = 파일 이름, 폴더는 `.이름`·`_이름` 도, 값은
  번들 아이콘 이름(대소문자 무시, `mapping.tsv` 의 `fileIcon`·`folderIcon(Expanded)` = dist 의 모든 아이콘) 또는 SVG 경로(절대·`~`,
  폴더는 `-open.svg`/`_open.svg`). 역할 이름은 사용자 확장자 아이콘 위에 표시를 다시 얹는다(`role-<역할>-<x>`), 단 표시 없이도
  제 아이콘이 있는 이름(`roleOwn`, `__init__.py` 등)은 그 아이콘 그대로. `CoolAssociationsParityTest` 가 VS Code 생성기로 만든
  `associations.tsv` 와 비교한다. 없는 아이콘 이름·없는 SVG 는 무시(VS Code 도 Cool Theme Kit PR #112 부터 같다. 그 전에는 빈 아이콘).
- **아이콘 색(2026-11-27)**: VS Code `folderColor`·`monochrome`·`monochromeColor`·`opacity`·`saturation` = 설정의 "Icon colors".
  `CoolIconFilters` 가 VS Code `filterSvg` 순서(폴더 색 → 스타일 → 단색 → 불투명도 → 채도) 그대로, 단 폴더 색은 다 그린 아이콘에
  (`CoolFolderColor`). 단색·불투명도·채도는 `MonochromeService`·`OpacityService`·`SaturationService` 줄 단위 포팅(색 계산은 JS 처럼
  double, 숫자는 JS 표기 `0.6`). 거른 아이콘은 `CoolRecoloredIcons` 가 `_dark` 짝까지 시스템 폴더 `cool-theme-kit/icons/<style>/<해시>/`
  에 쓰고 읽는다. 폴더 색 = 강조색 대상에 폴더가 있으면 강조색, 아니면 `folderColor`(VS Code `effectiveFolderColor`).
  `bun run export:jetbrains-icons` 의 `filters.json`(샘플 21개 × 경우 5개 × 스타일 3개)과 `CoolIconFiltersTest` 가 비교.
- **모르는 이름 = Material Icon Theme(2026-11-27)**: VS Code 기본 `iconThemeLayers: ["material-icon-theme"]`(fill). 내보내기가
  이 PC VS Code 의 확장(`~/.vscode/extensions`, 언어 목록은 VS Code 설치의 내장 확장까지, `getLanguageLookup` 처럼)으로 모든
  스타일을 층과 함께 만들고, `syncIcons` 는 이제 `dist/` 대신 `out/jetbrains-icons/glass/` 에서 이름을 가져온다(Cool Icons 의 이름은
  그대로, `layers/` 약 5,500개 추가). 층 아이콘의 라이트 판 이름이 다르면(`<x>_light.svg`) 다크 판을 `<x>_light_dark.svg` 로 복사.
  라이선스는 `coolicons/layers/LICENSE-material-icon-theme.txt`. 설정에서 끄면(`iconThemeLayers` 체크박스) `layers/` 아이콘을 건너뛴다.
- **폴더 아이콘 종류·파일 아이콘 숨기기(2026-11-27)**: VS Code `folderTheme`(specific·classic·none)·`hideFileIcons`. classic = 이름별
  아이콘 없이(층도) 사용자 `foldersAssociations` 와 기본·루트 폴더만, none = 폴더 아이콘 없음, hideFileIcons = 파일 아이콘 없음(기본
  아이콘도). "없음"은 `EmptyIcon.ICON_16`(null 이면 IDE 아이콘이 나와서). 소스·테스트·리소스 루트·제외 폴더는 그대로 IDE 아이콘.
- **VS Code 설정 가져오기(2026-11-27)**: 설정 화면의 "Import from VS Code" 가 `settings.json`(JSONC, 기본은
  `%APPDATA%\Code\User\settings.json`, 프로필은 `User/profiles/<id>/` 를 직접 고름)의 `a-file-icon-vscode.*` 로 화면을 채운다
  (`CoolVsCodeSettings`, 없는 설정은 VS Code 기본값, `iconThemeLayers` 는 material-icon-theme 이 있는지만). 적용을 눌러야 저장.
  형식이 틀린 값(목록 자리의 숫자, `null` 등)은 Cool Theme Kit PR #112(`helpers/settingValues`)처럼 설정하지 않은 것, 즉 그 설정의
  기본값으로 읽고(작업 영역 값이 틀려도 사용자 값이 아니라 기본값: VS Code 는 작업 영역 값을 형식과 상관없이 위에 놓는다),
  `opacity`·`saturation` 은 0~1 로 자른다. 객체 자리에 객체가 아닌 값이 오면 연결은 없다.
  이 PC 의 settings.json 은 파일 연결 12개·폴더 연결 7개로 읽히고, 그 아이콘이 모두 플러그인에 있다(2026-11-27 확인).
- **VS Code 설정 따라가기(2026-11-29)**: "이 파일 따라가기"(`followVsCode`, 파일은 `vsCodeSettingsPath`, "" = 기본 프로필)를 켜면
  `CoolVsCodeFollower` 가 프로젝트를 열 때·IDE 가 앞으로 올 때·2초마다 파일의 시각·크기를 보고 바뀌었으면 읽어서 적용한다
  (`applyVsCode`, 강조색 테마 색이 바뀌면 다시 시작 알림). 켜 있는 동안 설정 화면의 아이콘·강조색 칸은 잠긴다. IDE 의 파일
  감시(`addRootToWatch` + `BulkFileListener`)는 프로젝트 밖 파일의 바깥 변경을 알려 주지 않아서(2026-11-29 샌드박스에서 60초 동안
  없음) 시각을 본다. 샌드박스 로그로 확인: 시작 때 적용, 바꾼 뒤 3초 안에 다시 적용, 깨진 JSON 은 알림만.
  - 작업 영역 설정(2026-11-29): Cool Theme Kit 명령(아이콘 스타일·팩·연결·폴더 색 등)은 설정을 `ConfigurationTarget.Workspace`
    (열린 폴더의 `.vscode/settings.json`)에 쓴다. 그래서 따라갈 때는 열린 프로젝트마다 `<basePath>/.vscode/settings.json` 도 같은
    주기로 보고, VS Code 처럼 따라가는 설정 위에 읽는다(`CoolVsCodeSettings.read(text, base)`: 객체는 키별로 합치고 목록은 바꿈).
    그 프로젝트의 아이콘은 `CoolIconsSettings.forProject` 가 `ThreadLocal` 범위(`Scope`)로 그 설정을 쓰게 한다(세 아이콘 제공자가
    감쌈, 아이콘 조회는 동기라 범위 안에서 끝남). 강조색은 IDE 에 테마가 하나라 따라가는 파일 것만(Cool Theme Kit 도 사용자 설정에 씀).
    여러 폴더 작업 영역(`.code-workspace`)은 아직 없음.
- **아이콘 팩(2026-11-29)**: VS Code `activeIconPacks`(16개, 기본 9개는 `packDefault`). 팩마다 따로 바꾼 결과를 더하면 틀린다
  (`redux`·`ngrx` 둘 다 `action.ts` 에 아이콘을 줘서 하나만 끄면 그대로, 둘 다 끄면 없음). 그래서 내보내기(`exportPacks`)가 팩
  없음·팩 하나씩·만날 수 있는 두 팩(같은 이름을 바꾸거나, 한쪽이 `pycharm` 이고 다른 쪽이 Python 파일을 바꿈)으로 이름마다 기대는
  팩들을 찾고, 그 팩들의 모든 조합 테마를 만든다. `syncIcons` 가 `packIcon <kind> <이름> <켜진 팩들> <아이콘|->` 로 적고,
  `CoolIcons.mapped` 가 이름이 기대는 팩 중 켜진 것들의 줄을 쓴다. 표본 조합·모든 팩·팩 없음을 `CoolIconPacksTest` 가 VS Code
  테마와 비교. 팩 아이콘(`all-<style>`, `none-<style>`)도 스타일마다 복사. `mapping.tsv` 의 같은 이름(대소문자만 다름)은 VS Code 처럼
  JSON 에서 나중 것. 층은 Cool Theme Kit PR #107 부터 이미 있는 이름을 대소문자 상관없이 건너뛰어(`META-INF` 가 층의 `meta-inf` 가
  아니라 `idea` 폴더) 그런 이름이 거의 없다(2026-12-10 동기화로 확인).
- **VS Code 프로필·언어(2026-12-10)**: VS Code 는 창의 프로필마다 확장이 달라(프로필의 `extensions.json`, 꺼진 확장은
  `globalStorage/state.vscdb` `extensionsIdentifiers/disabled`) 이름의 언어와 Material 이 채우는 이름이 달라진다. 이 PC 의
  D:\dev 프로젝트는 작업 프로필(Python-Data 등)에서 열리고 거기서는 Copilot Chat 이 꺼져 있다(`chat.disableAIFeatures`).
  사용자 결정으로 작업 프로필 기준: `gradle.properties` `vscodeProfile=Python-Data`, 내보내기는 `VSCODE_PROFILE` 의 확장만 읽고
  (`vscode-profile.txt` 에 적음) `syncIcons` 가 같은지 확인한다. 그래서 `.copilotmd` = Material markdown(VS Code 와 같음).
  내보내기의 `languages.json`(그 프로필에서 VS Code 가 아는 파일 이름·확장자 → 언어)을 `syncIcons` 가 아이콘 있는 언어만
  `languageFileName`·`languageExtension` 줄로 `mapping.tsv` 에 적고, `CoolIconResolver` 는 IDE 가 언어를 모르거나 일반 텍스트
  (`TEXT`)로만 알 때 VS Code 언어의 아이콘을 쓴다(`.compute` = HLSL). IDE 가 아는 언어는 그대로 먼저(바꾸면 기존 비교가 흔들림).
- 남은 차이 후보: 층 설정의 세부(`iconThemeByName`, 모드 override, 다른 테마), 번들에 없는 역할 표시 아이콘(연결로 생긴
  `role-<역할>-<x>` 가 dist 에 없으면 표시 없이), 여러 폴더 작업 영역(`.code-workspace`), 팩과 연결이 겹칠 때의 `roleOwn`(기본 팩
  기준). 이 PC 의 프로젝트 파일 이름 4,990개는 모두 이름·확장자로 맞아서(남은 것은 해시 이름·`.adml`·`.mts`, 양쪽 같은 아이콘) 언어로
  고르는 아이콘의 차이는 사실상 없다(2026-11-29 확인).
- **강조색(2026-11-27)**: VS Code `accentColor`·`accentTargets`(`controls`·`tabs`·`folders`)와 같은 설정·프리셋·색
  (`CoolAccent` = Cool Theme Kit `src/themes/accent.ts` 포팅). Islands Dark·Light 에만 적용(VS Code 가 Cool Islands 에만 칠하듯).
  - 테마 색: `CoolThemeCustomizer` 가 플랫폼의 `UIThemeCustomizer`(`open` 서비스, `overrides="true"`)로 테마를 읽을 때
    Islands 의 이름 색 중 `blue-N` 을 가리키는 것(`accent-brand-bg`·`text-link`·`selection-bg-active`·`tab-selected-*` 등)만
    바꾼다. 팔레트 자체(`blue-*`)는 두어서 색 이름이 붙은 배지·태그는 파랑 그대로. IDE 는 테마를 한 번만 읽어서 **다시 시작해야**
    보인다(설정을 바꾸면 알림에 다시 시작 버튼, VS Code 의 창 다시 로드와 같은 자리).
  - 바로 바뀌는 것(`CoolAccentApplier`): `controls` = `UIManager` 키(배지·눌린 버튼·스크롤바, 원래 불투명도), 편집기 선택 영역·
    Ctrl+클릭 링크. 편집기 구성표는 바꾸지 않는다: 쓰이는 구성표는 IDE 가 저장하는 사본(`_@user_Islands Dark`)이라 바꾸면 강조색이
    사용자 설정에 남는다(2026-11-27 샌드박스에서 확인). 그래서 편집기마다 자기 색(`editor.getColorsScheme()`, 메모리에만 있음)을
    바꾸고, 구성표 색이 Islands 값 그대로일 때만(사용자가 바꾼 색은 둔다). 시작 때는 `ProjectActivity`·`EditorFactoryListener` 가 건다.
  - `folders`: 폴더 색으로 칠해지는 아이콘(`folder-color.txt`, 일반 폴더·`*ignore` 파일)을 `CoolRecoloredIcons` 가 그 색으로 다시
    그려 시스템 폴더(`cool-theme-kit/icons/<style>/<해시>/`)에 쓰고 읽는다(아래 "아이콘 색" 과 같은 길).
  - 같은 값인지: Cool Theme Kit `bun run export:jetbrains` → `out/jetbrains/accent.json`(프리셋, `accentColors` 결과 896개,
    Islands 편집기 색)·`folder-color.json`(스타일마다 기본색·시험색으로 그린 아이콘) → `syncIcons` 가 `src/test/resources/coolthemekit/`
    로 복사 → `CoolAccentTest`·`CoolFolderColorTest` 가 비교.
  - 확인하지 않은 것: 체크박스·라디오(SVG 아이콘이라 이름 색을 따르는지 모름), 편집기 밖에서 구성표 색을 쓰는 곳, 일반 폴더 아이콘의
    화면(단위 테스트로만 VS Code 와 같음을 확인).
- 샌드박스 창은 `java.exe`(PyCharm `jbr`)라 computer-use 로 보려면 따로 허락이 필요하다(앱 이름 대신 경로
  `C:\Program Files\JetBrains\PyCharm 2026.3\jbr\bin\java.exe` 로 요청). 다른 세션도 같은 샌드박스·`build/` 를 쓰면 gradle 이 서로
  밟으니, 동시에 돌 때는 프로젝트를 scratchpad 로 복사해서 `runIde`·`test` 를 돌린다(복사본은 자기 `.intellijPlatform/sandbox` 를 가짐).
