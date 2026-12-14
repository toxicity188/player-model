# BetterModel 플레이어 렌더링 이식 설계

2026-12-15에 GitHub 기본 브랜치 [v3의 0c905181](https://github.com/toxicity188/BetterModel/tree/0c9051813f51223390d86d107cb4217a3483dfcb)과 로컬 HEAD가 같음을 확인했다. 소스 버전은 3.9.0이다. 실행 검증은 [3.8.0 릴리스](https://github.com/toxicity188/BetterModel/tree/af59125f8f9f49b734562deda1418b6adc7b9212)로 했다. 아래 변경은 BetterModel에 적용할 제안이다. [테스트 어댑터](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java)는 PlayerModel 저장소 안에서만 동작한다.

## 결론

두 매니저 교체로 콘텐츠 생성은 위임할 수 있다. 기존 13개 매퍼의 반환형만으로는 독립 glint와 같은 관절의 여러 슬롯을 표현할 수 없다. 최소 실험은 리그를 로드한 뒤 자식 본을 붙이는 방식이다. 외부 플러그인의 본 목록과 단일 본 제어 의미까지 보존하는 제품 구현에는 **원래 본 안에서 여러 디스플레이를 관리하는 방식**을 권한다. 두 방식 모두 플레이어의 BBModel과 태그를 그대로 읽는다.

## 호출 경로와 제거 대상

기본 브랜치에서 Java, Kotlin, 빌드 스크립트와 버전 카탈로그를 대상으로 패키지명, 라이브러리명과 주요 타입을 검색했다. 직접 의존하는 제품 소스는 아래 두 파일이다.

1. [ArmorManager.kt](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/core/src/main/kotlin/kr/toxicity/model/manager/ArmorManager.kt)는 최신 릴리스 선택, 다운로드, 고정 목록 추출, 폴더 읽기, ArmorModel 빌드와 팩 등록을 맡는다. manifest DTO, 다운로드 함수, JarFile 추출기, 고정 목록, 이미지 쌍 캐시, ArmorModel 빌더와 별도 작성기를 제거한다. 설정, 경로, 활성화 여부, 오류 정책은 유지한다. Bukkit의 BetterModelProperties와 Fabric의 BetterModelFabricImpl에 등록된 순서를 활용한다.
2. [SkinManagerImpl.kt](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/core/src/main/kotlin/kr/toxicity/model/manager/SkinManagerImpl.kt#L557)의 기본 12개, 슬림 팔 4개와 망토 프리셋, UVNamespace, UVModelData, UVLoadContext, 픽셀 텍스처, convertLegacy 및 write를 제거한다. 607행의 방어구 CMD 결합, 빈 흰색 9칸, 648행의 shiftColor(9)도 함께 제거한다. 프로필 완성, HTTP, Caffeine 만료, 생성·제거 이벤트, fallback, SkinsRestorer와 양쪽 PlayerManagerImpl의 캐시 무효화는 유지한다.
3. [버전 카탈로그](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/gradle/libs.versions.toml)에서 dynamicUV 1.4.2를 library, armormodel 1.2.0을 core와 shadedLibrary에서 제거한다. buildSrc의 plugin-conventions에서 armormodel relocation을 제거한다. PlayerModel을 한 번만 로드한다. library 번들을 재사용하면 standard-conventions와 publish-conventions, Paper의 BetterModelLoader 목록, Spigot 의존성 목록과 Fabric include에 전파된다. API에 전이 노출을 원하지 않으면 core compileOnly와 플랫폼 런타임 목록에만 추가한다. bukkit-core의 shade, Fabric include, Paper·Spigot 생성 목록과 실제 JAR에 구 패키지가 없는지 검사한다. Gson과 JOML의 로더 및 버전 호환을 검증하고 Gson을 재배치하면 호출자도 함께 재배치한다. 공개 API 의존성에서 DynamicUV가 사라지는 점은 릴리스 노트에 명시한다.

### 팩 생성

- playerAnimation이 꺼지면 이전처럼 생성을 건너뛴다. playerArmor가 꺼졌을 때도 스킨과 망토는 컴파일한다. ArmorManager가 준비한 입력을 SkinManagerImpl.reload에서 한 번만 빌드하거나 ArmorManager가 전체 스냅샷을 만들고 후자가 등록한다. 두 번 컴파일하지 않는다.
- 지원 프로필을 명시해 `VanillaAssets.fromJar(version, path)` 또는 `download(version, cache)`를 사용한다. 미지원 버전에 latest를 대입하지 않는다. 새 배포에서는 기존 armors/<name>/armor.png와 leggings.png를 네임스페이스가 있는 equipment JSON, humanoid 및 humanoid_leggings PNG로 매핑한다. armor_trims의 두 마스크와 palettes는 해당 버전 경로 또는 trimTexture와 trimPalette로 등록한다. extract 결과에 덮어쓰고 VanillaAssets.of로 재구성하면 원본 JAR을 변경하지 않는다. 공존할 동일 이름은 namespace로 구분한다.
- builder의 namespace, targetVersion, Gson, 표시 문맥과 회전 모드를 팩 설정에 맞춘다. naming(textures, models, items)에 서로 독립적인 팩 할당기를 공유한다. 다른 콘텐츠가 이미 사용하는 이름을 예약한다. 각 PackResource를 zipper.assets().add(path, size, bytes 공급자)에 한 번 전달한다. pack.mcmeta와 전송은 BetterModel이 맡는다.
- `skin(image, type, layers)`, `cape(image)`, `equipment(data)`의 결과마다 `NMS.createSkinItem(itemModel.toString(), floats, flags, strings, colors)`를 호출한다. 빈 목록도 교체한다. 가죽 기본색을 쓰려면 명시적 dye가 없을 때 color를 생략한다. 합성 색 인덱스를 추가하지 않는다. 원본 머리 아이템과 스컬은 복제한 플랫폼 스택에 HEAD를 적용한다. 날개는 CHEST의 별도 좌우 부착점이다.

## 13개 태그와 기존 계약

[BoneTags](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/api/src/main/java/kr/toxicity/model/api/bone/BoneTags.java#L78)의 상수, 태그, BoneName, UUID, 피벗, 애니메이션 경로를 유지한다. Body의 `h_ph_head`에서 h의 머리 회전 의미도 유지한다.

| 태그 | 원래 대상 | 기본 장비 레이어 |
| --- | --- | --- |
| ph | HEAD | HEAD, 일반 머리 착용물 또는 스컬 |
| pc, pw | CHEST, WAIST | CHEST |
| phip | HIP | LEGS |
| pla, pra | LEFT_ARM, RIGHT_ARM | CHEST |
| plfa, prfa | LEFT_FOREARM, RIGHT_FOREARM | 바닐라 없음 |
| pll, prl | LEFT_LEG, RIGHT_LEG | LEGS |
| plfl, prfl | LEFT_FORELEG, RIGHT_FORELEG | LEGS와 FEET 각각 |
| cape | cape_cape | 독립 망토, 흉갑 착용 시 로컬 Z −1/16블록 |

커스텀 장비는 표의 기본 할당으로 제한하지 않는다. 모든 슬롯의 CompiledParts에서 해당 관절을 찾는다. 장비가 없으면 이전 슬롯만 비운다. 등록되지 않은 에셋과 등록된 에셋의 빈 관절을 구별한다.

[PlayerLimb.createItem](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/api/src/main/java/kr/toxicity/model/api/player/PlayerLimb.java#L128)은 SkinData와 Profiled.armors()를 받아 단일 TransformedItemStack을 돌려준다. BoneItemMapper.apply도 한 스택이다. RendererGroup.create가 만든 [RenderedBone](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/api/src/main/java/kr/toxicity/model/api/bone/RenderedBone.java)은 매퍼 하나, 스택 하나, ModelDisplay 하나를 사용한다. 한 스택 안의 모든 모델이 glint를 공유하므로 기존 합성 방식으로는 슬롯 격리가 불가능하다.

- SkinData, PlayerArmor, ArmorItem 레코드 생성자, PlayerLimb, BoneItemMapper.apply의 서명과 기존 외부 구현을 유지한다. 신규 내부 레이어 조회는 선택적 경로로 추가한다. 구 구현은 기존 단일 결과만 사용한다. 단일 반환값에서 합성 방어구까지 기대한 외부 호출에는 **행동 호환성 차이**가 있다. 단순한 서명 보존으로 해결되지 않는다. 이 동작까지 필수라면 전환 기간에 단일 스택용 별도 합성 팩을 유지하거나 다음 주요 릴리스에서 계약을 바꾼다. 현재 PlayerModel은 이 호환 팩을 생성하지 않는다.
- 최소 신규 계약은 BetterModel 내부의 `layers(context, limb)`와 슬롯별 장비 스냅샷 조회다. 기존 스택을 주 레이어로 두고 추가 결과에 슬롯, 대상, 변환, 스택을 둔다. 외부 SkinData가 구현할 필수 메서드를 늘리지 않는다. 엔진 내부의 스냅샷에는 원본 장비, 전체 asset·pattern·material 키와 glint를 담는다. 외부 노출이 필요하면 PlayerArmor에 기본 메서드를 추가해 기존 구현도 동작하게 한다.
- 각 Bukkit NMS의 [PlayerArmorImpl](https://github.com/toxicity188/BetterModel/blob/0c9051813f51223390d86d107cb4217a3483dfcb/nms/v26_R4/src/main/kotlin/kr/toxicity/model/bukkit/nms/v26_R4/PlayerArmorImpl.kt#L38)과 Fabric의 동명 구현은 현재 path, substringAfterLast로 정보를 잃는다. 기존 장비 조회와 DYED_COLOR를 재사용하되 원본 identifier의 namespace를 남긴다. 레지스트리 키와 리소스의 assetId 또는 paletteId가 다를 수 있다. 플랫폼에서 실제 리소스 키로 변환하고 알려진 팔레트 디렉터리 접두사만 제거한다. 테스트의 Paper RegistryAccess는 등록 키를 사용하므로 사용자 정의 키가 실제 리소스와 다른 경우 별도 매핑을 검증해야 한다.
- CAPE의 Profiled 및 isCapeEnabled 검사를 유지한다. 3.8.0의 ProfiledDummy는 이름과 달리 Profiled를 구현하지 않는다. 비교 장면은 해당 검사만 우회하여 원래 SkinData.cape(PlayerArmor.EMPTY)를 호출한다. 실제 Player 대상의 권한, 표시 설정 및 외부 이벤트 동작은 별도 회귀 대상이다.

## 렌더러 변경 범위와 비용

| 항목 | 자동 자식 본 | 본 내부 복수 디스플레이 |
| --- | --- | --- |
| 변경 지점 | 플레이어 RendererGroup 생성 시 원본 부모를 유지하고 같은 피벗의 자식 추가 | RenderedBone의 표시 상태와 spawn, remove, 변환, 메타데이터 전송을 레이어별로 순회 |
| 동작 비용 | 자식마다 본, 보간 상태, 락과 캐시, 디스플레이 생성 | 관절 계산을 공유하고 스택, 변환 오프셋, tint 캐시, 디스플레이만 추가 |
| 호환성 | flatten, 탐색, predicate와 이벤트에서 합성 본을 숨기고 부모 변경을 전파해야 함 | 기존 본 집합과 애니메이션·IK 경로 유지. 단일 display 접근자 의미를 명시해야 함 |
| 유휴 비용 | 모든 슬롯을 미리 만들면 빈 AIR도 엔티티와 상태를 차지 | 점유된 레이어만 생성하면 비용이 줄고 추가·제거 패킷 관리가 필요 |

실험용 pm_steve의 68개는 신체 12, 장비 후보 48, 날개 2, 머리 착용물 2, 망토 위치 2, 기존 손 2다. 기본 방어구 전체를 입고 망토를 표시할 때 필요한 실제 표면은 신체 12, 장비 12, 망토 1로 25개다. 손은 별도다. 실험 수치를 제품의 필수 개수로 사용하지 않는다. 표시 개수가 N, 관찰자가 V이면 초기 엔티티 및 메타데이터 전송량은 N×V에 비례한다. 변환 패킷은 움직이는 표시 수와 관찰자 수에 비례한다. 묶음 전송은 개별 메타데이터를 없애지 않는다. 전송 바이트, CPU와 힙은 측정하지 않았다.

- 제품에서는 주 레이어의 기존 applyAtDisplay 계약을 유지하고 전체 레이어 순회는 내부 메서드로 분리한다. visibility, tint, 밝기, scale, viewer별 변환은 모든 레이어에 전파한다. glint는 슬롯별로만 설정한다. 전체 본 item replacement는 추가 레이어를 숨기고 매핑 복원 시 재적용한다. 장비 변경이 명시적 대체 아이템을 덮지 않도록 우선순위를 고정한다.
- 3.9.0의 RendererGroup 생성자는 3.8.0과 달리 TextureModelData를 받는다. 기존 일반 모델의 textureModelData.copy, setTexture, updateTexture, applyAs 경로를 유지한다. 플레이어용 CMD는 PlayerModel이 전부 소유하므로 일반 variation 로직을 그 위에 실행하지 않는다. 테스트 어댑터의 생성자 호출을 3.9.0에 그대로 복사할 수 없다.
- 정지 중 itemMapping은 스택과 dirty metadata를 바꾼다. 3.8.0에서 offset만 바꾸면 다음 애니메이션 프레임까지 클라이언트 위치가 유지됐다. 실험은 기존 망토와 Z +1 모델 픽셀의 자식을 교대로 사용한다. 제품에서는 offset 또는 scale 변경 때 해당 변환을 다시 계산하고 전송하도록 RenderedBone의 보간 상태를 무효화한다. 이전 변환을 재전송하는 것만으로는 부족하다.

## 갱신과 리로드

1. Tracker의 컨텍스트 완성 시점과 TrackerUpdateAction.itemMapping을 재사용한다. 엔진의 기존 스레드에서 플레이어별 장비를 한 번 캡처한다. 변경된 슬롯과 관련된 망토만 다시 계산한다. NMSImpl.channelRead와 Fabric PlayerChannelHandlerImpl의 손 교체 경로는 `!bone.itemMapper.fixed()`로 FIXED를 건너뛴다. 별도의 방어구 변경 신호에서 플레이어 레이어를 갱신해야 한다. 기존 손 갱신 조건을 전체 본으로 확대하지 않는다.
2. SkinsRestorer, 프로필 변경과 캐시 만료 때 스킨과 망토를 함께 무효화한다. 비동기 결과는 요청 세대와 tracker 유효성을 확인한 뒤 반영한다. 같은 컴파일 세대의 색상, 장비, 망토 교체에는 리로드나 tracker 재생성이 필요 없다.
3. 리로드 시 새 PlayerModel, 식별자와 팩을 함께 준비한다. 출력 검증 후 한 세대로 게시한다. 구 SkinDataImpl.refresh는 10개 모델만 갱신하며 미리 만든 전완과 망토 스택 및 fallback을 놓친다. 새 팩에서는 캐시된 원본 픽셀로 모든 결과를 재인코딩하거나 세대별로 무효화한다. 이전 요청이 새 캐시를 채우지 않게 한다. 팩 실패 시 이전 세대를 유지하고 클라이언트 팩 적용과 엔진 상태 교체를 조율한다.
4. 플러그인은 성공한 리로드에서 미리보기를 닫고 새 팩을 요청한다. 실패한 사용자 입력은 종전 미리보기를 보존한다. 이는 BetterModel 전역 리로드의 원자적 롤백이나 모든 관찰자의 무중단 전환을 입증하지 않는다. `/bm play`의 EntityTracker는 이 플러그인의 DummyTracker 항목을 조회할 수 없다.

[재현 명령과 실제 결과](../verification/REPORT.md)에서 소스 검토와 클라이언트 검증 범위를 구분한다.
