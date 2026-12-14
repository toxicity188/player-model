# PlayerModel 구현 및 검증 보고서

2026년 12월 14일 기준. 라이브러리 1.0.0의 로컬 빌드와 Paper 전시를 검증했다. 외부 게시, 릴리스 생성, 원격 푸시를 하지 않았다.

## 패키지와 파서 리팩토링 검증

공개 진입점 `PlayerModel`은 유지했다. 기존 단일 패키지에서 이동한 타입은 [패키지 이관표](../README.md#package-migration)에 따라 import를 고치고 다시 컴파일해야 한다. 기존 소비자 바이너리와 호환되지 않는다. 좌표와 버전은 바꾸지 않았다.

BetterModel v3의 `api/src/main/java/kr/toxicity/model/api/data/raw`에서 `ModelData`, `ModelGroup`, `ModelOutliner`의 역할 분리를 참고했다. 아래 표의 커밋을 로컬에서 확인했다. `blockbench.data.BlockbenchData`가 4.x 인라인 그룹과 5.x UUID 참조를 해석한다. 숨긴 그룹도 참조 중복을 검사한다. 바닐라 장비 정의와 다운로드 메타데이터는 Gson으로 레코드에 바인딩한다. 출력 JSON과 CMD 구성 방식은 유지했다.

- IntelliJ IDEA에서 Gradle 두 모듈을 동기화했다. MCP `get_file_problems(errorsOnly=false)`로 루트와 두 모듈의 Java, 테스트, Gradle Kotlin DSL을 전수 검사했다. 변경 전 28개 파일에서 경고 27건과 약한 경고 3건을 확인했다. 변경 후 같은 범위 39개 파일에서 경고 10건이 남았다. 양쪽 모두 오류는 0건이다.
- 남은 경고는 Paper의 실험적 `CustomModelDataComponent` 사용 6건과 `compileOnly(libs.paper)`의 전이 의존성 4건이다. IDEA가 표시한 대상은 Guava, Log4j API, Plexus Utils, Commons Lang이다. 서버 제공 API 및 버전을 유지했고 경고를 억제하지 않았다. 라이브러리와 단위 테스트에는 경고가 없다.
- 독립 소비자와 MCTest 빌드 스크립트는 루트 IDEA 프로젝트의 소스 범위 밖이다. 각각 Java 21 소비자 실행과 Loom 클라이언트 실행으로 검증했다. 검사는 파일별 MCP 결과를 합산했다.
- 예제와 1.21.4, 26.3, 26.4 공식 클라이언트별로 정렬된 경로의 UTF-8 바이트와 파일 내용을 차례로 SHA-256에 넣었다. 리팩토링 전후 네 결과가 일치했다. `BlockbenchTest`와 `ClientTest`에서 기준값을 검사한다. 인라인·참조 그룹 동등성, 숨긴 참조, 잘못된 숫자와 명시적 null 입력도 검사했다.
- 최종 빌드로 MCTest 19개 장면을 다시 실행했다. 팩 로드 1회, SHA-1은 아래 기존 기록과 일치했다. `verification/mctest/run/mctest/screenshots/`의 새 PNG 33장을 기존 `verification/evidence/`와 비교했다. 23장은 화면 상단 148행을 제외한 모든 픽셀이 일치했다. 나머지 10장은 날개, 광택, 네이티브 비교 장면이다. 육안으로 형상이나 장착 위치의 회귀를 발견하지 못했다. 기존 캡처는 그대로 보존했다.

## 구현 결과

- **구현 및 검증 완료** — Java 21 라이브러리, Java 25 Paper 플러그인, 리소스팩 컴파일, 런타임 스킨·장비 조회, 네임스페이스, 염색, 트림, 별도 날개 모델, 정적 Blockbench 장비, 독립 소비자 실행.
- **실제 화면 검증 완료** — Paper 26.3 빌드 277, BetterModel 3.8.0, ViaVersion 5.13.0, Minecraft 26.4 클라이언트. [원본 PNG 33장](evidence/)과 [재현 절차](mctest/README.md)를 보관했다.
- **실패한 조합** — Paper 26.4 빌드 67에서 PlayerModelTest 단독 전시는 실행됐다. BetterModel 3.9.0 개발 JAR은 Cloud 명령 초기화 중 `ClassNotFoundException: net.minecraft.commands.synchronization.ArgumentTypeInfos`로 비활성화됐다. 사용자 지시에 따라 26.3 서버와 ViaVersion으로 전환했다. 기존 26.4 월드를 열지 않고 `gallery263`을 생성했다.
- **미검증** — 1.21.4 네이티브 렌더링은 [MCTest 배포 저장소](https://maven.coolerpromc.com/releases/com/coolerpromc/mctest/)의 `mctest-fabric-1.21.4/maven-metadata.xml`이 HTTP 404여서 실행하지 않았다. 26.3은 서버와 공식 에셋을 검사했고, 네이티브 26.3 클라이언트는 별도 실행하지 않았다. GitHub Actions 원격 실행과 실제 외부 Maven 게시는 수행하지 않았다.

## 공개 API 및 책임 분리

```java
var model = PlayerModel.builder()
    .namespace("bettermodel")
    .targetVersion("26.4")
    .vanillaAssets(VanillaAssets.fromJar("26.4", clientJar))
    .equipmentDirectory(equipmentRoot)
    .build();
for (var resource : model.resources()) {
    pack.add(resource.path(), resource.bytes());
}
var head = model.skin(image, SkinType.SLIM).part(PlayerLimb.HEAD);
var chest = model.equipment(EquipmentData.builder()
    .slot(EquipmentSlot.CHEST)
    .asset(ResourceKey.of("example", "knight"))
    .color(0xAA3311)
    .build()).part(PlayerLimb.CHEST);
```

BetterModel은 리로드 시 컴파일한 엔트리를 자체 팩에 합치고 해당 팩과 스냅샷을 함께 교체하면 된다. 플레이어 상태가 바뀌면 `ModelData.itemModel()`과 `strings()`, `colors()`, `floats()`, `flags()`를 전부 덮어쓴다. `part()`가 null이면 해당 디스플레이를 제거한다. 착용 해제는 `CompiledParts.EMPTY`로 표현한다. 날개는 `wings()`에서 읽는다. 스킨과 슬롯마다 디스플레이를 분리해 네이티브 glint가 스킨으로 번지지 않게 했다.

컴파일 시 정규화한 Minecraft 요소와 재질 바인딩을 공통 `Pack`에서 출력한다. 동일 바이트는 SHA-256 기반 경로로 공유한다. 장비 선택은 슬롯·파츠별 아이템 정의의 문자열 분기와 연결했다. 색상 지정이 없는 기본 조회는 컴파일된 결과를 재사용한다. 다운로드, 파싱, PNG 처리는 런타임 조회 경로에 없다. 공개 결과에는 Gson 객체와 서버 타입이 없다.

기존 BetterModel의 스킨 앞 아머 색상 9개는 제거했다. 스킨 색상은 0부터 시작한다. 장비 색상은 0이 염색, 1–8이 팔레트다. 서로 다른 기본 염색값이 여러 개이면 9부터 확장한다. DynamicUV의 면 순서와 U 우선 루프, 알파 3단계, 선택적 이진 플래그를 보존했다. ArmorModel의 종아리 한 모델에 있던 #1 레깅스 면과 #0 부츠 면을 슬롯별로 분리했다. 팔뚝용 바닐라 아머는 추가하지 않았다. 세부 이관 절차는 [README](../README.md)에 있다.

BetterModel 실험은 공개 `BetterModel.limb("steve")`, `ModelProfileSkin`, `DummyTracker`를 사용했다. 동일한 로컬 PNG를 제공하고 BetterModel이 완성한 팩을 첫 요청 시 합쳤다. **기존 BetterModel 내부 컴파일러는 교체하지 않았다.** 실제 이관에는 엔진의 스킨·장비 로더를 위 API에 연결하고 각 본의 별도 장비 디스플레이, 교체 및 해제 수명주기를 연결하는 변경이 남는다.

## 참조 소스

| 저장소 | 브랜치 또는 태그 및 커밋 | 대조한 지점 |
| --- | --- | --- |
| [BetterModel](https://github.com/toxicity188/BetterModel/tree/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f) | v3 `97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f` | ModelData, ModelOutliner, BlueprintElement, CubeRotationGroups, MathUtil, SkinManagerImpl, ArmorManager, PlayerLimb, SkinData, PlayerArmor, ArmorItem, NMSImpl, Packs, Paper 로더 |
| [BetterModel 릴리스](https://github.com/toxicity188/BetterModel/tree/af59125f8f9f49b734562deda1418b6adc7b9212) | 3.8.0 `af59125f8f9f49b734562deda1418b6adc7b9212` | core/src/main/resources/steve.bbmodel 피벗, ModelRenderer.create, BukkitAdapter, DummyTracker.spawn, 버전 선택 |
| [BetterModel 개발본](https://github.com/toxicity188/BetterModel/tree/bd8f8f95571abac89e3b894a6d5e1d24c61fe8c3) | 로컬 v3-dev HEAD `bd8f8f95571abac89e3b894a6d5e1d24c61fe8c3` | 인접 저장소의 기존 3.9.0 개발 JAR 사용. 해당 JAR의 빌드 커밋은 별도로 증명하지 못했다. |
| [DynamicUV](https://github.com/toxicity188/DynamicUV/tree/f79e56d52a0b48875f55708d4d37a1921b8938ce) | master `f79e56d52a0b48875f55708d4d37a1921b8938ce` | UVModel, UVElement, UVFace, UVIndexer, UVModelData, UVUtil, UVLoadContext, UVPos. 플레이어 UV 표는 BetterModel에서 추출했다. |
| [ArmorModel](https://github.com/toxicity188/ArmorModel/tree/cce06ff398a7d9e05f0f122d082050f148009d6e) | master `cce06ff398a7d9e05f0f122d082050f148009d6e` | ArmorResource의 JSON 10개, ArmorDataResult, ArmorCustomModelData, ArmorImageProcessor, ArmorTrimPalette, ArmorNameMapper |
| [viewel](https://github.com/toxicity188/viewel/tree/374fd69182114d60b6cb02e863770eecba125c12) | master `374fd69182114d60b6cb02e863770eecba125c12` | verification/AGENTS.md, verification/mctest의 Loom 빌드, scenario.mjs, test-plugin 빌드 |
| [run-task](https://github.com/jpenilla/run-task/tree/bcb38d0cc80214acb0ce20b3972d32339d6d28d2) | master `bcb38d0cc80214acb0ce20b3972d32339d6d28d2`, v3.1.0 `cc6a7544bae9df5879c857a2d0dff969e082404c` | RunServer, AbstractRun, [위키](https://github.com/jpenilla/run-task/wiki) master `19bc0e7758e630c49b7e71a5f06a8ea05d42a206`의 서버 빌드 및 GitHub 다운로드 DSL |
| [resource-factory](https://github.com/jpenilla/resource-factory/tree/a895db5ccb05c1fb69d2bdbc6d3c91f1f21dd05e) | master `a895db5ccb05c1fb69d2bdbc6d3c91f1f21dd05e`, v1.5.0 `57e46ef7ab9aab315eb15fdf28665e06c22454b1` | PaperPluginYaml, 서버 의존성 및 클래스패스 설정 |

MIT 소스 귀속은 [NOTICE](../NOTICE)에 보존했다. jpenilla 두 프로젝트는 Apache-2.0 빌드 플러그인으로 사용했다. Mojang JAR과 추출한 바닐라 PNG는 배포 파일에 넣지 않았다.

## 실행 결과

Windows 11, Java 25.0.4.1, 라이브러리 Java 21 도구 체인, Gradle 9.9.4, Node 24.13.1. Gson 2.15.0, JOML 1.10.9, JetBrains annotations 26.1.0, JUnit 6.1.3, Shadow 9.6.1, run-paper 3.1.0, resource-factory 1.5.0을 사용했다.

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --rerun-tasks
node verification/consumer/verify.mjs --download
.\gradlew.bat :test-plugin:runServer --console=plain --no-configuration-cache
.\gradlew.bat -p verification/mctest runClient --console=plain
node verification/mctest/control.mjs connect key=f1 capture
git diff --check
```

- 오프라인 `test check --offline`에서 자동 테스트 10개 통과, 로컬 JAR이 필요한 1개는 조건부 제외. 실제 JAR을 지정한 전체 빌드에서 11개 통과, 실패·제외 0개. Gradle 태스크 20개 실행. Javadoc 경고 0개. 테스트 플러그인에는 별도 JUnit 테스트가 없고 실제 클라이언트로 검사했다.
- Blockbench 4·5, 중첩 회전과 UV, 외부·내장 PNG, 중복·잘못된 UUID, 경로 이탈, 비정상 수치, 제한 초과, 입력·출력 복사, 정렬과 참조 폐쇄성, 팔레트와 마스크, 해시 불일치·HTTP 실패·캐시 교체를 확인했다.
- 공식 [Mojang 버전 목록](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)에서 지정 버전으로 받은 JAR의 SHA-1을 대조했다. 1.21.4 `a7e5a6024bfd3cd614625aa05629adf760020304`에서 2,861개, 26.3 `e877b6a07acd633fb3bb475002175cec036e7b87`와 26.4 `4c2bf9e253762186ec9d85a4583ace96caa2a82e`에서 각각 2,875개 엔트리를 생성했다. 각 JAR의 version.json, equipment, items, 팔레트와 아틀라스를 확인했다. 26.4의 CuboidRotation, ElytraModel, WingsLayer, AvatarRenderer도 대조했다.
- 독립 Java 21 소비자는 로컬 Maven 좌표로 해석했다. 스킨과 커스텀 모델 리소스 1,599개, 공식 다운로드 후 바닐라 포함 2,875개를 확인했다. POM 런타임 의존성은 Gson과 JOML이다. 클래스 파일 버전 65, 소스·Javadoc JAR, MIT 고지, 플러그인 descriptor와 재배치한 Gson을 검사했다. Paper가 제공하는 JOML과 BetterModel 클래스는 플러그인에 중복 포함하지 않았다.
- 라이브러리 JAR SHA-256 `58528086dda8007063c0bbff0eb77ef380e7a57bd437812a43d9ec04b7e70ac1`. 테스트 플러그인 JAR SHA-256 `6e7b7a0d0f91d99ad610261c8cf27eaf7b2c41d3346ffbec4bcdfcef1ca9ac39`.

## MCTest 화면 검사

최종 서버 로그에서 장면 명령 19개와 팩 로드 성공 1회를 확인했다. 정면·후면·측면·근접 촬영을 합쳐 원본 PNG 33장을 보관했다. 최종 JAR 재실행에서도 같은 팩 SHA-1과 장면 구성을 확인했다. 전시대 정리 후 서버와 클라이언트는 모두 정상 종료했다.

Fabric Loader 0.20.1, Fabric API 0.169.3+26.4, Loom 1.19.7, MCTest 26.4.0.1, mctest-mcp 0.4.0. 해상도 1280×720, GUI 배율 2, 기본 FOV, 렌더 거리 16, 서버 시야 5, 정오·맑음, 디스플레이 밝기 15/15를 사용했다. 카메라는 지면 위 1블록, 기본 거리 2.12블록이다. 정면 yaw 180°, 후면 0°, 측면 90°다. 팩 형식 104.0, BetterModel과 합친 ZIP SHA-1은 `bf5850bd662b3f6b13c65c02fbf22484ed3f5b93`이다. 서버의 ACCEPTED, DOWNLOADED, SUCCESSFULLY_LOADED 이벤트를 확인했다.

| 장면 | 판정과 관찰 |
| --- | --- |
| [스킨](evidence/gallery-front.png), [후면](evidence/gallery-back.png), [측면](evidence/classic-side.png) | 통과. 비대칭 팔과 다리, 슬림 너비, 외부 레이어 제거, 반투명 세로선과 불투명 띠 확인. |
| [BetterModel 정면](evidence/reference-front.png), [후면](evidence/reference-back.png) | 통과. 같은 스킨으로 얼굴과 몸통, 팔의 띠, 다리의 좌우 방향을 대조했다. 투시 차이가 있어 픽셀 단위 일치 판정은 하지 않았다. |
| [기본 재질](evidence/materials-front.png), [추가 재질](evidence/materials2-front.png), [마네킹](evidence/vanilla-front.png) | 통과. 철·다이아몬드·네더라이트·금·구리·사슬·가죽과 거북 투구 확인. 기존 템플릿의 어깨 비대칭과 목 부근 스킨 노출은 바닐라 마네킹과 다르다. |
| [염색](evidence/dye-front.png), [트림](evidence/trim-front.png) | 통과. 기본 가죽과 적색·청색, 고정색 장식, 금색 sentry와 레드스톤 spire 확인. 8단계 인덱스는 데이터 테스트로 검사했다. |
| [커스텀 근접](evidence/custom-close.png), [관절](evidence/joint-side.png) | 통과. 2개 네임스페이스, 금색 장식, 다른 염색, 중첩 회전 보석, 한쪽 어깨, 팔꿈치와 무릎 90° 확인. |
| [날개 대조](evidence/elytra-back.png), [측면](evidence/folded-side.png), [펼침](evidence/spread-back.png) | 통과. 마네킹과 접힌 날개 윤곽·높이를 대조했다. 펼침은 소비자가 지정한 정적 자세다. |
| [머리와 glint](evidence/native-front.png) | 통과. 호박과 스컬의 앞면, 흉갑과 팔 장비의 glint를 확인했다. 스킨과 다른 슬롯은 분리했다. |
| [적색](evidence/red-front.png), [청색](evidence/blue-front.png), [트림](evidence/sentry-front.png), [해제](evidence/empty-front.png) | 통과. 한 번 로드한 팩으로 선택을 변경했다. 새 장면에서 디스플레이를 다시 생성한다. |

## 수정 및 제약

첫 촬영에서 전후 카메라와 팔다리 굽힘 방향이 반대였다. FIXED 기준으로 회전 부호와 카메라 방향을 수정했다. 스컬은 HEAD 변환에 맞춰 높이·크기·yaw를 조정했다. 날개의 투명 면이 정면에서 사라져 역방향 면을 추가했다. 분리된 가장자리 띠는 상하면 UV 방향을 고쳐 제거했다. 바닐라와 비교해 0.9375 배율 및 등 뒤 오프셋을 적용했다. BetterModel 팩이 플러그인 초기화보다 늦게 생성돼 최초 팩 요청 시 합치도록 수정했다. 로딩 로고가 남은 첫 캡처는 폐기하고 오버레이가 사라진 뒤 다시 촬영했다.

26.4 회색조 트림은 Java 색 공간 변환으로 원본 192가 225로 바뀌었다. 원본 샘플을 읽고 기준 팔레트와 매칭해 수정했다. 눈으로만 8색을 구분하지 않고 회귀 테스트로 고정했다. 클라이언트에는 오프라인 프로필의 Realms 인증 경고와 `minecraft:end_of_frame` 후처리 경고가 있었다. 갤러리 리소스 파싱 실패나 누락 텍스처 오류는 관찰되지 않았다.

정적 큐브와 명시적 관절만 지원한다. 사용자 모델에 임의 트림을 추론하지 않는다. 메시·IK·자동 관절 절단·애니메이션 엔진·서버 정책은 구현하지 않았다. 모든 버전 및 임의 팩에 대한 호환성을 보증하지 않는다. 1.21.4의 FIXED 회전 분해는 데이터 검사만 통과했다. 결정성은 라이브러리 엔트리를 기준으로 하며 외부 BetterModel 팩 변경은 합친 ZIP 해시에 영향을 줄 수 있다.
