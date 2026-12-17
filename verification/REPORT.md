# PlayerModel 구현 및 검증 보고서

## 2.0.0 내부 타입 이름 변경 검증

2026년 12월 17일. [공개 타입 목록](../docs/README.md#public-packages)과 [BetterModel v3 소비 코드](https://github.com/toxicity188/BetterModel/tree/d830b57d9123085ddd1b6f625a6b396326a9bc78/core/src/main/kotlin/kr/toxicity/model/manager/playermodel)를 대조했다. Maven Central 2.0.0, 변경 전 커밋 `0b12947`, 변경 후 JAR의 공개 타입 14개와 빌더 2개를 `javap -protected -s`로 비교했다. 외부 계약은 동일하다. `@ApiStatus.Internal`인 `VanillaAssets.compile`의 매개변수 타입과 `CompiledParts` 생성자의 제네릭 인자만 바뀌었다. 이전 내부 타입을 직접 참조하는 코드는 호환 대상에서 제외한다.

같은 클라이언트 JAR, Knight와 RPG 장비 세 벌, 합성 스킨과 망토를 사용했다. 세 빌드에서 순서대로 기록한 경로와 원본 리소스 바이트, 관절·날개별 모델 키와 CMD 네 목록이 모두 일치했다. 기본 장비, 염색, 트림, 슬롯 합성을 포함한다.

| 클라이언트 | 회전 및 출력 설정 | 리소스 | ModelData |
| --- | --- | ---: | ---: |
| 1.21.4 | LEGACY, 기본 경로 | 2,911 | 1,779 |
| 26.3 | LEGACY, 경로 난독화, 이진 오버레이 | 2,144 | 2,031 |
| 26.4 | FREE, 기본 경로 | 2,925 | 2,031 |

배포판으로 컴파일한 독립 소비자를 새 JAR에서 실행했다. 가이드 예제 13개의 Java 21 바이트코드가 일치했다. 클라이언트 파일을 포함한 테스트 37개, 라이선스, Javadoc, 빌드, Gradle 메타데이터와 POM별 일반·Shadow 소비자 검증이 통과했다. 퍼블리싱 없이 빌드 산출물을 검증 디렉터리에 복사했다. MCTest는 실행하지 않았다.

## 2.0.0 레퍼런스 아머와 사용자 가이드

2026년 12월 15일. [Blockbench Minecraft Style Guide](https://www.blockbench.net/wiki/guides/minecraft-style-guide/)를 기준으로 큐브는 실루엣과 움직이는 부위에 배정했다. 금속은 짧은 반사광, 가죽은 갈색 계열의 명암, 로브는 세로 주름을 따라 계단식 색조 변화를 넣었다. Blockbench Desktop 5.2.4에서 [원본 세 벌](../test-plugin/src/main/resources/assets/rpg/equipment)을 Generic Model로 열어 UV와 착용 형태를 검토했다.

| 모델 | 큐브 수 변경 전 | 변경 후 | 기본 텍스처의 불투명 색상 수 | 트림 픽셀 수 |
| --- | ---: | ---: | ---: | ---: |
| Aegis | 106 | 25 | 51 | 226 |
| Ranger | 101 | 25 | 44 | 232 |
| Arcanist | 98 | 30 | 48 | 254 |

- 내장 기본·디테일, 외부 Dusk·Filigree PNG 12장을 각각 256×256에서 128×128로 다시 그렸다. 색상 수는 내장 두 장의 합집합이다. 480개 면에서 UV 폭과 높이가 해당 변의 길이를 반올림한 값과 일치한다. 두 바인딩의 UV는 서로 겹치지 않는다. 기본과 Dusk의 알파가 같고 모든 마스크 픽셀이 바인딩 0의 불투명 영역 안에 있다. 기존 관절 태그와 피벗을 비교했다.
- 동일한 로컬 서버에서 `/playermodeltest pack`으로 생성한 `http://127.0.0.1:25585/gallery.zip`을 비교했다. BetterModel 리소스와 회전 예제도 포함한다. 7,625개 항목 4,150,886 B에서 7,547개 항목 4,007,920 B로 줄었다. 차이는 142,966 B(3.44%)다. SHA-1은 각각 `138f4e5ec71a297647ed02029899a4060069b3d8`, `998963742a5fdf0853513673122653d95b92d861`이다.
- [MCTest 실행 절차](mctest/README.md)에 따라 Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0, Fabric 26.4, MCTest 26.4.0.1을 사용했다. HUD를 숨긴 클라이언트에서 `node verification/mctest/control.mjs rpg-capture`를 실행했다. 최종 팩은 한 번 로드됐다. 세 벌 모두 정면·측면·후면·사선, 팔꿈치와 무릎 90도, 슬롯별 착용, 원본 복원, 재질·염색·트림·광택을 확인했다. 한 벌은 12개, 세 벌은 36개, 네 슬롯을 따로 입힌 네 인물은 48개 디스플레이다. 다이아몬드 전신 착용도 정강이에 스킨·레깅스·부츠를 합쳐 총 12개다.
- Classic의 twist, salute, stride, roll과 Slim의 stride를 세 벌에 적용했다. 15개 장면에서 각 90틱 동안 12개 관절 모두 회전했고 디스플레이는 12개였다. 장면당 9프레임을 촬영했다. Slim의 다른 세 동작은 이번 범위에서 실행하지 않았다.
- [문서용 PNG 7장](../docs/images)은 1280×720, GUI 2, 시각 6000, 맑음, 석영 바닥, 청록색 테라코타 배경에서 촬영한 원본이다. 촬영 중에만 전시실 안쪽 Z ±5, X −5에 임시 벽을 세웠다. 기본 카메라 거리 2.12블록에서 `rpg`, `rpg_slim`, `rpg_dusk`, `rpg_dye`, `rpg_trim`, `ranger_stride`와 `rpg`의 `camera back`을 사용했다. 기존 증거는 그대로 보존했다.
- `clean checkLicenses test check build :library:javadoc :library:publishAllPublicationsToVerificationRepository`와 `node verification/consumer/verify.mjs`가 통과했다. `test --rerun-tasks "-PclientDir=.gradle/research"`로 1.21.4, 26.3, 26.4 JAR을 포함한 라이브러리 35개와 테스트 플러그인 2개를 재실행했다. 실패와 건너뜀이 없다. 로컬 POM 및 Gradle 메타데이터 소비자는 일반 실행과 Shadow 실행에 성공했다. Maven Central 2.0.0 JAR로 Java 21 예제 13개를 컴파일하고 QuickStart, FirstPack, Aegis 네 슬롯 합성을 실행했다.

## 2.0.0-SNAPSHOT 관절당 단일 아이템 검증

2026년 12월 15일. 기준 소스는 이 작업 직전의 `e6bcdb4`와 로컬 빌드 1.0.0이다. 이미 배포된 아티팩트, BetterModel 원본, 원격 저장소에는 변경이 없다. 새 버전은 로컬 검증 저장소에만 생성했다.

### API와 렌더링

- 동일 빌드의 스킨과 장비 선택을 캐시한다. `CompiledParts.compose(skin, leggings, boots)`는 각 관절에 하나의 `ModelData`를 반환한다. 해제한 선택은 인수에서 뺀다. 장비만 바꾸면 원본 이미지를 읽지 않는다. 같은 아이템 키를 유지하고 CMD를 교체한다.
- 슬롯 순서는 HEAD, CHEST, LEGS, FEET 중 해당 관절에 정의가 있는 순서다. 스킨과 slim은 flag 0, 1이고 슬롯 i는 flag 2+i다. 이진 오버레이는 그 뒤에 위치한다. 기본 투명도는 float 0부터다. 슬롯마다 string 3i부터 에셋·패턴·텍스처를 쓰고 색상은 기본 염색·트림 8색·추가 염색 순이다. 스킨 픽셀은 모든 슬롯 블록 다음에 온다. 같은 관절에서 슬롯마다 독립적인 condition과 select를 만들며 비활성 분기는 empty다.
- 1.0.0의 두 맵을 받는 레코드 생성자를 제거했다. 기존 리소스팩은 재생성해야 한다. [API 예제](../docs/runtime-integration.md)와 [원본 소스 대조 및 이식 범위](bettermodel-migration.md)를 참고한다.

### 실클라이언트 결과

Paper 26.3 build 277, ViaVersion 5.13.0, BetterModel 3.8.0 `af59125f8f9f49b734562deda1418b6adc7b9212`, Fabric 26.4, MCTest 26.4.0.1에서 확인했다. 해상도 1280×720, GUI 2, 시각 6000, 맑음, 밝기 15/15다. 기준 갤러리 SHA-1은 `200ee5f6b1cf1e65e3eabf3df7c6c43bb065a56c`, 합성 갤러리는 `6f698a9b781181ece7c7ce8625669ee2f417d335`다.

| 대상 | 기존 | 합성 | 확인 결과 |
| --- | ---: | ---: | --- |
| 피부와 바닐라 풀세트 | 24 | 12 | 정강이에 레깅스와 부츠 동시 표시 |
| RPG 3세트 | 72 | 36 | [세트별 외형](evidence/composite/rpg-front.png) 일치 |
| pm_steve | 68 | 15 | 원본 steve도 15개. 신체 12, 망토 1, 손 2 |
| pm_player | 62 | 16 | 신체 12, 명시한 날개 2와 머리 예외 2 |

- 정지 화면 92장과 애니메이션 108장을 한 번의 갤러리 팩 로드로 촬영했다. 장비 3종마다 twist, salute, stride, [roll](evidence/composite/aegis_roll-3.png)을 90틱씩 검사했다. 12개 장면 모두 원래 관절 12개에 디스플레이가 있었고 회전이 바뀌었다. [다이아몬드 stride](evidence/composite/pm-overlap.png)도 통과했다. 원본 애니메이션과 모든 틱의 수치가 일치하는지는 측정하지 않았다.
- 이전 증거에 다른 스킨과 촬영 시점이 섞여 있어 같은 서버에서 로컬 1.0.0 플러그인과 당시 리그로 다시 촬영했다. [기존 트림](evidence/composite/paths-sentry.png)과 [합성 트림](evidence/composite/sentry-front.png)을 포함해 아래 15개 장면 전부 비교 영역의 RGB 차이가 0픽셀이었다. 하늘을 제외한 y=112..669를 비교했다. trim 전시에서는 움직이는 glint가 있는 오른쪽 표본을 제외하고 x=0..799를 비교했다.
- [복합 장비](evidence/composite/pm-mixed.png), [레깅스만 해제](evidence/composite/pm-boots.png), 염색·텍스처·트림·초기화에서 디스플레이 UUID를 유지했다. 제거 후 0개였다. 외부 장비 로드와 실패 복구 후 PMTest SHA-1이 `86709dde49c365cacece222e141dbe2ca9535812`로 복귀했다.
- 원본 망토와 앞·뒤·옆을 픽셀 비교했다. 정지 중 흉갑 오프셋을 보내지 않는 문제는 기존 본의 짧은 중립 키프레임으로 해결했다. [착용 시 16픽셀 이동](evidence/composite/cape-armored.png), 해제 복원, flutter와 제거를 확인했다. [스컬](evidence/composite/pm-skull.png)과 [날개](evidence/composite/pm-elytra.png)는 별도 부착점으로 확인했다.
- [일반 상태](evidence/composite/pm-plain.png)와 [레깅스 glint](evidence/composite/pm-glint-legs.png)를 비교하면 부츠도 빛난다. 네이티브 광택은 아이템 전체에 적용된다. 1.0.0의 슬롯 격리와 다른 의도된 제약이다. 테스트는 DummyTracker와 수동 전시로 한정했다. 실제 플레이어 EntityTracker, 패킷 크기, 1.21.4 실클라이언트 화면은 검증하지 않았다.

### 비용 비교

[Performance.java](Performance.java)를 JDK 21.0.8, `-Xmx1g`에서 각 버전의 로컬 JAR와 Gson 2.15.0, JOML 1.10.9로 실행했다. 기준 버전에서는 새 compose API 호출만 제외했다. 5회 예열 후 9회 중앙값이다. 시간은 같은 장치에서도 부하와 JIT에 따라 달라진다. 혼합 입력은 26.4 클라이언트, 예제 2종, RPG 3종과 변형 및 트림이다.

| 지표 | 1.0.0 | 2.0.0-SNAPSHOT |
| --- | ---: | ---: |
| 혼합 ZIP 바이트 | 2,363,830 | 2,360,231 |
| 혼합 JSON 파일 수 | 3,891 | 3,873 |
| 혼합 JSON 바이트 | 4,429,631 | 4,434,385 |
| 모델 JSON / geometry / parent 전용 | 3,858 / 1,018 / 201 | 3,858 / 1,018 / 201 |
| 혼합 빌드 시간 | 348.33 ms | 297.74 ms |
| 혼합 빌드 할당 바이트 | 142,686,184 | 143,803,416 |
| 스킨 전용 ZIP 바이트 / JSON 수 | 969,156 / 1,586 | 968,573 / 1,582 |
| 스킨 전용 빌드 시간 | 26.72 ms | 23.14 ms |
| Classic과 금 풀세트의 출력 아이템 수 | 24 | 12 |
| 해당 출력의 strings / colors / floats / flags 총 길이 | 12 / 3,372 / 1,632 / 0 | 16 / 3,390 / 1,632 / 38 |
| Classic 인코딩 B/op | 110,168 | 110,944 |
| 기본 장비 캐시 조회 B/op | 0 | 0 |
| 금 트림 조회 / 커스텀 조회 B/op | 1,512 / 1,320 | 1,560 / 1,448 |
| 캐시된 스킨과 장비 4칸 합성 | 해당 없음 | 5.65 µs, 26,792 B/op |
| 금 흉갑 트림 조회 및 스킨과 합성 | 조회만 395 ns, 1,512 B/op | 2.23 µs, 10,808 B/op |

디스플레이와 아이템 정의 수가 줄었다. 슬롯 패딩과 플래그, 스킨 목록 복사 비용은 늘었다. 매 틱 합성할 필요가 없다. 측정값은 라이브러리 호출 스레드 할당량이며 플랫폼 스택 생성이나 네트워크 비용을 포함하지 않는다.

### 재현과 자동 검증

```powershell
.\gradlew.bat clean checkLicenses test check build :library:javadoc :test-plugin:build :library:publishAllPublicationsToVerificationRepository "-PclientDir=.gradle/research" --rerun-tasks
node verification/consumer/verify.mjs
node verification/mctest/control.mjs connect key=f1 integration
node verification/mctest/control.mjs capture
java verification/CapeComparison.java
```

라이브러리 33개와 플러그인 2개, 라이선스 헤더 55개, Javadoc, Java 21 Gradle 메타데이터 및 POM 소비자의 일반·Shadow 실행을 통과했다. 개발자 가이드와 README의 Java 예제 13개도 JDK 21로 컴파일했다. 공식 1.21.4, 26.3, 26.4 JAR로 팩과 선택자를 검사했다. 기존 UV 순서 해시는 유지했다. 합성 아이템을 포함하는 팩의 기준 해시는 새 구조로 갱신했다. 클라이언트 준비와 기준 화면 비교 방법은 [MCTest 절차](mctest/README.md)를 따른다.

---

## 1.0.0 및 이전 검증 기록

아래는 당시의 분리형 구현과 테스트 결과다. 현재 API와 디스플레이 수는 위의 2.0.0-SNAPSHOT 절을 기준으로 한다.

2026년 12월 15일 기준. 라이브러리 1.0.0의 로컬 빌드와 Paper 전시를 검증했다. 외부 게시, 릴리스 생성, 원격 푸시를 하지 않았다.

## 플레이어 태그 13종과 망토 검증

2026년 12월 15일에 [BetterModel v3 소스](https://github.com/toxicity188/BetterModel/tree/0c9051813f51223390d86d107cb4217a3483dfcb)를 조사했다. 실제 실행은 3.8.0 `af59125f8f9f49b734562deda1418b6adc7b9212`, Paper 26.3-277, ViaVersion 5.13.0, Fabric 26.4, MCTest 26.4.0.1에서 진행했다. 1280×720, GUI 2, 개인 시각 6000, 맑음, 밝기 15/15의 로컬 전시 환경이다. [이식 설계](bettermodel-migration.md)에 변경 대상과 호환성 제약을 정리했다.

### 실행 명령

```powershell
.\gradlew clean checkLicenses test check build :library:javadoc :test-plugin:build :library:publishAllPublicationsToVerificationRepository "-PclientDir=.gradle/research" --offline --rerun-tasks --console=plain
node verification/consumer/verify.mjs
```

라이브러리 33개, 플러그인 2개가 모두 통과했다. 1.21.4, 26.3, 26.4 공식 JAR로 기존 팩 해시를 검사했다. 기존 값 재구성에서 망토 아이템과 그 아이템이 참조하는 모델 한 개만 제외했다. 망토의 372개 UV, tintindex, 모서리 좌표, RGB와 입력 소유권을 별도로 검증했다. Java 21에서 POM과 Gradle 메타데이터 각각 일반 및 Shadow 소비자가 1,610개 리소스를 만들었다. 이전 1,608개에 망토 두 파일이 추가됐다. 로컬 검증 저장소만 사용했다.

IntelliJ IDEA로 변경한 두 모듈의 Java 파일 12개를 검사했다. 오류는 없었다. 테스트 플러그인에서 BetterModel 내부 API 사용 경고 43개와 Paper 실험 API 경고 6개가 남았다. verification 아래 Java 파일 두 개는 IDEA 콘텐츠 루트 밖이라 직접 실행해 검증했다.

[MCTest 준비 절차](mctest/README.md)에 따라 다음 두 Gradle 작업을 별도 터미널에서 실행한다. 새 클라이언트는 HUD를 한 번만 숨긴다.

```powershell
.\gradlew :test-plugin:runServer --no-configuration-cache
.\gradlew -p verification/mctest runClient
node verification/mctest/control.mjs connect key=f1 integration
java verification/CapeComparison.java
node verification/mctest/control.mjs motion
```

### 결과

| 검사 | 관찰 결과 |
| --- | --- |
| 동일 카메라의 13개 표면 | 원본 [앞](evidence/cape/legacy-front.png)·[뒤](evidence/cape/legacy-back.png)·[옆](evidence/cape/legacy-side.png)과 교체본 [앞](evidence/cape/cape-front.png)·[뒤](evidence/cape/cape-back.png)·[옆](evidence/cape/cape-side.png)의 (525,145)부터 230×467 영역이 각각 픽셀 단위로 일치했다. |
| 망토 | [흉갑](evidence/cape/cape-armored.png) 착용 시 y=330의 끝점이 x=684에서 700으로 이동했다. [해제](evidence/cape/cape-restored.png) 후 684로 복원됐다. [flutter](evidence/cape/cape-flutter.png)에서 몸통과 별도로 회전했다. [외부 PNG 교체](evidence/cape/pm-cape-changed.png)와 [해제](evidence/cape/pm-cape-cleared.png)를 확인했다. |
| 관절과 복수 슬롯 | [diamond_stride](evidence/cape/pm-overlap.png)에서 양쪽 정강이에 스킨, LEGS, FEET가 공존했다. 90틱 동안 각 관절에서 원점과 두 축의 점을 비교했다. 12개 관절이 움직였고 스킨과 장비의 최대 거리 차이는 0.0블록이다. 기존 RPG 3종 × 4동작도 같은 결과다. |
| glint와 네이티브 아이템 | [기본](evidence/cape/pm-plain.png)과 [머리](evidence/cape/pm-glint-head.png)·[가슴](evidence/cape/pm-glint-chest.png)·[다리](evidence/cape/pm-glint-legs.png)·[발](evidence/cape/pm-glint-feet.png)의 4개 표본 띠를 비교해 해당 슬롯만 달라짐을 확인했다. [호박](evidence/cape/pm-pumpkin.png), [스컬](evidence/cape/pm-skull.png), [겉날개](evidence/cape/pm-elytra.png)는 육안으로 확인했다. 네이티브 스컬에서는 glint를 켜도 눈에 띄는 차이가 없었다. |
| 수동 편집 | [슬림 스킨, ranger, dusk, 염색, filigree와 금](evidence/cape/pm-combination.png)을 조합했다. 채팅에서 `/pmtest cape f` 뒤 Tab이 `file:sample`을 완성했다. 기존 pm_player 62개와 pm_steve 68개의 표시 UUID가 각 편집 전후 일치했다. 제거 뒤 모두 0개였다. |
| 팩과 리로드 | 갤러리 SHA-1은 `200ee5f6b1cf1e65e3eabf3df7c6c43bb065a56c`이다. pmtest 팩은 `f2829bbbbadc2d90a2eda9fa7db74d0a71cc9df9`에서 외부 에셋 추가 시 `4166ebe8f299ec8bbd4ac3cb026195b5a2509ebe`로 바뀌었다. 제거 후 [원래 팩과 망토](evidence/cape/pm-reloaded.png)를 복원했다. 이름 충돌과 잘못된 BBModel을 거부했다. 잘못된 파일로 리로드가 실패한 뒤 기존 68개 표시와 선택 장비를 유지했다. |

원본 비교에는 BetterModel의 SkinData와 원본 UVModel을 사용했다. ProfiledDummy의 망토 표시 조건만 테스트 매퍼로 우회했다. 정지 중 offset을 바꿔도 화면에 즉시 반영되지 않아 3.8.0에서는 위치가 다른 자식 본으로 교체했다. 첫 장시간 실행에서 Paper가 명령 빈도로 접속을 종료해 테스트 명령 간격을 24틱으로 늘린 뒤 전체 시나리오를 다시 통과했다. 서버 제한은 변경하지 않았다.

실행하지 않은 항목은 3.9.0 개발 소스 빌드, 실제 플레이어 EntityTracker 교체, 외부 플러그인의 동작 호환성, 네트워크 프로필 다운로드, 1.21.4의 화면 비교와 패킷·메모리 계측이다. 아래의 이전 결과는 해당 시점의 기록이다.

## 라이브러리 배포 검증

2026년 12월 15일에 `io.github.toxicity188:playermodel:1.0.0`을 로컬 저장소에 게시했다. [개발자 안내](../docs/publishing.md)의 빌드 명령을 에셋 없이 실행하고 `-PclientDir=.gradle/research --offline --rerun-tasks`로 다시 실행했다. 이전 기록의 `:library:publishLibraryPublicationToVerificationRepository`는 이제 `:library:publishAllPublicationsToVerificationRepository`로 실행한다.

- 클라이언트 JAR 3개를 사용한 테스트 34개가 통과했다. 누락 검사가 실패하는지 먼저 확인한 뒤 Java 파일 53개에 헤더를 적용했다. 기존 본문과 BetterModel 고지는 그대로다.
- 배포 대상은 `library`의 `maven` publication 하나다. POM과 Gradle 메타데이터에서 Gson 2.15.0은 컴파일 및 런타임, JOML 1.10.9는 런타임에만 포함됐다. JetBrains Annotations는 배포 의존성에서 제외됐다.
- `node verification/consumer/verify.mjs`로 POM과 Gradle 메타데이터를 각각 강제했다. Java 21 일반 실행과 Shadow 재배치 실행 모두 1,608개 리소스를 생성했다. 세 JAR에서 LICENSE와 NOTICE를 확인했다. 플러그인, 게임 에셋, 검증 모델, 외부 라이브러리 클래스는 없었다.
- 일회용 키로 `-PreleaseTarget=central :library:signMavenPublication`을 실행했다. GnuPG로 JAR 3개, POM과 모듈 메타데이터의 서명 5개를 검증하고 키를 폐기했다.
- 태그 검사에서 `1.0.0`만 통과했다. `v1.0.0`, `1.0.1`, `1.0.0-SNAPSHOT`은 실패했다. 두 원격 배포 태스크는 `--dry-run`으로 실행 순서만 확인했다. GitHub Actions 실행, 실제 인증과 원격 업로드는 검증하지 않았다.

참고한 로컬 체크아웃과 파일은 다음과 같다.

- [viewel 374fd69182114d60b6cb02e863770eecba125c12](https://github.com/toxicity188/viewel/tree/374fd69182114d60b6cb02e863770eecba125c12) — `build.gradle.kts`, `LICENSE_HEADER`, `buildSrc/src/main/kotlin/viewel.publication.gradle.kts`, `.github/workflows/{ci,release}.yml`, `verification/consumer/settings.gradle.kts`
- [DynamicUV f79e56d52a0b48875f55708d4d37a1921b8938ce](https://github.com/toxicity188/DynamicUV/tree/f79e56d52a0b48875f55708d4d37a1921b8938ce) — `library/build.gradle.kts`, `.github/workflows/release.yml`
- [ArmorModel cce06ff398a7d9e05f0f122d082050f148009d6e](https://github.com/toxicity188/ArmorModel/tree/cce06ff398a7d9e05f0f122d082050f148009d6e) — `library/build.gradle.kts`, `LICENSE_HEADER`. 해당 리비전에는 GitHub Actions 워크플로가 없었다.

## BetterModel 직접 연동

기존 수동 갤러리와 `Reference` 비교 장면을 유지했다. [명령어와 외부 에셋](gallery.md#bettermodel-직접-테스트)은 별도 `/pmtest` 경로에서 동작한다. BetterModel 본체와 PlayerModel 라이브러리는 변경하지 않았다.

### 확인한 호출 경로와 이식 지점

실행 기준은 [3.8.0](https://github.com/toxicity188/BetterModel/tree/af59125f8f9f49b734562deda1418b6adc7b9212)이다. 기본 [v3](https://github.com/toxicity188/BetterModel/tree/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f)와 [v3-dev](https://github.com/toxicity188/BetterModel/tree/19048a6af748c8cb8b682e72dbd1fef8604d38b7)의 소스도 대조했다. 두 브랜치에서 모델 빌드와 텍스처 인덱싱이 바뀌었지만 `BoneTag`, `BoneTagRegistry`, `BoneItemMapper`, `BoneRenderContext`, `ModelAssetsEvent`, `PackZipper` 계약은 동일했다. 개발 브랜치 바이너리는 실행하지 않았다.

1. [PlayerTag](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java)는 플러그인 활성화 때 전용 태그 전체의 중복을 먼저 검사한다. `BoneTagRegistry.addTag`는 중복 예외를 던지기 전에 기존 항목을 덮어쓴다. `pm{skin|head|chest|legs|feet}{PlayerLimb.tag()}` 60개와 `pmwingleft`, `pmwingright`를 등록한다. 예를 들어 흉부 관절의 스킨은 `pmskinpc`, 흉갑은 `pmchestpc`다. [pm_player.bbmodel](../test-plugin/src/main/resources/pm_player.bbmodel)은 기존 gallery_rig의 피벗과 세 애니메이션을 사용한다. 12개 관절마다 같은 피벗에 자식 5개를 둔다.
2. [PlayerAssets](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerAssets.java)는 외부 입력을 모아 Gson 주입, 독립 네임스페이스 `pmtest`, 경로 난독화, `FREE` 회전을 적용한다. 버전별 바닐라 편집본이 있으면 `VanillaAssets.extract()`와 `of()`를 쓴다. 디렉터리 검색, 교체 재질, 트림, 팔레트는 라이브러리 빌더에 위임한다. 다른 팩과 네임스페이스를 공유하려면 소유자의 세 경로 할당기를 `naming(...)`으로 전달한다.
3. [PackBridge](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PackBridge.java)는 `BetterModelPlugin.kt`의 첫 `ServerLoadEvent` 전에 구독한다. `reload`가 만든 `PackZipper`의 기본 `assets()`에 `PluginStartReloadEvent`에서 바이트 공급자를 등록한다. `ModelManagerImpl.importModels`는 `ModelAssetsEvent(PLAYER)`를 발행한 뒤 모델을 병렬로 파싱한다. 이때 `ModelAsset.of`로 리그를 추가한다. `ModelImporter.BBMODEL`과 `BoneName.of`가 태그를 해석하고 `toRenderer`와 `RendererGroup`이 `toItemMapper()`로 실제 매퍼를 선택한다.
4. 시작 시 `PluginEndReloadEvent`, 수동 리로드 시 `BetterModel.platform().reload()`의 성공 결과에서 `BetterModel.limb`의 매퍼 62개와 `PackResult.stream()`의 모든 PlayerModel 경로·바이트를 검사한다. 3.8.0에서 시작 이벤트와 에셋 수집은 리로드 호출 스레드에서 동기적으로 실행된다. 검증된 항목만 클라이언트 버전에 맞는 메타데이터와 묶어 루프백에서 추가 팩으로 전송한다. 기존 갤러리의 ZIP 조합 경로는 별개다.
5. [Preview](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/Preview.java)는 `ModelRenderer.create(location)`으로 `DummyTracker`를 생성한다. `pipeline`에서 만든 `RenderedBone`은 최초 생성과 `Tracker`의 `completeContext` 완료 시 매퍼를 호출한다. 같은 좌표의 더미도 구분하도록 `BoneRenderContext.source()`의 객체 동일성으로 아이템을 조회한다. [GalleryPlugin.item](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java)은 모델 키, CMD 네 목록, 광택을 적용한다. 변경한 슬롯의 스택만 다시 만들어 캐시에 넣고 `TrackerUpdateAction.itemMapping()`으로 갱신한다. 매 프레임 인코딩이나 컴파일은 없다.
6. [PlayerState](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerState.java)는 Paper 상태를 주 스레드에서 읽고 스킨을 비동기로 가져온다. [Integration](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/Integration.java)은 명령, 자동완성, 메인 스레드 반영 및 정리를 담당한다. 더 늦게 내린 스킨·슬롯 변경을 이전 비동기 응답이 덮어쓰지 않도록 한다.

### 검증 결과

* `./gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --offline --no-configuration-cache --rerun-tasks` 통과. 1.21.4, 26.3, 26.4 클라이언트 JAR을 사용했다. 라이브러리 32개와 플러그인 2개가 모두 통과했다. 새 단위 검사는 62개 태그의 피벗을 대조한다. 플러그인 JAR에서 리그, 재배치 Gson, BetterModel 선택 의존성과 로드 순서를 확인했다. IntelliJ로 연동 클래스 6개를 검사했다.
* `node verification/consumer/verify.mjs`에서 일반·재배치 Java 21 소비자가 각각 1,608개 리소스를 확인했다. 기존 Shadow의 JOML Kotlin 메타데이터 중복 경고가 있었다.
* [실행 절차](mctest/README.md#bettermodel-integration)에 따라 run-task Paper 26.3-277, ViaVersion 5.13.0, Fabric 26.4, MCTest 26.4.0.1, 1280×720, GUI 배율 2를 사용했다. `node verification/mctest/control.mjs integration`에서 명령 18종, 잘못된 슬롯 조합·팔레트·광택, 스킨, 초기화, 애니메이션과 장비 전환을 검증했다. 장비 Tab 목록도 실제 채팅창에서 확인했다.
* [혼합 장비](evidence/integration/pm-mixed.png), [stride 1](evidence/integration/pm-stride.png), [stride 2](evidence/integration/pm-stride2.png), [레깅스만 해제](evidence/integration/pm-boots.png)에서 같은 표시 엔티티 UUID 62개가 유지됐다. 이 구간의 테스트 팩 로드는 한 번이다. 제거 및 성공한 리로드 뒤에는 표시 엔티티가 0개였다. 관전자 카메라의 발 위치가 바닥보다 낮아 생긴 가림을 눈높이 기준으로 보정했다.
* 기본 3,354개 항목의 SHA-1은 `563908821f9ef0322dd09ec017b79e18e96278d2`다. 기본 리그와 충돌하는 `steve`를 거부한 뒤 같은 서버에서 [외부 장비](evidence/integration/pm-external.png) `pmprobe:nested/crest`를 등록했다. 3,357개 항목의 SHA-1은 `fe2e667e02c1b6c20beb401f374b32a854f49e19`다. 잘못된 BBModel로 리로드하면 기존 모델과 선택을 유지했다. 파일 제거 후 원래 해시를 복원했다. 기본·추가·복원 팩 모두 `SUCCESSFULLY_LOADED`를 확인했다. 두 실패 시나리오의 경고는 의도한 결과다.
* [실제 착용 동기화](evidence/integration/pm-sync-final.png)에서 가죽 흉갑, `#FF3767`, sentry/gold, 강제 광택을 확인하고 임시 장비를 해제했다. 오프라인 플레이어는 UUID에 맞는 기본 스킨을 사용했다. 인증된 온라인 프로필의 원격 PNG 다운로드는 실서버에서 검증하지 않았다.
* [외부 바닐라 정의와 팔레트](evidence/integration/pm-palette.png)는 26.4 JAR의 철 장비 정의와 금 팔레트를 테스트 폴더에 임시로 넣어 검증했다. `equip chest pmvanilla:custom`, `trim chest sentry pmpalette:custom`, `trim chest clear`가 모두 성공했다. 두 임시 파일은 제거했다.
* 기존 갤러리 `paths` 10개 장면과 `ranger_stride`를 실행했다. 12개 관절이 움직였고 대응 레이어의 최대 오차는 0.0이었다. 기존 전체 장면과 다른 버전의 클라이언트는 이번에 재실행하지 않았다.

### 엔진에 제안하는 API

* 태그 등록 전 일괄 중복 확인과 소유자별 해제 핸들이 필요하다. 현재 같은 JVM에서 플러그인만 교체하면 전역 레지스트리에 이전 태그가 남는다. 에셋은 `/pmtest reload`로 갱신하고 플러그인 바이너리 교체 때는 서버를 재시작한다.
* `BoneRenderContext`에 소비자별 상태를 연결할 수 있으면 별도 동일성 맵을 제거할 수 있다. 3.8.0은 빈 매핑 본에도 표시 엔티티를 생성한다. 대규모 이식 전 빈 슬롯의 지연 생성과 갱신 비용을 검토해야 한다.
* 충돌을 반환하는 팩 추가 API와 모델·팩을 함께 사전 검증하고 교체하는 리로드 API가 유용하다. 현재 `PackAssets.add`는 기존 경로를 조용히 유지하고, 이벤트 버스는 예외를 던진 구독자를 제거한다. 테스트 플러그인은 경로별 검증과 별도 스냅샷으로 보호한다. BetterModel 자체의 전역 모델 교체까지 되돌릴 수는 없다.

## 버전과 회전 모드 분리

기존에는 `PlayerModel.Builder.targetVersion`과 `VanillaAssets` 생성자·다운로더가 `checkVersion`에서 세 버전만 허용했다. `Pack.baseline`은 1.21.4 여부를 `Equipment.Compiler.baseline()`에 전달했다. `Blockbench`는 그 값으로 회전 분해 여부를 정했고, `Pack.geometry`는 그룹 회전을 `display.fixed`에만 기록했다. `Vanilla`도 1.21.4 여부로 트림 경로를 선택했다.

이제 다운로드는 안전한 클라이언트 ID로 Mojang manifest를 정확히 조회한다. JAR의 `version.json`이 있으면 ID를 대조한다. `targetVersion`을 명시하면 소스와의 일치 여부도 검사한다. 추출기는 파일 경로로 두 팔레트 형식을 인식한다. 같은 팔레트 ID가 양쪽에 있으면 실패한다. 회전은 버전과 독립적으로 `LEGACY`가 기본이며, 갤러리는 비교용으로 `FREE`도 지정한다. 기존 [BetterModel CubeRotationGroups](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/data/blueprint/CubeRotationGroups.java) 이식본을 재사용했다.

[1.21.6](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-6)은 단일 축에서 −45°부터 +45°까지 허용한다. [1.21.9](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-9)는 `on_shelf`를 추가했다. [1.21.11](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11)부터 요소에 X, Y, Z 순서로 회전을 적용할 수 있다. 26.4 공식 클라이언트 JAR에서 `javap -p -c`로 `net.minecraft.world.item.ItemDisplayContext`, `net.minecraft.client.resources.model.cuboid`의 `ItemTransforms`, `ItemTransforms$Deserializer`, `ItemTransform.apply`를 확인했다. `NONE`은 변환을 적용하지 않는다. 왼손은 오른손 설정을 상속할 수 있으며 클라이언트가 Y·Z 회전 부호를 반전하므로 왼손 키에 미리 보정한다.

### 자동 검증

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=$PWD\.gradle\research"
node verification/consumer/verify.mjs
```

라이브러리 32건과 플러그인 1건이 통과했다. 3개 큐브의 모서리 24개를 두 회전 모드에서 오차 1e-8 이내로 대조했다. 변환 가능한 9개 키, 왼손 부호, 선택 순서, 중복, 빈 입력, `NONE`, 텍스처·트림 parent 공유, SHA-256 경로, 난독화, CMD와 리소스 참조를 검사했다. 1.21.4, 26.3, 26.4 공식 JAR의 기존 팩 지문도 일치했다. Java 21 일반·Shadow 소비자가 통과했다. 별도 오프라인 검사에서 1.21.11과 26.2 공식 JAR은 각각 115개와 116개 에셋을 추출했고 각각 리소스 2,887개를 생성했다.

### 실제 클라이언트

[실행 안내](mctest/README.md)에 따라 Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0과 Fabric 26.4에서 `node verification/mctest/control.mjs connect key=f1 rotations`를 실행했다. 1280×720, GUI 배율 2, 정오, 밝기 15로 고정했다. 팩 SHA-1은 `a4dbfe89feb79dee034e4a26c0b296db5a56f3e9`이다. 성공 이벤트 1회, 장면마다 디스플레이 13개를 확인했다.

| 시점 | LEGACY FIXED | LEGACY 3인칭 왼손 | FREE | FIXED와 왼손의 RGB 차이 | FIXED와 FREE의 RGB 차이 |
| --- | --- | --- | --- | ---: | ---: |
| 정면 | [PNG](evidence/contexts/rotation_fixed-front.png) | [PNG](evidence/contexts/rotation_left-front.png) | [PNG](evidence/contexts/rotation_xyz-front.png) | 0픽셀 | 2,146픽셀 |
| 측면 | [PNG](evidence/contexts/rotation_fixed-side.png) | [PNG](evidence/contexts/rotation_left-side.png) | [PNG](evidence/contexts/rotation_xyz-side.png) | 0픽셀 | 420픽셀 |

머리 영역 `520 ≤ x < 760, 115 ≤ y < 280`에서 빨간 장식 마스크(`R > 2G`)는 정면 2,113픽셀, 측면 699픽셀이다. 세 장면 모두 마스크 차이는 0픽셀이다. FREE에서는 면 음영이 다르다. 다른 context와 다른 클라이언트 버전의 실제 렌더링은 이번에 실행하지 않았다. 아래 기록은 이전 검증 결과다.

## 모델 parent 상속

비교 기준은 PlayerModel `625a5f4f2429e9921d6336f2bb3ebbffd2febad6`이다. 장비는 같은 요소와 face 순서, FIXED 회전을 사용하는 서로 다른 텍스처 조합이 두 개 이상일 때만 geometry 전용 parent를 만든다. 트림은 binding별로 face를 걸러내고 `#0`과 `tintindex: 0`을 적용한 결과를 재사용한다. 색상별 CMD 인덱스는 아이템 정의에 남는다. 텍스처는 원래 등록 순서로 이름을 할당한다. 모델 파일 이름과 팩 해시는 변경되므로 팩을 다시 생성해야 한다.

### 용량과 컴파일 비용

[Performance.java](Performance.java)를 JDK 21.0.8에서 `-Xms1g -Xmx1g`로 실행했다. 혼합 입력에는 26.4 공식 JAR, examples, 별도 namespace의 템플릿, RPG 3종의 기본·dusk 재질과 filigree 트림이 포함된다. 두 빌드 모두 기본 경로와 동일한 Gson을 사용했다. 모델당 SHA-256 경로 요청 횟수 중 `elements`가 포함된 횟수를 geometry 직렬화로 집계했다. JSON은 아이템 정의를 포함한 본문 합계다. ZIP은 라이브러리 리소스만 같은 순서와 고정 시간으로 압축했다.

| 혼합 입력 | 기존 | 상속 적용 | 변화 |
| --- | ---: | ---: | ---: |
| geometry 직렬화 | 3,028 | 882 | −70.87% |
| 모델 파일 | 3,028 | 3,112 | +2.77% |
| JSON 바이트 | 5,602,822 | 4,054,058 | −27.64% |
| ZIP 바이트 | 2,288,579 | 1,988,102 | −13.13% |
| 컴파일 시간 | 307.48 ms | 308.51 ms | +0.34% |
| 컴파일 스레드 할당량 | 157,712,664 B | 132,885,280 B | −15.74% |

서버와 클라이언트를 종료하고 각 버전을 별도 JVM에서 세 번 실행했다. JVM마다 `build()`를 5회 예열하고 9회 측정했다. 표는 세 실행의 중앙값을 다시 중앙값으로 집계한 결과다. 혼합 입력의 실행별 중앙값은 기존 305.17, 360.39, 307.48 ms와 최종 336.66, 308.51, 298.46 ms다. 측정 범위가 겹쳐 컴파일 속도가 개선됐다고 판단하기 어렵다. 스킨만 컴파일한 중앙값은 20.64 ms에서 22.95 ms로 11.18% 늘었다.

모델 파일 84개가 추가됐다. 스킨만 따로 측정한 결과는 다음과 같다. 전용 parent 방식은 임시 비교 빌드에서만 사용했다. 최종 방식은 불투명 모델을 그대로 사용하고 반투명 모델만 그 모델을 상속한다. 이진 오버레이에는 상속 파일을 추가하지 않는다.

| 스킨 | geometry 직렬화 | 모델 파일 | JSON 바이트 | ZIP 바이트 |
| --- | ---: | ---: | ---: | ---: |
| 기존 | 1,568 | 1,568 | 1,871,420 | 992,055 |
| 전용 parent | 788 | 2,348 | 1,921,184 | 1,259,271 |
| 불투명 모델 재사용 | 788 | 1,568 | 1,842,404 | 963,956 |

### 상속 회귀 검사

`./gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository '-PclientDir=.gradle/research'`와 `node verification/consumer/verify.mjs`를 실행했다. 라이브러리 31개와 플러그인 1개가 모두 통과했다. Java 21 일반 소비자와 재배치 소비자가 각각 1,608개 리소스를 확인했다. BetterModel 3.8.0의 `Order`를 직접 주입한 별도 검사에서 26.4 바닐라와 examples 출력 2,899개의 경로와 내용이 내장 난독화 결과와 일치했다. 세 할당기에서 미리 예약한 이름을 모두 건너뛰었다.

Javadoc과 IntelliJ 모듈 검사에서 오류는 없었다. 기존 Paper 실험 API 경고 6개와 소비자 Shadow의 JOML 메타데이터 중복 경고가 남았다. IDEA 콘텐츠 루트 밖의 성능 측정 코드와 독립 MCTest 빌드는 직접 실행해 확인했다.

1.21.4, 26.3, 26.4 공식 JAR에 대해 상속된 요소와 FIXED 회전을 자식의 텍스처와 결합했다. 기존 모델의 SHA-256 경로를 복원하고 아이템 참조를 갱신한 전체 팩이 기존 지문과 일치했다. 기존 지문은 변경하지 않았다. 검사기는 parent가 다시 parent를 참조하는 경우를 모두 거부한다. 자체 참조와 그보다 긴 순환도 실패한다. 누락된 모델·텍스처, 미사용 또는 단일 사용 geometry 전용 parent, 잘못된 face binding도 검사한다.

### MCTest 렌더링

Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0을 사용했다. [실행 절차](mctest/README.md)에 따라 `PLAYERMODEL_OBFUSCATE=true`와 `PLAYERMODEL_CLIENT`를 지정했다. 같은 전시 플러그인에서 라이브러리만 교체해 각 버전의 전후를 비교했다. 기본 명령은 `./gradlew.bat :test-plugin:runServer --no-configuration-cache`, `./gradlew.bat -p verification/mctest runClient`, `node verification/mctest/control.mjs connect key=f1 paths`다. 모든 팩에서 `SUCCESSFULLY_LOADED`를 확인했다.

| Fabric 클라이언트 | MCTest | 기존 ZIP | 최종 ZIP | 전후 비교 |
| --- | --- | ---: | ---: | --- |
| 26.3 | 26.3.0.4 | 3,210,235 B | 2,745,136 B | [커스텀 트림 전](evidence/parents/aegis_trim-before263.png) · [후](evidence/parents/aegis_trim-parent263.png) |
| 26.4 | 26.4.0.1 | 3,210,236 B | 2,745,137 B | [바닐라 트림 전](evidence/parents/sentry-before264.png) · [후](evidence/parents/sentry-final264.png) |

전시 ZIP은 BetterModel 리소스와 1.21.4 형식의 회전 예제를 포함한다. 두 버전 모두 `assets/playermodel/`의 JSON은 4,384,152 B에서 2,682,462 B로 줄었다. PNG 경로별 CRC가 모두 일치했다. 1280×720, GUI 배율 2의 원본 PNG 40장을 비교했다. 하늘이 움직이는 상단 112행을 제외했다. 두 클라이언트 모두 classic, slim, aegis_dusk, rotation_fixed, reference, sentry, overlays, aegis_trim, dye에서 차이가 0픽셀이었다. trim에서는 오른쪽 흉갑 글린트 영역만 달랐다. 26.3은 30,690픽셀, 26.4는 30,993픽셀이었다.

- 26.3 SHA-1은 기존 `5b06d2cc3c2b0456231e5e9edc5ff3e94ce42a7d`, 최종 `92c3fca92cd5f790b174069d285b7f5b20e075cc`다.
- 26.4 SHA-1은 기존 `c5fbe35a924d73f4f2e1e65375fa81d74dd7cb8d`, 최종 `52797033dcaaf67ab0720cbe6667a4ccc00f0e9f`다.
- 1.21.4 클라이언트는 **미실행**이다. [MCTest 공식 저장소](https://maven.coolerpromc.com/releases/com/coolerpromc/mctest/)에 해당 버전이 없고 Fabric 1.21.4 Maven 메타데이터 요청은 HTTP 404를 반환했다. 공식 JAR 회귀 검사와 최신 클라이언트의 FIXED 예제 렌더링만 확인했다.
- 모델·텍스처 누락 또는 parent 순환 오류는 없었다. 오프라인 Realms 인증 실패와 26.3의 LWJGL 버전 경고는 전시 접속과 촬영을 막지 않았다.

## 순차 경로 난독화

PlayerModel `0669ec94aa174573623cdc89ad63b7651191885d`를 기준으로 [BetterModel v3의 PackObfuscator.Order](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/pack/PackObfuscator.java)를 대조했다. 기본값은 비활성화다. 활성화하면 빌드마다 텍스처, 모델, 아이템이 각각 `a`부터 시작한다. 원본의 문자 순서와 낮은 자리 우선 표기를 유지했다. 0부터 세면 35, 36, 1295, 1296번은 각각 `9`, `ab`, `99`, `aab`다.

### 용량

동일한 입력과 기본 namespace 생략 설정을 사용했다. 단위는 바이트다. JSON은 `.json` 본문 합계, 전체는 압축 전 모든 파일 본문 합계다. ZIP은 JDK 25의 기본 `ZipOutputStream`으로 각 항목의 시간을 0으로 고정했다. 26.4 단독 수치는 전시 ZIP의 `assets/playermodel/`만 원래 순서대로 다시 압축해 측정했다. 같은 방식으로 전체를 다시 압축한 결과는 실제 전송 ZIP과 바이트 단위로 일치했다.

| 범위 | 항목 | 기본 | 난독화 | 감소율 |
| --- | --- | ---: | ---: | ---: |
| PlayerModel 26.4 | 파일 수 | 3,273 | 3,273 | 0% |
| | JSON | 5,601,571 | 4,384,152 | 21.73% |
| | 전체 | 5,729,703 | 4,512,284 | 21.25% |
| | ZIP | 2,342,845 | 1,523,915 | 34.95% |
| 병합 전시 팩 | 파일 수 | 7,560 | 7,560 | 0% |
| | JSON | 10,029,363 | 8,313,789 | 17.11% |
| | 전체 | 10,229,558 | 8,513,984 | 16.77% |
| | ZIP | 4,489,421 | 3,210,236 | 28.49% |

병합 팩은 위 26.4 출력, 1.21.4 형식의 `baseline` 1,590개, BetterModel 2,696개와 `pack.mcmeta`를 포함한다. 앞의 두 namespace만 난독화했다. ZIP 중복 경로는 없었다. 텍스처 참조를 PNG의 SHA-256으로 치환하고 모델 참조를 해당 모델의 정규화된 SHA-256으로 치환했다. 두 출력에서 종류별 본문 해시와 중복 횟수가 모두 일치했다. 26.4 텍스처 220개와 모델 3,021개에는 각각 중복이 없었다. 아이템 32개는 선택 경로별로 유지했다.

### 계약 검증

- `./gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository '-PclientDir=.gradle/research'`와 `node verification/consumer/verify.mjs`를 실행했다. 라이브러리 31개, 플러그인 1개, Java 21 일반 및 재배치 소비자가 통과했다. Javadoc 경고는 없었다. IntelliJ에서 변경한 Java 파일의 오류는 없었다. 전시 플러그인의 기존 Paper 실험 API 경고 6개가 남았다.
- 1.21.4, 26.3, 26.4 공식 JAR의 기존 팩 지문, 내부 참조, 런타임 아이템 경로와 CMD를 확인했다. 별도 테스트로 입력 순서, Builder 재사용, 경계값, namespace 생략, 외부 이름 충돌을 검사했다.
- 별도 로컬 Java 검사에서 BetterModel 3.8.0 Paper JAR의 `Order`를 리플렉션으로 생성해 `naming(textures::obfuscate, models::obfuscate, items::obfuscate)`에 주입했다. 26.4 바닐라와 examples 입력에서 내장 방식과 2,887개 경로 및 바이트가 일치했다. 각 할당기에서 `a`를 먼저 예약하자 세 종류 모두 해당 경로를 건너뛰었다. 실제 전시는 서로 다른 namespace를 사용했다. BetterModel 엔진 자체는 수정하지 않았다.

### 실제 클라이언트

[전시 실행 절차](mctest/README.md)를 따라 Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0, Fabric 26.4 및 MCTest 26.4.0.1에서 검증했다. 화면은 1280×720, GUI 배율은 2다. PowerShell에서 `$env:PLAYERMODEL_OBFUSCATE='false'`와 `'true'`로 각각 `./gradlew.bat :test-plugin:runServer --no-configuration-cache`를 실행한다. `./gradlew.bat -p verification/mctest runClient`로 클라이언트를 시작한다. HUD가 보이면 `node verification/mctest/control.mjs connect key=f1 paths`를 사용하고, 숨겨져 있으면 `node verification/mctest/control.mjs paths`를 사용한다. 다음 실행 전에 PNG와 `http://127.0.0.1:25585/gallery.zip`을 별도로 보관한다.

기본 팩 SHA-1은 변경 전후 모두 `bc0f5d3ff16a4358a14f1e159ae6deade8cb8834`이고 난독화 팩은 `c5fbe35a924d73f4f2e1e65375fa81d74dd7cb8d`다. 두 팩 모두 `SUCCESSFULLY_LOADED`를 확인했다. 모델·텍스처 로드 오류는 없었다. 1.21.4와 26.3 클라이언트는 실행하지 않았다.

움직이는 하늘이 있는 상단 112행을 제외했다. classic, slim, rotation_fixed, reference, [sentry 기본](evidence/paths/sentry-off.png)과 [난독화](evidence/paths/sentry-on.png)는 각각 차이가 0픽셀이었다. [trim 기본](evidence/paths/trim-off.png)과 [난독화](evidence/paths/trim-on.png)는 오른쪽 글린트 장비 영역에서 31,088픽셀이 달랐다. [aegis_dusk 기본](evidence/paths/aegis_dusk-off.png)과 [난독화](evidence/paths/aegis_dusk-on.png)는 (608, 161), (539, 314), (647, 567)에서 색이 달랐다. 난독화 상태에서 두 번 더 촬영해도 같은 결과였다. 이 3픽셀의 원인은 확인하지 못했다.

## DI와 바닐라 에셋 API 검증

기준 커밋은 PlayerModel `1f1545831d8d781ed786c6f774e5033337377ea6`과 BetterModel `19048a6af748c8cb8b682e72dbd1fef8604d38b7`이다. BetterModel은 읽기 전용으로 확인했다.

- [ArmorManager.reload](https://github.com/toxicity188/BetterModel/blob/19048a6af748c8cb8b682e72dbd1fef8604d38b7/core/src/main/kotlin/kr/toxicity/model/manager/ArmorManager.kt)는 다운로드, 기본 파일 복사, 재질 등록과 팩 등록을 수행한다. PlayerModel에서는 정확한 버전의 `VanillaAssets.download`와 `vanillaAssets(source)`로 컴파일한다. 원본 파일이 필요한 소비자만 `source.extract()`를 사용한다.
- [SkinManagerImpl](https://github.com/toxicity188/BetterModel/blob/19048a6af748c8cb8b682e72dbd1fef8604d38b7/core/src/main/kotlin/kr/toxicity/model/manager/SkinManagerImpl.kt)의 `parseAsJson`과 `asItem`은 장비 모델과 스킨 CMD를 합친다. PlayerModel의 기존 출력은 각각 별도 디스플레이다. 실제 채택 시 BetterModel에서 두 출력을 바인딩하고 네 CMD 목록을 모두 교체해야 한다.
- Bukkit의 `core/bukkit-core/.../manager/PlayerManagerImpl.kt`와 Fabric의 `platform/fabric/.../manager/PlayerManagerImpl.kt`는 등록 시 `SkinManagerImpl.complete`, 퇴장·종료 시 `removeCache`를 호출한다. 프로필·스킨 다운로드, UUID 캐시, 이벤트와 플레이어 수명 관리는 그대로 BetterModel의 책임이다. 이번 작업에서 BetterModel을 수정하거나 배포하지 않았다.

### 실행 결과

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository '-PclientDir=.gradle/research'
node verification/consumer/verify.mjs --download
java -jar build/consumer/build/libs/consumer-all.jar examples build/consumer/cache
.\gradlew.bat test check build :library:javadoc :test-plugin:build '-PclientDir=.gradle/research'
```

- 라이브러리 29개와 플러그인 1개가 통과했다. 제외한 테스트는 없다. Javadoc 경고는 0건이다. 1.21.4, 26.3, 26.4 원본 JAR에서 정의, 날개, 트림과 팔레트를 확인했다. 기존 접두사 설정은 이전 팩 SHA-256을 재현했다. 기본 설정의 모든 경로와 PNG가 같았고 JSON 차이는 `minecraft:`뿐이었다. 별도 테스트에서 CMD 0·1·2와 선택값, 필드 이름 정책, 숫자 검증, 손상 캐시, 버전 불일치와 오프라인 추출 실패를 확인했다.
- Java 21 일반 소비자와 재배치 JAR에서 예제 리소스 1,608개, 공식 26.4 리소스 2,875개를 확인했다. 로컬 POM은 Gson을 compile, JOML을 runtime으로 노출한다. 일반 라이브러리 JAR에 종속 클래스는 없다. 테스트 플러그인은 Gson을 내부 패키지로 옮겼다. Shadow가 JOML Kotlin 메타데이터 중복 처리 경고를 냈지만 두 실행 모두 통과했다.
- IntelliJ IDEA로 변경한 모듈 파일 17개를 검사했다. 오류와 일반 경고는 없었다. `PackResource`를 record로 바꾸라는 약한 제안 1건은 기존 생성·동등성 계약을 유지하려고 적용하지 않았다. 별도 소비자 소스는 IDE 콘텐츠 루트 밖이라 Gradle과 독립 JAR로 검증했다.

### 실제 클라이언트

[기존 실행 절차](mctest/README.md)대로 `:test-plugin:runServer --no-configuration-cache`, `-p verification/mctest runClient`, `node verification/mctest/control.mjs connect key=f1 capture`를 실행했다. Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0, Fabric 26.4, MCTest 26.4.0.1, 1280×720, GUI 배율 2에서 팩 SHA-1 `bc0f5d3ff16a4358a14f1e159ae6deade8cb8834`를 한 번 로드했다. 52개 정적 장면과 12개 동작에서 PNG 198장을 얻었다. 각 동작에서 12개 부위가 움직였고 스킨과 장비의 최대 위치 차이는 0이었다.

[가죽 염색](evidence/api/dye-front.png), [트림](evidence/api/trim-front.png), [단일 장비 선택](evidence/api/sentry-front.png)을 포함한 대표 장면을 육안으로 확인했다. 기존 RPG 증거 중 같은 이름의 정적 이미지 17개에서 상단 140픽셀을 제외하고 비교했다. 15개는 픽셀이 일치했고, 두 이미지는 글린트와 관절 각도 장면에서 차이가 있었다. 이전 루트 증거의 스킨과 현재 전시의 기본 스킨은 다르다. 모든 장면의 픽셀 일치를 주장할 수 없다. 클라이언트 모델·텍스처 로드 오류는 없었다. 오프라인 계정의 Realms 인증 오류는 로컬 접속에 영향을 주지 않았다. 1.21.4와 26.3 클라이언트는 이번에 실행하지 않았다.

디렉터리 규격은 [설계 초안](external-assets.md)에만 기록했다. 편집 디렉터리 로더와 자동 이전 기능은 추가하지 않았다.

## 모델 재사용과 CMD 비용

기준은 PlayerModel `901378f81e440163bb9c495dee74fabce50d5e25`다. 공개 API와 바닐라·커스텀 공통 컴파일 경로를 유지했다. 아래 수치는 로컬 JDK 21.0.8에서 얻은 중앙값이다. 서버 틱, 네트워크, 클라이언트 FPS는 측정 범위에서 제외했다.

### 원본 대조

- [DynamicUV UVMappedFace](https://github.com/toxicity188/DynamicUV/blob/f79e56d52a0b48875f55708d4d37a1921b8938ce/library/src/main/java/kr/toxicity/library/dynamicuv/UVMappedFace.java)는 텍스처 순번과 면 방향, 위치, 픽셀 벡터를 MD5로 해싱해 36진수 이름을 만든다. `UVModel.BuildContext`가 모은 `UVByteBuilder`는 경로로 비교한다. 기존 PlayerModel은 매번 JSON을 만들고 UTF-8 직렬화와 SHA-256 계산을 마친 뒤 중복을 걸렀다. 이제 `SkinCompiler`는 면 방향과 양 끝 좌표로 픽셀을 비교한다. 기본 레이어는 순서가 있는 픽셀 목록, 외부 레이어는 픽셀별 불투명·반투명 모델 ID를 빌드 중 공유한다. `PackBuilder`의 SHA-256 경로 규칙은 유지한다.
- [UVElement](https://github.com/toxicity188/DynamicUV/blob/f79e56d52a0b48875f55708d4d37a1921b8938ce/library/src/main/java/kr/toxicity/library/dynamicuv/UVElement.java)의 `shiftColor(-1)`처럼 한 픽셀의 두 분기는 같은 색 인덱스를 쓴다. 기본 RGB 뒤에 외부 RGB가 이어진다. float와 flag는 각각 0부터 시작한다. `range_dispatch`는 알파 0–63을 숨기고 64–191에 반투명, 192–255에 불투명 모델을 쓴다. `condition`은 알파가 0보다 크면 표시한다. DynamicUV의 누락 색 기본값 0과 PlayerModel의 흰색 기본값은 다르다. 정상 CMD는 모든 색을 채우며 기존 기본값도 보존했다.
- [ArmorModel ArmorDataResult](https://github.com/toxicity188/ArmorModel/blob/cce06ff398a7d9e05f0f122d082050f148009d6e/library/src/main/java/kr/toxicity/library/armormodel/ArmorDataResult.java)는 염색 뒤에 팔레트 8색을 넣는다. PlayerModel도 색 0과 1–8을 사용한다. 추가 레이어 염색은 9부터다. `ArmorImageProcessor`의 회색 8구간과 달리 명시적 원본 팔레트가 있으면 원본 샘플로 매칭하며 반투명 마스크도 보존한다. 문자열 0·1·2는 장비·패턴·변형이다. 변형을 선택하면 해당 키를, 선택하지 않으면 장비 키를 트림 재질과 비교한다. 네임스페이스까지 같을 때만 `_darker`를 우선하고 없으면 기본 팔레트를 쓴다.
- `Texture`와 `TrimTexture`의 기존 배열은 같은 인스턴스를 공유한 경우에만 같았다. 바닐라 마스크 재사용에는 유효했지만 따로 읽은 같은 PNG는 캐시에서 빗나갔다. 새 키는 해시를 보관하고 실제 바이트까지 비교한다. 같은 커스텀 마스크의 분리 결과를 재사용하며 바인딩별 덮을 면도 패턴마다 복제하지 않는다. 모델은 FIXED 회전, 면별 UV·틴트, 참조한 PNG를 포함해 비교하고 아이템의 CMD 틴트는 참조마다 설정한다.
- 예제 기사와 템플릿을 함께 넣으면 쓰이지 않는 번호 20개가 사라지고 모델이 1,584개에서 1,576개로 줄었다. 두 모델의 입자용 텍스처는 처음 사용한 번호로 바뀌었다. 입자와 미사용 번호를 제외하고 모델 경로를 실제 내용 해시로 치환한 아이템 트리의 SHA-256은 양쪽 모두 `659012fa41d7d726d12f03e6d1a2a37c2ba8274ac73ad4cce1440cf43c9b200e`였다. 이전 커스텀 팩은 다시 빌드해야 한다.

### 전후 측정

[Performance.java](Performance.java)를 두 JAR에 동일하게 실행했다. 혼합 입력은 26.4 공식 클라이언트 JAR, 기사 예제와 템플릿, RPG 3종과 슬롯별 dusk·filigree다. 스킨 단독은 기본 3단계 알파를 사용한다. 출력은 라이브러리 리소스만 집계하며 ZIP은 고정 시각과 JDK 기본 압축을 사용한다. 모델 쓰기는 최종 모델 경로별 `naming` 호출 수의 합으로, 직렬화와 SHA-256 계산을 통과한 횟수다.

| 입력 | 모델 JSON | 모델 쓰기 | PNG | 원본 합계 B | ZIP B |
| --- | ---: | ---: | ---: | ---: | ---: |
| 스킨 변경 전 | 1,568 | 4,048 | 2 | 2,033,191 | 992,197 |
| 스킨 변경 후 | 1,568 | 1,568 | 2 | 2,033,191 | 992,197 |
| 혼합 변경 전 | 3,036 | 5,524 | 221 | 6,088,087 | 2,295,949 |
| 혼합 변경 후 | 3,028 | 3,028 | 220 | 6,079,934 | 2,290,122 |

| 호출 | 시간 전 | 시간 후 | 할당 전 B | 할당 후 B |
| --- | ---: | ---: | ---: | ---: |
| 스킨 팩 빌드 | 28.30 ms | 23.08 ms | 76,922,744 | 32,982,496 |
| 혼합 팩 빌드 | 600.02 ms | 366.41 ms | 245,970,008 | 155,040,488 |
| Classic 12부위 | 30.66 µs | 25.52 µs | 153,688 | 110,168 |
| Slim 이진 알파 12부위 | 28.06 µs | 23.43 µs | 146,904 | 106,776 |
| 기본 금 흉갑 | 12 ns | 10 ns | 24 | 0 |
| 금 흉갑과 금 트림 | 431 ns | 229 ns | 2,048 | 1,240 |
| Aegis 흉갑 변형·염색·트림 | 390 ns | 193 ns | 2,056 | 1,144 |

이전·이후 JVM을 번갈아 3회씩 실행했다. JVM마다 5회 예열하고 9회 중앙값을 구한 뒤 다시 세 중앙값의 중앙값을 냈다. 회당 빌드 1회, 스킨 1,000회, 기본 장비 100,000회, 나머지 장비 50,000회다. 빌드에는 JAR 읽기가 포함된다. 런타임은 준비된 입력으로 결과 전체를 생성하고 volatile 필드에 저장한다. 할당은 `ThreadMXBean`으로 측정한 호출 스레드의 값이다. 특히 수 ns 차이는 환경에 민감하다.

고정 크기 배열과 `List.of`로 스킨 목록의 확장과 중간 복사를 줄였다. 장비는 슬롯별 맵과 미리 만든 장비 문자열을 사용한다. 변경 전후 모두 동일 알파에서 RGB 127과 128을 비교한 추가 측정의 차이는 52,224 B였다. Classic의 3,264개 색상당 16 B가 남는다. 공개 `List<Integer>`와 불변 스냅샷 계약을 유지했다. float는 기존 세 값을 재사용한다.

저장소 루트에서 `CP`에 측정할 라이브러리 JAR, Gson 2.15.0, JOML 1.10.9, JetBrains annotations 26.1.0을 지정한다. 공식 클라이언트 JAR은 `.gradle/research/26.4.jar`에 둔다.

```powershell
javac -cp "$env:CP" -d .gradle/perf verification/Performance.java
java -Xms1g -Xmx1g -cp ".gradle/perf;$env:CP" Performance
```

### 회귀 검증

테스트 25개가 모두 통과했다. 1.21.4, 26.3, 26.4 공식 JAR의 바닐라 팩 지문과 두 알파 모드의 Classic·Slim CMD 지문을 유지했다. 별도 Java 21 소비자와 패키지를 재배치한 소비자는 각각 예제 리소스 1,608개를 읽었다. 라이브러리 POM의 런타임 의존성은 Gson과 JOML뿐이다. Javadoc 재검증에서 경고가 없었다. IntelliJ는 테스트 플러그인의 기존 Paper 실험적 CMD API 사용을 경고했다.

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --offline --console=plain --no-configuration-cache
node verification/consumer/verify.mjs
.\gradlew.bat :test-plugin:runServer --offline --no-configuration-cache --console=plain
.\gradlew.bat -p verification/mctest runClient --offline --console=plain
node verification/mctest/control.mjs status connect key=f1 capture
```

서버와 클라이언트는 [별도 터미널에서 실행](mctest/README.md)했다. Paper 26.3-277, BetterModel 3.8.0, ViaVersion 5.13.0, Fabric 26.4, MCTest 26.4.0.1에서 정적 52장면과 동작 12장면을 검증했다. 1280×720, GUI 배율 2에서 PNG 198장을 촬영했다. 합친 팩 SHA-1은 `f0bfd4346feedf11fe6270aaa7a16761787430b9`이며 성공 로드는 1회였다. 모델·텍스처 로드 오류는 없었다. 오프라인 계정의 Realms 인증 오류는 로컬 전시에 영향을 주지 않았다. 1.21.4와 26.3 클라이언트 화면은 이번에 검증하지 않았다.

- **스킨·장비·선택** — 기존 실행과 공통인 정적 PNG 88장을 비교했다. 움직이는 하늘을 줄이기 위해 위쪽 148행을 제외하면 69장이 픽셀 단위로 일치했다. 차이가 난 19장 중 11장은 광택이 있는 영역, 사선 시점 6장은 하늘이 남은 148–165행에서 차이가 났다. 바닐라 비교 2장의 차이는 네이티브 마네킹 쪽의 정면 19픽셀과 후면 23픽셀이었다.
- **커스텀 금 트림** — 같은 PNG와 무늬로 [다른 재질에 금 트림](evidence/rpg/aegis_gold-front.png)과 [금 재질에 금 트림](evidence/rpg/aegis_darker-front.png)을 비교했다. 위쪽 148행을 제외한 영역에서 RGB가 달라진 10,705픽셀 모두 두 번째 장면에서 RGB 합이 작았다.
- **관절** — 12개 동작 모두 90틱 동안 12개 뼈가 움직였고 스킨과 장비 위치의 최대 차이는 0이었다. BetterModel은 테스트 플러그인에서 동작을 제공한다. 라이브러리 자체는 서버나 BetterModel에 의존하지 않는다.

## 이전 RPG 아머와 BetterModel 동작 검증

![Minecraft에서 왼쪽부터 중갑 기사, 레인저, 배틀메이지](evidence/rpg/rpg-front.png)

최종 MCTest 실행에서 **정적 50장면과 동작 12장면**을 촬영했다. PNG 196장 중 108장은 실제 애니메이션 재생 중에 찍었다. [대표 증거](evidence/rpg)에는 클라이언트 원본 27장과 Blockbench 프리뷰 3장을 남겼다. [후면](evidence/rpg/rpg-back.png)에서는 카메라 방향 때문에 전시 순서가 반대다.

### 제작과 원본 대조

| 장비와 편집 파일 | 레퍼런스 | Blockbench | Minecraft | 확인한 특징 |
| --- | --- | --- | --- | --- |
| [중갑 기사](../test-plugin/src/main/resources/assets/rpg/equipment/aegis.bbmodel) · 106개 큐브 | [1](../reference-armor-image/1.png) | [장비만](evidence/rpg/aegis-blockbench.png) | [근접](evidence/rpg/aegis-close.png) | 투구의 세로 격자, 푸른 갈기와 앞치마, 세 겹 견갑과 흉갑 |
| [레인저](../test-plugin/src/main/resources/assets/rpg/equipment/ranger.bbmodel) · 101개 큐브 | [2](../reference-armor-image/2.png) | [장비만](evidence/rpg/ranger-blockbench.png) | [Slim](evidence/rpg/ranger_slim-front.png) · [측면](evidence/rpg/ranger-side.png) | 녹색 후드, 한쪽 가죽 견갑, 대각선 끈, 버클과 주머니 |
| [배틀메이지](../test-plugin/src/main/resources/assets/rpg/equipment/arcanist.bbmodel) · 98개 큐브 | [3](../reference-armor-image/3.png) | [장비만](evidence/rpg/arcanist-blockbench.png) | [근접](evidence/rpg/arcanist-close.png) | 보라색 겹로브, 금색 단, 앞뒤 룬, 이마와 허리 보석 |

Blockbench Desktop 5.2.4와 MCP 1.10.1을 사용했다. MCP에 노출된 도구 중 일괄 편집과 파일 내보내기를 지원하는 `risky_eval`에서 Blockbench의 그룹, 큐브, 텍스처, Undo, 프리뷰와 프로젝트 코덱을 사용했다. Generic Model 5.0으로 저장했다. 세 파일 모두 몸과 피부를 제외했다. 실제 플레이어의 머리 폭과 12관절 피벗을 유지해 원화보다 머리가 크고 다리 간격이 좁다.

각 파일에 256×256 PNG 두 장을 내장했다. 면의 가로와 세로에 모델 단위당 약 3픽셀을 배정하고, 얇은 면에는 최소 1픽셀을 배정했다. 예를 들어 기사 투구 앞면 8.92×8.44는 27×25픽셀이다. 금속 반사, 가죽 박음질과 룬은 픽셀로 그렸다. 실루엣을 바꾸는 장식은 별도 큐브다. [같은 폴더](../test-plugin/src/main/resources/assets/rpg/equipment)의 `*_dusk.png`와 `*_trim.png`는 각각 0번 바인딩의 교체 텍스처와 8단계 투명 마스크다. 1번 바인딩은 고정 장식이다.

Blockbench Minecraft Skin 프로젝트의 Java Wide와 Slim 기본값은 색상별 UV 템플릿이었다. [스킨 비교](evidence/rpg/skins-front.png)의 왼쪽 두 모델과 `classic`, `slim`에서 해당 원본을 쓴다. 착용 장면은 로컬 26.4 클라이언트의 Steve와 Alex를 쓴다. [외부 레이어 비교](evidence/rpg/overlays-front.png)는 같은 Steve 스킨을 사용한다. 기존 인공 스킨과 예제 기사 전시를 제거했다. 라이브러리의 회귀 테스트와 아래 과거 실행 기록은 유지했다.

### 가슴 태그와 애니메이션

[BetterModel 3.8.0 원본](https://github.com/toxicity188/BetterModel/blob/af59125f8f9f49b734562deda1418b6adc7b9212/core/src/main/resources/steve.bbmodel)의 Git blob과 서버의 `players/steve.bbmodel`이 모두 `3dc22ee5bd3f99a5b7f72f8e1946c5d7dfc4edad`였다. [검증용 리그](../test-plugin/src/main/resources/gallery_rig.bbmodel)는 같은 계층과 피벗에 Blockbench Wide 템플릿과 6초짜리 동작 3개를 넣은 편집용 사본이다. 1.25초부터 2.75초까지 주요 자세를 유지한다. 원본 `roll`은 0.16배속으로 재생한다.

[전시 플러그인](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/GalleryPlugin.java)은 `PlayerModel.builder()`, `equipment`, `texture`, `trimTexture`로 한 번 컴파일한다. [연동 코드](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/Reference.java)는 BetterModel의 실제 `steve` 계층을 복사하고 `BoneTag.REGISTRY`로 대응 태그와 피벗을 검사한다. `phip_hip` 아래 `pw_waist`, 그 아래 `pc_chest`가 있다. 가슴의 피벗은 (0, 18.75, 0)이다. 머리와 두 팔은 가슴을 따라간다. 장비 파일의 슬롯 그룹은 애니메이션 계층을 대신하지 않는다.

각 피벗의 자식으로 스킨과 장비를 하나씩 추가했다. `ModelImporter.BBMODEL`로 읽은 동작을 한 `DummyTracker`에서 재생한다. 최초 구현은 스킨을 부모에, 장비를 자식에 놓았다. 로컬 회전 적용 방식이 달라 `worldPosition` 비교에서 최대 1.2201983블록 차이가 나왔다. 이 값은 화면에서 관측한 이탈 거리가 아니다. 두 레이어를 같은 깊이로 옮긴 뒤 90틱 동안 각 피벗의 회전 변화와 두 레이어의 원점 및 X·Y 방향 0.25블록 지점을 대조했다.

| 장비 | 상체 비틀기 | 팔 올리기 | 무릎 굽히기 | 원본 구르기 |
| --- | --- | --- | --- | --- |
| 중갑 기사 | [통과](evidence/rpg/aegis_twist-1.png) | [통과](evidence/rpg/aegis_salute-2.png) | [통과](evidence/rpg/aegis_stride-2.png) | [통과](evidence/rpg/aegis_roll-3.png) |
| 레인저 | [통과](evidence/rpg/ranger_twist-1.png) | [통과](evidence/rpg/ranger_salute-2.png) | [통과](evidence/rpg/ranger_stride-2.png) | [통과](evidence/rpg/ranger_roll-3.png) |
| 배틀메이지 | [통과](evidence/rpg/arcanist_twist-1.png) | [통과](evidence/rpg/arcanist_salute-2.png) | [통과](evidence/rpg/arcanist_stride-2.png) | [통과](evidence/rpg/arcanist_roll-3.png) |

12장면 각각에서 12개 피벗의 회전이 바뀌었다. 서버에서 측정한 레이어 간 최대 차이는 모두 0.0블록이었다. 허용 기준은 0.0001블록 미만이다. 동작마다 클라이언트에서 9장을 촬영해 실제 장비가 몸을 따라가는지도 확인했다.

### 발견한 문제와 재검증

* **모델 저작** — 기사 목도리 중앙과 턱 아래 틈을 줄이고 [팔을 굽힐 때](evidence/rpg/aegis_joint-angle.png) 노출되던 장갑 안쪽을 넓혔다. 부츠 부모를 먼저 만들어 좌우 정강이가 `boots` 아래에 들어가게 했다.
* **본 배정** — 세 파일 모두 `pc_chest`가 있었다. 레인저 가죽끈과 메이지 등판이 허리에만 붙어 있어 가슴과 허리 경계에서 분리했다. 다리를 올리자 안쪽 바지가 보이고 중앙 천이 허벅지를 가로질렀다. 다리 안쪽을 덮고, 기사의 앞치마와 메이지 로브를 골반과 양쪽 허벅지로 나눴다. 같은 `stride` 구도에서 세 장비의 바지 노출이 사라졌다.
* **슬롯과 재질** — [독립 착용](evidence/rpg/ranger_slots-front.png)은 HEAD 1개, CHEST 6개, LEGS 3개, FEET 2개 관절로 구성된다. [교체](evidence/rpg/aegis_dusk-front.png), [염색](evidence/rpg/ranger_dye-front.png), [다이아몬드 트림](evidence/rpg/arcanist_trim-front.png), [가슴 슬롯 glint](evidence/rpg/aegis_glint-front.png)를 따로 확인했다. 기본 장비, 교체, 기본 복원 순서로 렌더링했다. 정면 PNG에서 (480, 140)부터 320×470픽셀을 비교했다. 복원 후 원래 장면과 다른 픽셀은 세 장비 모두 0개였다. 등록하지 않은 키를 요청하는 경우는 API 오류로 유지한다.
* **한계** — 정면·후면·측면·근접·사선과 고정 90도 자세에서 지속적인 표면 깜빡임이나 분리된 본은 관찰되지 않았다. 깊게 구르면 단단한 견갑과 옷자락이 몸통과 겹칠 수 있다. 측정값은 본의 일치를 나타내며 모든 프레임의 표면 충돌을 보장하지 않는다. 천 시뮬레이션은 없다. 실제 연동은 테스트 플러그인에만 있다. BetterModel 원본과 PlayerModel 컴파일러는 변경하지 않았다.

### 재현과 실행 결과

Paper 26.3 빌드 277, ViaVersion 5.13.0, BetterModel 3.8.0, Fabric 26.4, MCTest 26.4.0.1을 사용했다. 해상도 1280×720, GUI 배율 2, 시간 6000, 맑은 날씨로 고정했다. 팩 SHA-1은 `872f017ed0488c6fa5341d9552e6d099572bc1fd`였다. 성공한 팩 로드는 1회였다. 서버 오류와 리소스 참조 오류는 없었다. 오프라인 개발 클라이언트의 Realms 인증 경고는 로컬 접속에 영향을 주지 않았다.

아래 명령을 사용했다. 서버와 클라이언트는 별도 터미널에서 실행한다. [MCTest 안내](mctest/README.md)에 초기 설정과 카메라 명령이 있다. 전체 실행 대신 `motion`으로 동작만, `rpg-capture`로 RPG 장면만 검사할 수 있다. 게임에서 `/playermodeltest pose ranger_twist`를 입력하면 다음 명령까지 반복 재생한다.

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --rerun-tasks --offline --no-configuration-cache
node verification/consumer/verify.mjs
.\gradlew.bat :test-plugin:runServer --no-configuration-cache --offline
.\gradlew.bat -p verification/mctest runClient --offline --no-configuration-cache
node verification/mctest/control.mjs connect key=f1 capture
```

최종 촬영은 HUD가 이미 숨겨져 있어 `key=f1`을 생략했다. 빌드와 Javadoc, 라이브러리 23개 및 [플러그인 1개](../test-plugin/src/test/java/io/github/toxicity188/playermodel/demo/GalleryArmorTest.java) 테스트가 통과했다. Java 21 일반·재배치 소비자에서 각각 1,608개 리소스를 확인했다. 1.21.4와 26.3은 로컬 JAR로 자동 검사했다. 해당 버전의 실제 클라이언트는 이번에 실행하지 않았다.

## 이전 검증 기록 — 아머 컴파일러 통합

기존 경로에서 `Vanilla.armor`와 `Blockbench`는 각각 모델과 틴트를 생성했다. 현재 `VanillaEquipmentCompiler`와 `BlockbenchCompiler`는 `EquipmentCompiler.define`에 슬롯별 `EquipmentGeometry`와 `EquipmentTexture` 레이어를 등록한다. `TrimTexture`는 각 텍스처 번호에 대응하는 알파 마스크를 담는다. 외부 등록까지 마친 뒤 `EquipmentDefinition`이 관절과 날개에 같은 방식으로 모델, 선택기, CMD 인덱스를 할당한다. 런타임 `EquipmentRegistry.lookup`은 팩을 수정하지 않는다. 기존 ArmorModel `cce06ff398a7d9e05f0f122d082050f148009d6e`의 음영 분리와 아래에 기록한 회전·스킨 기준을 유지했다.

### API와 호환성

* [등록 예제](../docs/equipment.md#equipment-textures-and-trims)처럼 `PlayerModel.Builder.texture`, `trimTexture`, `trimPalette`를 호출한다. 팔레트는 전체 빌드에서 공유한다. 등록한 재질, 트림, 팔레트 조합은 팩 교체 없이 선택할 수 있다. 새 이미지를 추가하면 팩을 다시 빌드한다.
* BBModel 텍스처 이름 `trim.0.border.png`는 해당 에셋 네임스페이스의 선택적 `border` 마스크다. 모델에서 0번을 사용하는 슬롯에 적용한다. 면에는 기본 이미지를 지정한다. 외부 등록은 슬롯별로 할 수 있다. UV 종횡비를 검사하며 그림 자체의 배치는 작성자가 맞춘다.
* `EquipmentData.Builder.texture`가 없으면 기존 CMD를 유지한다. 재질을 지정하면 문자열 2번에 키를 넣고 트림이 없으면 1번에 빈 문자열을 넣는다. 기존 5인자 생성자는 유지했다. 레코드 패턴과 리플렉션 사용자는 여섯 번째 컴포넌트 `texture`를 반영해야 한다. 단일 텍스처 BBModel은 공통 출력 순서와 합성 형식 때문에 모델 경로 해시가 달라질 수 있다.
* `SkinPreset`, bone tag, `CubeRotationGroups`, 12관절과 별도 날개, 팔레트 1–8번 및 추가 염색 9번 이후 계약을 유지했다. BetterModel은 기존 비교 장면에만 사용했다. 엔진에 직접 주입하지 않았다.

### 검증

```powershell
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --rerun-tasks --offline --console=plain
node verification/consumer/verify.mjs
.\gradlew.bat :test-plugin:runServer --no-configuration-cache --offline
.\gradlew.bat -p verification/mctest runClient --offline
node verification/mctest/control.mjs status connect key=f1 capture
```

빌드, Javadoc, JUnit 23개와 Java 21 일반·재배치 소비자 실행이 통과했다. 아래 세 공식 팩 해시와 오프라인 기준값은 변경되지 않았다. 작성된 마스크와 외부 마스크의 팩이 일치했다. 회전 면 필터링, 8단계 음영, 입력 복사, 중복 이미지 공유, 슬롯 분리, 공용 팔레트, 잘못된 UV 비율 및 중복 키를 검사했다. IDEA에서 라이브러리와 테스트 진단은 없었다. Paper CMD의 실험적 API 경고와 Shadow의 JOML 메타데이터 경고는 남아 있다.

Paper 26.3-277, ViaVersion 5.13.0, BetterModel 3.8.0, Fabric 26.4에서 27장면과 PNG 48장을 확인했다. 첫 실행에서 창 높이가 723픽셀이어서 `mc_window_resize`로 1280×720을 고정한 뒤 다시 촬영했다. GUI 배율은 2다. 최종 팩 SHA-1은 `88af2b9d1cdcb6a518a9ff6f5d52e1281e4370c0`이며 성공한 로드는 1회다. 1.21.4와 26.3 클라이언트 자체는 실행하지 않았다.

하늘을 제외하고 y=148–719에서 원본 RGB를 비교했다. 기존 43장 중 33장이 완전히 일치했다. 차이가 있는 10장은 날개·광택·네이티브 비교 장면이다. 바닐라 아머 영역(정면 x<640, 후면 x≥640)과 광택 없는 트림 영역(정면 x<800, 후면 x≥480)은 이전과 일치했다.

| 기사 장면 | 비교 결과 |
| --- | --- |
| [기본 폴백](evidence/knight-front.png)과 [등록하지 않은 대조 모델](evidence/knight_control-front.png) | 같은 염색에서 차이 0픽셀 |
| [외부 재질](evidence/knight_jade-front.png) | 기본 대비 25,278픽셀 변경. 보석과 팔 보호대는 기존 빨간색 유지 |
| [금 테두리](evidence/knight_gold-front.png)와 [후면](evidence/knight_gold-back.png) | 외부 재질 정면 대비 11,750픽셀 변경 |
| [레드스톤 테두리](evidence/knight_redstone-front.png) | 금 대비 같은 11,750픽셀만 변경. 마스크 밖 변화 없음 |

## 내장 프리셋 Java 이관

[SkinPreset](../library/src/main/java/io/github/toxicity188/playermodel/skin/SkinPreset.java)은 스킨의 기본 레이어와 오버레이 시작점, 관절별 크기와 분할 위치로 면별 UV를 계산한다. DynamicUV `f79e56d52a0b48875f55708d4d37a1921b8938ce`의 [TestPlugin.java](https://github.com/toxicity188/DynamicUV/blob/f79e56d52a0b48875f55708d4d37a1921b8938ce/test-plugin/src/main/java/kr/toxicity/library/dynamicuv/test/TestPlugin.java), `UVElement`, `UVFace`와 BetterModel v3의 `SkinManagerImpl.kt`를 로컬에서 대조했다. 북·남·동·서·위·아래 순서와 U 우선 순회를 유지했다.

[ArmorPreset](../library/src/main/java/io/github/toxicity188/playermodel/vanilla/ArmorPreset.java)은 점과 UV, 면을 레코드로 선언한다. 좌우 UV 반전은 공유하고 양팔의 원점 차이, 오른쪽 허벅지 안쪽 UV, 안팎 면의 순서를 보존했다. 종아리는 슬롯에 따라 레깅스와 부츠를 분리하고 각각 기존 출력 텍스처 `#0`을 사용한다. 컴파일할 때마다 새 면과 요소를 생성한다. 공유 JSON을 수정하지 않는다. 기존 `skin.json`, 아머 JSON 10개와 `Inputs.preset()`을 제거했다.

### 이관 전후 동등성

경로순으로 각 엔트리의 UTF-8 경로와 원본 바이트를 SHA-256에 넣었다. 기존 JSON 구현, 이관한 라이브러리, 패키지를 재배치한 소비자 JAR에서 세 버전의 결과가 모두 일치했다.

| 공식 에셋 | 엔트리 수 | SHA-256 |
| --- | ---: | --- |
| 1.21.4 | 2,861 | `f652dd7b7b34edaa58218aa38ec2bd531c61ac31a983aa102afb761a7736bb75` |
| 26.3 | 2,875 | `db88098067cf87f1890761f4dbf3cedb22955b6f381a540b8ef87b36a92719a4` |
| 26.4 | 2,875 | `db88098067cf87f1890761f4dbf3cedb22955b6f381a540b8ef87b36a92719a4` |

- `PlayerModelTest.skinPixelOrderMatchesOriginalPresets`는 4,096개 픽셀에 서로 다른 RGB를 지정한다. 클래식·슬림 12관절의 모델 키와 색상, 알파 수치, 이진 플래그를 기존 구현의 기준값과 대조했다.
- `VanillaTest.layersDyeTrimAndSlotIsolation`은 공식 JAR이 없어도 실행된다. 같은 빌더로 두 번 생성한 팩이 기존 오프라인 기준값 `4ac758a29959de54819228dd275a10f4171ab4a0048dfc5fc4c593cc899ca137`과 일치했다.
- `node verification/consumer/verify.mjs`는 일반 소비자와 Shadow 소비자를 모두 실행한다. PlayerModel을 `consumer.shaded.playermodel`로, Gson을 `consumer.shaded.gson`으로 옮겼다. 프리셋 경로 설정 없이 스킨과 커스텀 장비를 생성하고 바닐라 레깅스 파츠 5개를 확인했다. 라이브러리·플러그인·소비자 JAR 모두 기존 프리셋 JSON이 없었다. 추가로 Java 21에서 `consumer-all.jar`만 클래스패스에 올려 위 공식 에셋을 검사했다. Shadow가 JOML의 Kotlin 모듈 메타데이터 중복 정책을 경고했다. Java 소비자 실행은 통과했다.
- MCTest 26.4에서 이관 전후 합친 팩 SHA-1은 `229fa80a5c1b076e15585652853f2750e10e58e9`로 동일했다. 움직이는 하늘이 포함된 상단 148행을 제외하면 43장 중 33장은 모든 픽셀이 일치했다. 나머지 10장은 날개, 광택, 네이티브 마네킹 비교 영역에서 차이가 있었다. 클래식·슬림, 아머 재질, 염색과 트림 장면에서 장착 위치나 형상의 변화를 발견하지 못했다. 1.21.4와 26.3은 팩 데이터로 검증했다.

## 커스텀 아머 자유 회전 검증

BetterModel v3 커밋 `97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f`의 [CubeRotationGroups](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/data/blueprint/CubeRotationGroups.java)와 [BlueprintElement](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/data/blueprint/BlueprintElement.java)를 로컬 소스에서 대조했다. JOML의 `Quaterniond`와 Java 컬렉션을 사용했다. 공개 API, CMD, 런타임 의존성은 유지했다.

1.21.4에서는 슬롯과 관절별로 부모 변환까지 적용한 큐브를 모은 뒤 모델 JSON을 만든다. 전체 회전을 고정 회전과 요소 회전의 곱으로 분해한다. 회전 없음과 각 축의 ±22.5°, ±45°를 합쳐 13개 후보를 검사한다. `q`와 `-q`를 같은 방향으로 비교한다. 아이템 중심을 기준으로 고정 회전을 역적용하고, 팽창량까지 반영한 좌표가 허용 범위를 벗어나면 그 후보를 제외한다. 26.3과 26.4에서는 기존 XYZ 요소 회전을 사용한다.

### 회귀 검사

| 검사 | 결과 |
| --- | --- |
| 동일 축의 큐브 8개 | 변경 전 모델 7개, 변경 후 2개. 가장 많은 큐브를 먼저 선택하는 방식만 쓰면 3개가 필요한 사례다. |
| 중첩 다축 [장식 모델](mctest/rotations.bbmodel) | 변경 전 모델 3개, 변경 후 1개. 26.4 XYZ 결과와 꼭짓점 24개를 비교해 거리 오차가 각각 1e-8 모델 픽셀 이하였다. UV, 면 회전, 텍스처, 염색 인덱스도 일치했다. |
| 동등 회전과 순서 | 부호가 반대인 쿼터니언, 360° 차이, 허용 단일 축 회전, 반복 컴파일 및 역순 입력을 검사했다. 역순에서도 선택한 고정 회전 집합이 같았다. 그룹 내 큐브와 그룹의 첫 등장 순서는 원본을 따른다. |
| 좌표 경계 | 35° 고정 회전으로는 범위를 벗어나는 큐브를 -10° 고정 회전과 45° 요소 회전으로 배치했다. 모든 후보가 불가능한 경우 큐브 UUID를 포함한 오류를 확인했다. |
| 대형 모델 | 연결된 큐브 1,024개를 누락 없이 출력했다. 최종 로컬 빌드의 해당 JUnit 테스트는 0.157초가 걸렸다. 단일 실행 측정값이다. |

같은 후보 집합과 중복 커버를 제거한 뒤 연결 성분별로 탐욕 해를 구한다. 남은 큐브 수와 함께 묶을 수 없는 큐브 수를 하한으로 사용하고 방문 상태를 기억한다. 서로 다른 후보 집합이 256개를 넘는 연결 성분은 탐욕 해를 사용한다. 슬롯별 관절 하나당 탐색 상태를 50,000개로 제한했다. 한도에 도달하면 그때까지 찾은 해를 사용하므로 최소 그룹 수는 보장하지 않는다.

### 실제 클라이언트 비교

같은 장식과 스킨을 26.4 클라이언트에서 비교했다. 1.21.4 형식의 모델은 별도 네임스페이스에 넣었다. **1.21.4 클라이언트 자체는 실행하지 않았다.** 두 장면에서 각각 스킨 12개와 장비 1개를 확인했다.

| 시점 | 스킨 대조 | 26.4 XYZ | 1.21.4 FIXED | 장식 영역의 차이 | RGB가 다른 픽셀 |
| --- | --- | --- | --- | --- | --- |
| 정면 | [스킨](evidence/classic-front.png) | [XYZ](evidence/rotation_xyz-front.png) | [FIXED](evidence/rotation_fixed-front.png) | 2,800개 중 0개 | 2,075개 |
| 측면 | [스킨](evidence/classic-side.png) | [XYZ](evidence/rotation_xyz-side.png) | [FIXED](evidence/rotation_fixed-side.png) | 866개 중 0개 | 362개 |

원본 PNG에서 왼쪽 위를 원점으로 x 525–754, y 115–279 영역을 검사했다. 스킨만 있는 화면과 다른 픽셀을 각 장식의 영역으로 잡았다. 두 영역의 대칭차는 정면과 측면 모두 0이었다. 장착 위치와 외곽선은 일치했지만 일부 면의 밝기는 달랐다. 26.4의 `FaceBakery.calculateFacing`은 모델을 구울 때 면의 법선을 축 방향으로 변환한다. 회전 일부를 표시 단계로 옮기면 이 방향에 따른 음영이 달라질 수 있다. RGB까지 동일하다는 판정은 하지 않았다.

## 커스텀 아머 본 태그 검증

BetterModel 로컬 저장소의 v3 커밋 `97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f`에서 [BoneTags와 BoneTagRegistry](https://github.com/toxicity188/BetterModel/tree/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/bone), [PlayerLimb](https://github.com/toxicity188/BetterModel/blob/97db4856a3aaaa2000b4e99cfc8ea32dd2334a0f/api/src/main/java/kr/toxicity/model/api/player/PlayerLimb.java)를 대조했다. 라이브러리는 플레이어 관절 태그 12개와 염색용 `dyed`만 해석한다. 동적 레지스트리나 BetterModel 의존성을 추가하지 않았다.

슬롯 아래에서 그룹명 앞쪽의 태그를 대소문자 구분 없이 읽는다. 마지막 단어는 이름으로 남긴다. 일반 단어가 나오면 태그 해석을 끝낸다. 아직 관절이 정해지지 않았다면 기존 `head`, `left_arm` 같은 그룹명도 허용한다. 그룹에 태그가 없으면 부모 관절을 유지한다. 새 태그는 해당 하위 트리의 관절만 바꾼다. 염색과 부모 변환은 계속 상속한다.

- **회귀 검사 통과** — 기존 컴파일러에서 신규 검사 2개가 실패하는 것을 먼저 확인했다. 수정 후 중첩 관절, 같은 관절의 복수 그룹, 염색 순서와 상속, 형제 그룹 격리, 부모 회전, 표준 피벗, UV를 검사했다. `ph_dyed_pc_mask`는 상충하는 그룹명으로, 귀속 관절이 없는 큐브는 UUID로 오류를 구분했다.
- **팩 호환성 확인** — 기존 예제의 그룹명만 바꿨을 때 예제와 템플릿의 합산 SHA-256은 `8f7bd3b8de4c29f2fd7f0ff79c768a3602affb9e21dc580fe14355a9f06c443d`로 유지됐다. 양팔과 허리, 다리까지 12관절 전체에 장비를 추가한 뒤에는 `248be23fa8c11fdae20939a2dd8ca8169f64f15993c3f5dc4618366061149fbd`다. `node verification/template.mjs` 재실행 전후 파일이 일치했다.
- **정적 장착 통과** — 슬롯별로 투구 1개, 흉갑 6개, 레깅스 3개, 부츠 2개의 관절 집합을 검사했다. MCTest에서 `knight`와 `knight_joint` 각각 스킨 12개와 장비 12개가 표시됐다. 아래 사진에서 기본 자세와 90° 굽힘 자세를 대조했다. 임의 큐브를 자동 절단하지 않았다.

## 이전 패키지와 파서 리팩토링 검증

공개 진입점 `PlayerModel`은 유지했다. 기존 단일 패키지에서 이동한 타입은 [패키지 이관표](../docs/README.md#public-packages)에 따라 import를 고치고 다시 컴파일해야 한다. 기존 소비자 바이너리와 호환되지 않는다. 좌표와 버전은 바꾸지 않았다.

BetterModel v3의 `api/src/main/java/kr/toxicity/model/api/data/raw`에서 `ModelData`, `ModelGroup`, `ModelOutliner`의 역할 분리를 참고했다. 아래 표의 커밋을 로컬에서 확인했다. `blockbench.data.BlockbenchData`가 4.x 인라인 그룹과 5.x UUID 참조를 해석한다. 숨긴 그룹도 참조 중복을 검사한다. 바닐라 장비 정의와 다운로드 메타데이터는 Gson으로 레코드에 바인딩한다. 출력 JSON과 CMD 구성 방식은 유지했다.

- IntelliJ IDEA에서 Gradle 두 모듈을 동기화했다. MCP `get_file_problems(errorsOnly=false)`로 루트와 두 모듈의 Java, 테스트, Gradle Kotlin DSL을 전수 검사했다. 변경 전 28개 파일에서 경고 27건과 약한 경고 3건을 확인했다. 변경 후 같은 범위 39개 파일에서 경고 10건이 남았다. 양쪽 모두 오류는 0건이다.
- 남은 경고는 Paper의 실험적 `CustomModelDataComponent` 사용 6건과 `compileOnly(libs.paper)`의 전이 의존성 4건이다. IDEA가 표시한 대상은 Guava, Log4j API, Plexus Utils, Commons Lang이다. 서버 제공 API 및 버전을 유지했고 경고를 억제하지 않았다. 라이브러리와 단위 테스트에는 경고가 없다.
- 독립 소비자와 MCTest 빌드 스크립트는 루트 IDEA 프로젝트의 소스 범위 밖이다. 각각 Java 21 소비자 실행과 Loom 클라이언트 실행으로 검증했다. 검사는 파일별 MCP 결과를 합산했다.
- 예제와 1.21.4, 26.3, 26.4 공식 클라이언트별로 정렬된 경로의 UTF-8 바이트와 파일 내용을 차례로 SHA-256에 넣었다. 리팩토링 전후 네 결과가 일치했다. `BlockbenchTest`와 `ClientTest`에서 기준값을 검사한다. 인라인·참조 그룹 동등성, 숨긴 참조, 잘못된 숫자와 명시적 null 입력도 검사했다.
- 이전 리팩토링 당시 MCTest 19개 장면을 실행했다. 팩 로드 1회, SHA-1은 `bf5850bd662b3f6b13c65c02fbf22484ed3f5b93`이었다. PNG 33장을 기존 자료와 비교했다. 23장은 화면 상단 148행을 제외한 모든 픽셀이 일치했다. 나머지 10장은 날개, 광택, 네이티브 비교 장면이다. 육안으로 형상이나 장착 위치의 회귀를 발견하지 못했다.

## 구현 결과

- **구현 및 검증 완료** — Java 21 라이브러리, Java 25 Paper 플러그인, 리소스팩 컴파일, 런타임 스킨·장비 조회, 네임스페이스, 염색, 트림, 별도 날개 모델, 정적 Blockbench 장비, 독립 소비자 실행.
- **실제 화면 검증 완료** — Paper 26.3 빌드 277, BetterModel 3.8.0, ViaVersion 5.13.0, Minecraft 26.4 클라이언트. [원본 PNG 43장](evidence/)과 [재현 절차](mctest/README.md)를 보관했다.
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

컴파일 시 정규화한 Minecraft 요소와 재질 바인딩을 공통 `PackBuilder`에서 출력한다. 동일 바이트는 SHA-256 기반 경로로 공유한다. 장비 선택은 슬롯·파츠별 아이템 정의의 문자열 분기와 연결했다. 색상 지정이 없는 기본 조회는 컴파일된 결과를 재사용한다. 다운로드, 파싱, PNG 처리는 런타임 조회 경로에 없다. 공개 결과에는 Gson 객체와 서버 타입이 없다.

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
node verification/template.mjs
.\gradlew.bat clean test check build :library:javadoc :test-plugin:build :library:publishLibraryPublicationToVerificationRepository "-PclientDir=.gradle/research" --rerun-tasks --offline
node verification/consumer/verify.mjs
.\gradlew.bat :test-plugin:runServer --console=plain --no-configuration-cache
.\gradlew.bat -p verification/mctest runClient --console=plain
node verification/mctest/control.mjs connect key=f1 capture
git diff --check
```

- 실제 JAR을 지정한 전체 빌드에서 20개 통과, 실패·제외 0개. Gradle 태스크 20개 실행. Javadoc 경고 0개. 테스트 플러그인에는 별도 JUnit 테스트가 없고 실제 클라이언트로 검사했다. IDEA 검사에서 변경된 라이브러리와 테스트는 경고가 없었다. 플러그인의 기존 Paper 실험 API 및 전이 의존성 경고는 남아 있다.
- Blockbench 4·5, 중첩 회전과 UV, 외부·내장 PNG, 중복·잘못된 UUID, 경로 이탈, 비정상 수치, 제한 초과, 입력·출력 복사, 정렬과 참조 폐쇄성, 팔레트와 마스크, 해시 불일치·HTTP 실패·캐시 교체를 확인했다.
- 공식 [Mojang 버전 목록](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)에서 지정 버전으로 받은 JAR의 SHA-1을 대조했다. 1.21.4 `a7e5a6024bfd3cd614625aa05629adf760020304`에서 2,861개, 26.3 `e877b6a07acd633fb3bb475002175cec036e7b87`와 26.4 `4c2bf9e253762186ec9d85a4583ace96caa2a82e`에서 각각 2,875개 엔트리를 생성했다. 각 JAR의 version.json, equipment, items, 팔레트와 아틀라스를 확인했다. 26.4의 CuboidRotation, ElytraModel, WingsLayer, AvatarRenderer도 대조했다.
- 독립 Java 21 소비자는 로컬 Maven 좌표로 스킨과 커스텀 모델 리소스 1,608개를 확인했다. POM 런타임 의존성은 Gson과 JOML이다. 소스·Javadoc JAR과 플러그인 내 `paper-plugin.yml`, `knight.bbmodel`을 확인했다.
- 라이브러리 JAR SHA-256 `7e387259aa5368978a2d5772c1e5d2023969209d0c048f03a0ac2e8d567a9177`. 테스트 플러그인 JAR SHA-256 `19928c6c266eff8d86258061014ad911c0bf0f81503d6378aa04428760a2d05b`.

## MCTest 화면 검사

서버 로그에서 장면 23개와 팩 로드 성공 1회를 확인했다. 프리셋 이관 후 촬영한 43장은 이관 직전 캡처와 비교했다. 저장소에는 기존 검증 사진을 유지했다. 전시대 정리 후 서버와 클라이언트는 모두 정상 종료했다.

Fabric Loader 0.20.1, Fabric API 0.169.3+26.4, Loom 1.19.7, MCTest 26.4.0.1, mctest-mcp 0.4.0. 해상도 1280×720, GUI 배율 2, 기본 FOV, 렌더 거리 16, 서버 시야 5, 정오·맑음, 디스플레이 밝기 15/15를 사용했다. 카메라는 지면 위 1블록, 기본 거리 2.12블록이다. 정면 yaw 180°, 후면 0°, 측면 90°다. 팩 형식 104.0, BetterModel과 합친 ZIP SHA-1은 `229fa80a5c1b076e15585652853f2750e10e58e9`이다. 서버의 ACCEPTED, DOWNLOADED, SUCCESSFULLY_LOADED 이벤트를 확인했다.

| 장면 | 판정과 관찰 |
| --- | --- |
| [스킨](evidence/gallery-front.png), [후면](evidence/gallery-back.png), [측면](evidence/classic-side.png) | 통과. 비대칭 팔과 다리, 슬림 너비, 외부 레이어 제거, 반투명 세로선과 불투명 띠 확인. |
| [BetterModel 정면](evidence/reference-front.png), [후면](evidence/reference-back.png) | 통과. 같은 스킨으로 얼굴과 몸통, 팔의 띠, 다리의 좌우 방향을 대조했다. 투시 차이가 있어 픽셀 단위 일치 판정은 하지 않았다. |
| [기본 재질](evidence/materials-front.png), [추가 재질](evidence/materials2-front.png), [마네킹](evidence/vanilla-front.png) | 통과. 철·다이아몬드·네더라이트·금·구리·사슬·가죽과 거북 투구 확인. 기존 템플릿의 어깨 비대칭과 목 부근 스킨 노출은 바닐라 마네킹과 다르다. |
| [염색](evidence/dye-front.png), [트림](evidence/trim-front.png) | 통과. 기본 가죽과 적색·청색, 고정색 장식, 금색 sentry와 레드스톤 spire 확인. 8단계 인덱스는 데이터 테스트로 검사했다. |
| [기본 정면](evidence/knight-front.png), [측면](evidence/knight-side.png), [후면](evidence/knight-back.png) | 통과. 머리띠, 가슴판, 양쪽 어깨와 팔 보호대, 허리띠, 골반과 양쪽 허벅지 장식, 부츠의 위치를 확인했다. |
| [굽힘 정면](evidence/knight_joint-front.png), [측면](evidence/knight_joint-side.png), [후면](evidence/knight_joint-back.png), [스킨 대조](evidence/joint-side.png) | 통과. 팔꿈치와 무릎을 90° 굽혔다. 팔 보호대는 앞쪽, 부츠는 뒤쪽으로 스킨과 함께 회전했다. 어깨와 허벅지 장식은 제자리를 유지했다. |
| [염색 비교](evidence/custom-close.png), [정면](evidence/custom-front.png), [후면](evidence/custom-back.png) | 통과. 두 네임스페이스의 보석, 가슴판, 팔 보호대는 빨강과 파랑으로 달라졌다. 금색 테두리와 어깨는 원색을 유지했다. |
| [날개 대조](evidence/elytra-back.png), [측면](evidence/folded-side.png), [펼침](evidence/spread-back.png) | 통과. 마네킹과 접힌 날개 윤곽·높이를 대조했다. 펼침은 소비자가 지정한 정적 자세다. |
| [머리와 glint](evidence/native-front.png) | 통과. 호박과 스컬의 앞면, 흉갑과 팔 장비의 glint를 확인했다. 스킨과 다른 슬롯은 분리했다. |
| [적색](evidence/red-front.png), [청색](evidence/blue-front.png), [트림](evidence/sentry-front.png), [해제](evidence/empty-front.png) | 통과. 한 번 로드한 팩으로 선택을 변경했다. 새 장면에서 디스플레이를 다시 생성한다. |

## 수정 및 제약

첫 촬영에서 전후 카메라와 팔다리 굽힘 방향이 반대였다. FIXED 기준으로 회전 부호와 카메라 방향을 수정했다. 스컬은 HEAD 변환에 맞춰 높이·크기·yaw를 조정했다. 날개의 투명 면이 정면에서 사라져 역방향 면을 추가했다. 분리된 가장자리 띠는 상하면 UV 방향을 고쳐 제거했다. 바닐라와 비교해 0.9375 배율 및 등 뒤 오프셋을 적용했다. BetterModel 팩이 플러그인 초기화보다 늦게 생성돼 최초 팩 요청 시 합치도록 수정했다. 로딩 로고가 남은 첫 캡처는 폐기하고 오버레이가 사라진 뒤 다시 촬영했다.

26.4 회색조 트림은 Java 색 공간 변환으로 원본 192가 225로 바뀌었다. 원본 샘플을 읽고 기준 팔레트와 매칭해 수정했다. 눈으로만 8색을 구분하지 않고 회귀 테스트로 고정했다. 클라이언트에는 오프라인 프로필의 Realms 인증 경고와 `minecraft:end_of_frame` 후처리 경고가 있었다. 갤러리 리소스 파싱 실패나 누락 텍스처 오류는 관찰되지 않았다.

정적 큐브와 명시적 관절만 지원한다. 사용자 모델에 임의 트림을 추론하지 않는다. 메시·IK·자동 관절 절단·애니메이션 엔진·서버 정책은 구현하지 않았다. 모든 버전 및 임의 팩에 대한 호환성을 보증하지 않는다. 결정성은 라이브러리 엔트리를 기준으로 하며 외부 BetterModel 팩 변경은 합친 ZIP 해시에 영향을 줄 수 있다.
