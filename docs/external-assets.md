# 외부 장비 에셋 디렉터리 제안

**검토용 초안**이다. 실제 테스트 플러그인의 [외부 에셋 형식](../verification/gallery.md#외부-에셋-추가)은 아래 경로 일부와 슬롯별 바인딩 배열을 사용한다. 이 문서의 `geometry` 참조와 `slots` 객체는 제안 단계다. 자동 이전이나 기본 파일 덮어쓰기는 없다.

## 저장 위치와 소유권

| 경로 예시 | 소유자와 수명 |
| --- | --- |
| `.cache/player-model/26.4.jar` | 다운로드 캐시다. 버전별로 무결성을 확인하며 다시 받을 수 있다. |
| `.cache/player-model/defaults/26.4/<sha1>/assets/...` | 선택적으로 보관하는 읽기 전용 원본이다. `extract()`가 돌려준 경로와 바이트를 그대로 보존한다. |
| `player-assets/assets/<namespace>/...` | 사용자가 편집하는 데이터다. 클라이언트 갱신이나 캐시 삭제와 무관하게 유지한다. |

캐시 경로는 소비자가 정한다. 기본값은 JAR에서 메모리로 읽어도 충분하다. 사용자가 수정할 파일만 편집 영역에 복사한다. 생성된 리소스 팩의 해시 경로는 원본 ID로 쓰지 않는다.

## 공통 구조

바닐라 장비와 BBModel 장비 모두 같은 키를 쓴다. 장비 ID는 `namespace:path`이고 중첩 경로를 허용한다. 아래는 `guild:heavy/guard`가 공용 재질 `metal:silver`, 패턴 `guild:stripe`, 팔레트 `metal:gold`를 참조하는 예다.

```text
player-assets/assets/
  guild/
    equipment/heavy/guard.bbmodel
    definitions/heavy/guard.json
    textures/heavy/guard/base/0.png
    trim_textures/stripe/guard/0.png
  metal/
    textures/silver/guard/0.png
    palettes/gold.png
```

`definitions/<path>.json`은 장비 ID 아래에서 슬롯과 바인딩을 연결한다. 아래 필드명과 파일 확장자는 확정 전이다. 원본 Minecraft 장비 JSON은 다운로드 캐시에 보존한다.

```json
{
  "geometry": "guild:heavy/guard",
  "slots": {
    "chest": {
      "base": {"0": "guild:heavy/guard/base/0"},
      "textures": {"metal:silver": {"0": "metal:silver/guard/0"}},
      "trim_textures": {"guild:stripe": {"0": "guild:stripe/guard/0"}}
    }
  }
}
```

- **Geometry**는 슬롯별 큐브, 피벗, UV, 면의 바인딩 번호를 제공한다. 바닐라는 내장 프리셋과 장비 정의를 조합한다. BBModel은 기존 슬롯 루트와 태그를 사용한다. 다른 장비가 같은 Geometry를 참조해도 선택 ID와 슬롯은 독립적이다.
- **Texture**는 순서가 있는 기본 레이어와 이름이 있는 교체 세트다. 각 레이어는 바인딩별 이미지와 염색 규칙을 가진다. `base`는 첫 레이어의 기본 이미지를 수정한다. `textures`의 선택값은 그 위에 적용한다. 누락한 바인딩은 첫 레이어에서 상속하고 상위 레이어의 순서와 염색 기본값은 보존한다.
- **TrimTexture**는 패턴별·바인딩별 마스크다. 없는 바인딩에는 트림을 그리지 않는다. 외부 마스크는 원본에 트림이 없어도 추가할 수 있다. 다른 패턴이나 바닐라 UV를 추론하지 않는다.
- **Palette**는 모든 장비가 공유하는 이름 있는 8×1 PNG다. 원본 순서대로 CMD 색상 1–8에 대응한다. 기본 마스크의 기준 팔레트와 선택 재질 팔레트를 구분한다. 같은 재질에는 등록된 `_darker`가 있으면 우선 적용한다.

참조는 종류에 해당하는 디렉터리에서 해석한다. 예를 들어 `metal:silver/guard/0`은 `assets/metal/textures/silver/guard/0.png`다. 파일에는 완전한 키를 권장한다. 출력 시 `minecraft:`를 생략해도 저장 키는 변하지 않는다.

## 슬롯과 바인딩

`HEAD`, `CHEST`, `LEGS`, `FEET`의 각 슬롯에 독립적으로 바인딩을 등록한다. BBModel 루트는 각각 `helmet`, `chestplate`, `leggings`, `boots`다. 슬롯이 하나의 신체 부위에 고정되지는 않는다.

| 대상 | 허용하는 부착점 |
| --- | --- |
| 몸통과 머리 | HEAD, CHEST, WAIST, HIP |
| 팔 | LEFT_ARM, LEFT_FOREARM, RIGHT_ARM, RIGHT_FOREARM |
| 다리 | LEFT_LEG, LEFT_FORELEG, RIGHT_LEG, RIGHT_FORELEG |
| 날개 | CHEST의 별도 Wing.LEFT, Wing.RIGHT |

바닐라의 갑옷·날개는 바인딩 0과 64×32 UV를 사용한다. 없는 부위나 팔뚝을 생성하지 않는다. BBModel은 마스크 항목을 포함한 원본 `textures` 배열 순번을 유지한다. `trim.1.edge.png`는 바인딩 1을 쓰는 슬롯에 같은 네임스페이스의 `edge` 마스크를 제공한다. 면에 연결된 이미지가 기본값이다. 바인딩 0만 교체하면 1의 이미지는 유지된다. 새 BBModel에서 순번이 달라질 수 있어 갱신 전에 번호, UV 비율, 원본 텍스처 UUID를 대조한다.

## 병합과 갱신

1. 정확한 버전의 바닐라 정의와 BBModel에서 기본값을 읽는다. 같은 장비 ID와 슬롯을 두 원본이 제공하면 실패한다. 파일 열거 순서로 승자를 정하지 않는다.
2. 편집 영역에서 새 변형·패턴·팔레트를 추가한다. 기존 값을 바꿀 때는 대상 장비, 슬롯, 종류, 선택 키, 바인딩을 명시한 교체 선언을 요구한다. 팔레트 교체는 공용 키 단위로 적용한다. 같은 우선순위의 중복은 오류다. 현재 빌더는 중복을 거부하므로 향후 로더가 중복을 해결한 뒤 한 번만 등록한다.
3. 선택하지 않은 텍스처는 기본값을 쓰고, 트림을 선택하지 않으면 마스크를 생략한다. 미등록 장비는 소비자가 표시를 해제할 수 있다. 지정한 파일 누락, 알 수 없는 변형, 잘못된 바인딩·팔레트, 경로 이탈과 순환 참조는 오류다.
4. 새 버전은 별도 캐시에서 추출하고 편집 파일을 다시 검증한다. 전부 성공할 때만 새 스냅샷과 팩을 함께 전환한다. 부분 실패 시 기존 스냅샷을 유지하고 경로와 원인을 보고한다. 다른 버전의 파일을 섞거나 편집본을 자동 갱신하지 않는다.

## BetterModel 이전 절차 제안

BetterModel `19048a6af748c8cb8b682e72dbd1fef8604d38b7`의 `core/src/main/kotlin/kr/toxicity/model/manager/ArmorManager.kt`에서 읽는 위치를 기준으로 한다. 아래 경로는 플러그인 데이터 폴더 기준이다.

| 기존 위치 | 이전 대상 |
| --- | --- |
| `armors/armors/<id>/armor.png` | HEAD, CHEST, FEET의 humanoid 기본 이미지 |
| `armors/armors/<id>/leggings.png` | LEGS의 humanoid_leggings 기본 이미지 |
| `armors/armor_trims/<pattern>/{armor,leggings}.png` | 같은 슬롯 구분의 바인딩 0 마스크 |
| `armors/palettes/<material>.png` | 공용 8색 팔레트 |

원본 폴더를 백업한다. 동일 버전의 추출본과 비교해 수정본과 추가 파일만 분류한다. 장비 정의가 가리키는 실제 텍스처 경로를 확인한다. 파일명과 장비 ID가 같다고 가정하지 않는다. 바닐라 수정본에는 명시적 교체를 쓰고 추가 재질에는 별도 네임스페이스를 배정한다. 한쪽 레이어만 있는 경우 대응하는 슬롯만 연결한다. 기존 선택 문자열의 새 키 대응표를 만들고 기본·염색·트림·제거 장면을 확인한 뒤 전환한다. 현재는 [기존 공개 API](equipment.md#equipment-textures-and-trims)로 수동 공급할 수 있다.

후속 결정 사항은 교체 선언 문법, 바인딩 UUID 불일치 시 처리 방식, 버전별 편집본 분기 지원 여부다.
