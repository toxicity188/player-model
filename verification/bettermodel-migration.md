# BetterModel 단일 아이템 이식

PlayerModel 2.0.0은 기존 관절 하나에 `ModelData` 하나를 반환한다. 1.0.0의 스킨과 슬롯별 아이템 키는 새 팩에서 쓸 수 없다. 팩과 컴파일 결과를 함께 교체한다. BetterModel 원본과 배포된 1.0.0에는 변경이 없다.

## 기존 구현과의 대조

- [BetterModel 3.8.0 SkinManagerImpl](https://github.com/toxicity188/BetterModel/blob/af59125f8f9f49b734562deda1418b6adc7b9212/core/src/main/kotlin/kr/toxicity/model/manager/SkinManagerImpl.kt)은 ArmorModel JSON을 스킨 composite에 넣고 `shiftColor(9)`를 호출한다. 장비가 비었을 때에도 흰색 9칸을 채운다. [로컬 v3 소스](https://github.com/toxicity188/BetterModel/blob/d4569f5ff6683937eb6a5049e6687f16bea95c43/core/src/main/kotlin/kr/toxicity/model/manager/SkinManagerImpl.kt)에서도 같은 결합 경로를 확인했다.
- [DynamicUV](https://github.com/toxicity188/DynamicUV/tree/f79e56d52a0b48875f55708d4d37a1921b8938ce)의 `UVModel`과 `UVIndexer`는 색상과 투명도 인덱스를 독립적으로 진행한다. [SkinCompiler](../library/src/main/java/io/github/toxicity188/playermodel/skin/SkinCompiler.java)는 픽셀 순서를 유지하고 색상 앞에 관절별 장비 공간을 예약한다. 가는 팔과 보통 팔은 같은 아이템에서 플래그로 선택한다.
- [ArmorModel](https://github.com/toxicity188/ArmorModel/tree/cce06ff398a7d9e05f0f122d082050f148009d6e)의 `ArmorResource` 10종과 `ArmorCustomModelData`의 염색 1개, 트림 8색을 기준으로 삼았다. [EquipmentRegistry](../library/src/main/java/io/github/toxicity188/playermodel/equipment/EquipmentRegistry.java)의 `EquipmentCompiler`는 장비 정의마다 필요한 추가 염색을 반영한다. 정의가 있는 슬롯만 관절에 배치한다. 바닐라 팔뚝에는 방어구가 없다.
- [PackBuilder](../library/src/main/java/io/github/toxicity188/playermodel/pack/PackBuilder.java)는 관절마다 하나의 composite를 쓴다. 독립적인 condition과 select로 조합을 처리한다. 동일한 geometry의 parent와 텍스처별 child, 해시 경로와 순차 난독화를 유지한다. CMD 위치가 다른 경우에도 geometry를 공유하고 참조의 tint만 바꾼다.

## 팩과 캐시

1. 기존 ArmorManager가 준비하던 에셋을 명시적인 클라이언트 버전과 함께 `PlayerModel.builder()`에 등록한다. BetterModel이 사용 중인 경로 할당기를 `naming(textures, models, items)`에 전달할 수 있다. `resources()`를 팩에 한 번만 추가한다. 서버와 플레이어 프로필 처리는 소비자가 맡는다.
2. 스킨·소매 설정이 바뀔 때만 `model.skin(...)`을 실행한다. 각 슬롯의 선택은 `model.equipment(...)`로 따로 갱신한다. 네임스페이스와 선택한 텍스처, 트림 패턴, 팔레트, 염색을 보존한다. 장비가 없으면 해당 인수를 생략한다.
3. 같은 빌드의 원본 레이어를 `CompiledParts.compose(skin, helmet, chest, leggings, boots)`에 넣는다. 결과를 한 번 저장하고 매퍼에서 관절을 조회한다. 1.0.0의 공개 레코드 생성자와 수동 CMD 결합 코드는 제거한다. 순서와 패딩은 [라이브러리](../docs/runtime-integration.md)가 처리한다.
4. 팩을 다시 컴파일하면 모든 레이어를 다시 만든다. 같은 팩 안에서 장비를 해제하거나 바꿀 때는 해당 슬롯만 교체하고 다시 합성한다. 아이템 키가 같아도 네 CMD 목록을 빈 목록까지 모두 덮어쓴다.

```java
// BoneItemMapper.apply 내부. outfit은 미리 합성한 CompiledParts다.
var data = outfit.part(limb);
if (data == null) return previous.asAir();
return BetterModel.nms().createSkinItem(
    data.itemModel().toString(),
    data.floats(),
    data.flags(),
    data.strings(),
    data.colors()
);
```

## 리그와 예외

| 기존 태그 | 관절 | 기본 장비 |
| --- | --- | --- |
| ph | HEAD | HEAD |
| pc, pw | CHEST, WAIST | CHEST |
| phip | HIP | LEGS |
| pla, pra | LEFT_ARM, RIGHT_ARM | CHEST |
| plfa, prfa | LEFT_FOREARM, RIGHT_FOREARM | 커스텀만 가능 |
| pll, prl | LEFT_LEG, RIGHT_LEG | LEGS |
| plfl, prfl | LEFT_FORELEG, RIGHT_FORELEG | LEGS와 FEET 동시 선택 |
| cape | 망토 | 별도 `model.cape(image)` |

[테스트 어댑터](../test-plugin/src/main/java/io/github/toxicity188/playermodel/demo/integration/PlayerTag.java)는 원래 steve 계층, 피벗, 이름과 애니메이션을 유지하고 매퍼만 연결한다. pm_steve는 원본과 같은 15개 디스플레이를 쓴다. 몸 12개, 망토 1개, 손 2개다. 추가 자식 본을 만들지 않는다. 프로필의 망토 표시 설정은 실제 이식 시 유지한다. 3.8.0은 정지 중 오프셋만 바꾸면 변환을 보내지 않으므로 테스트에서는 흉갑 상태가 바뀔 때 망토 본에만 짧은 중립 키프레임을 적용한다.

네이티브 glint는 한 스택 전체에 적용된다. 기존 SkinManagerImpl의 방어구 CMD 경로는 슬롯별 glint를 전달하지 않는다. 테스트 어댑터는 관절에 표시되는 장비 중 하나라도 glint가 있으면 해당 스택의 광택을 켠다. 정강이의 레깅스와 부츠, 노출된 피부까지 영향을 받는다. 1.0.0의 슬롯별 광택 격리는 사라진다.

기존 `SkinData.head`는 `armor.helmet()`을 모델로 변환한다. 일반 머리 아이템과 스컬의 네이티브 모델은 이 CMD에 포함되지 않는다. 같은 본에서 원본 스택을 대신 표시하면 스킨 머리를 잃는다. 둘을 같이 보여 주는 예제는 pm_player에 명시한 HEAD 변환 부착점 둘을 사용한다. 겉날개 역시 좌우 전용 부착점을 사용한다. 이 예제 리그는 몸 12개와 예외 4개로 총 16개다. 원래 steve에는 이 부착점을 추가하지 않는다.

실행 범위는 [미리보기](gallery.md)의 DummyTracker다. 배포된 BetterModel의 플레이어 EntityTracker나 `/bm play`에 새 컴파일러를 연결하지 않았다. 실제 이식 시 기존 장비 변경 감지, 프로필 캐시 무효화, 이벤트와 팩 전송을 유지하고 기존 DynamicUV 및 ArmorModel 의존성과 로더 등록을 정리한다.
