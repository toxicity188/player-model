# Reproduce the gallery

Follow [the MCTest guide](mctest/README.md). The run task selects the latest Paper 26.3 build with [BetterModel 3.8.0](https://github.com/toxicity188/BetterModel/releases/tag/3.8.0) and [ViaVersion 5.13.0](https://github.com/ViaVersion/ViaVersion/releases/tag/5.13.0) for the 26.4 client. See [NOTICE](../NOTICE) for attributions. Do not redistribute downloaded clients or extracted vanilla assets.

## BetterModel 직접 테스트

[로컬 서버 실행 절차](mctest/README.md)에 따라 `./gradlew.bat :test-plugin:runServer --no-configuration-cache`를 실행한다. Paper 26.3의 최신 빌드와 BetterModel 3.8.0을 사용한다. 기본 클라이언트는 26.4다. 26.3 클라이언트라면 시작 전에 `PLAYERMODEL_CLIENT=26.3`을 설정한다. BetterModel의 `player-animation` 모듈을 켠다. 이 서버는 오프라인 모드이므로 루프백에서만 사용한다. 허용 목록에 본인의 닉네임을 추가하고 같은 컴퓨터에서 `127.0.0.1:25584`로 접속한다.

`/pmtest pack`을 실행하고 팩을 수락한다. 채팅에 `SUCCESSFULLY_LOADED`가 나타나면 `/pmtest spawn`을 실행한다. 각 플레이어에게 자신의 모델 한 개만 보인다. 앞쪽 2.5블록을 비워 둔다. 같은 모델에서 스킨, 슬롯, 재질, 애니메이션을 바꿀 수 있다. `info`의 `#` 뒤 값은 현재 트래커를 구분하는 진단값이다.

**기존 태그 13개를 비교하려면** `/pmtest spawn pm_steve`를 실행한다. 원본 steve의 12개 관절과 망토에 매퍼를 연결한다. 손 2개를 포함해 디스플레이 15개를 쓴다. `pm_player`는 12개 관절 외에 날개 둘과 네이티브 머리용 부착점 둘을 명시한 리그다. 두 리그 모두 `/pmtest animate`로 재생한다. `/bm play`가 생성하는 플레이어 트래커에는 미리보기 아이템이 연결되지 않는다.

| 명령 | 동작과 예시 |
| --- | --- |
| `/pmtest help` | 전체 문법을 표시한다. |
| `/pmtest list` | 현재 로드된 테스트 리그와 슬롯별 장비 ID를 표시한다. |
| `/pmtest pack` | 검증된 테스트 팩을 추가한다. 리로드 뒤에 다시 실행한다. |
| `/pmtest spawn [model]` | 기존 미리보기를 교체한다. 기본값은 `pm_player`다. |
| `/pmtest skin <player>` | 접속 중인 플레이어의 스킨만 적용한다. 예시로 `/pmtest skin ModelTester`를 사용한다. |
| `/pmtest skin file:<name> [classic\|slim]` | 로컬 PNG를 선택한다. 기본 파일은 `file:classic`과 `file:slim`이다. 사용자 파일은 팔 너비 생략 시 classic을 쓴다. |
| `/pmtest cape <player\|file:name\|clear>` | 프로필 또는 로컬 망토를 적용한다. `file:sample`은 비대칭 비교용이다. 망토 없는 프로필과 clear는 망토를 지운다. |
| `/pmtest head <item\|hand\|clear>` | HEAD 슬롯을 원본 아이템으로 바꾼다. `carved_pumpkin`, `skeleton_skull` 또는 주 손의 아이템 사본을 쓴다. 특수 모델의 glint는 클라이언트에 따라 보이지 않을 수 있다. |
| `/pmtest equip <slot> <asset>` | 해당 슬롯을 기본 재질로 교체한다. `/pmtest equip chest rpg:arcanist` |
| `/pmtest unequip <slot>` | 해당 슬롯만 비운다. `/pmtest unequip legs` |
| `/pmtest texture <slot> <texture\|clear>` | 등록한 재질로 교체하거나 기본값으로 복원한다. `/pmtest texture chest rpg:dusk` |
| `/pmtest dye <slot> <#RRGGBB\|clear>` | 염색 가능한 영역만 바꾼다. `/pmtest dye chest #FF3761` |
| `/pmtest trim <slot> <pattern> <palette>` | 트림을 입힌다. `/pmtest trim chest rpg:filigree gold`로 적용하고 `/pmtest trim chest clear`로 지운다. |
| `/pmtest glint <slot> <true\|false>` | 해당 장비가 차지한 관절의 아이템 전체에 광택을 적용한다. 레깅스와 부츠가 같은 정강이에 있으면 두 슬롯과 스킨에 함께 적용된다. `/pmtest glint chest true` |
| `/pmtest sync` | 자신의 스킨과 착용 장비 4칸을 한 번 읽는다. pm_steve는 망토도 적용한다. 빈 칸은 해제한다. |
| `/pmtest animate <animation>` | 현재 리그의 애니메이션을 반복한다. 두 리그의 stride, salute, twist와 pm_steve의 roll, 망토 전용 flutter를 쓸 수 있다. |
| `/pmtest stop` | 애니메이션을 멈춘다. |
| `/pmtest info` | 리그, 스킨, 재생 상태, 착용 슬롯별 재질·색상·트림·광택을 표시한다. |
| `/pmtest reset` | 같은 트래커에 초기 스킨을 적용하고 모든 장비와 애니메이션을 지운다. |
| `/pmtest remove` | 트래커와 아이템 캐시를 해제한다. 월드 이동과 접속 종료 때도 해제한다. |
| `/pmtest reload` | 외부 입력을 다시 컴파일하고 BetterModel 전체를 리로드한다. 성공하면 모든 미리보기가 닫힌다. 다시 `pack`, `spawn`을 실행한다. |

슬롯은 `head`, `chest`, `legs`, `feet`다. 네임스페이스를 생략하면 `minecraft`를 사용한다. Tab으로 현재 슬롯에 등록된 장비, 착용한 장비의 텍스처와 패턴, 공용 팔레트 및 현재 모델의 애니메이션을 조회한다. 스킨은 Paper 프로필의 `textures.minecraft.net`에서 비동기로 읽는다. 스킨 URL이 없으면 해당 클라이언트 JAR에서 UUID에 맞는 기본 스킨을 선택한다. `sync`는 Paper의 `EQUIPPABLE.assetId`, 염색, 트림, 광택 재정의와 인챈트를 읽는다. pm_player는 에셋 ID가 없는 머리 아이템을 원본 스택으로 표시한다. 미등록 장비 조합은 오류로 알리고 기존 상태를 유지한다.

다음 순서로 바닐라와 커스텀 장비를 함께 입힌 뒤 움직이는 동안 재질을 교체할 수 있다.

```text
/pmtest pack
/pmtest spawn pm_player
/pmtest equip head rpg:aegis
/pmtest equip chest rpg:arcanist
/pmtest equip legs diamond
/pmtest equip feet gold
/pmtest animate stride
/pmtest texture chest rpg:dusk
/pmtest dye chest #FF3761
/pmtest trim chest rpg:filigree gold
/pmtest glint chest true
/pmtest unequip legs
/pmtest stop
/pmtest equip chest elytra
/pmtest info
/pmtest remove
```

### 망토와 여러 슬롯 조합

팩을 수락한 뒤 실행한다. 탭으로 리그, PNG, 플레이어, 슬롯, 장비, 해당 장비의 텍스처와 트림, 팔레트, 애니메이션을 선택할 수 있다. 망토는 pm_steve, 원본 머리 아이템과 날개는 pm_player에서 확인한다.

```text
/pmtest spawn pm_steve
/pmtest skin file:slim slim
/pmtest cape file:sample
/pmtest equip legs diamond
/pmtest equip feet gold
/pmtest glint feet true
/pmtest equip chest rpg:ranger
/pmtest texture chest rpg:dusk
/pmtest dye chest #247DB8
/pmtest trim chest rpg:filigree gold
/pmtest animate flutter
/pmtest unequip chest
/pmtest stop
/pmtest cape clear
/pmtest spawn pm_player
/pmtest head skeleton_skull
/pmtest equip chest elytra
/pmtest head clear
/pmtest reset
```

### 외부 에셋 추가

경로 기준은 `plugins/PlayerModelTest/player-assets/`다. 1.0.0의 62개 태그 예제는 호환되지 않는다. 편집한 리그는 백업한 뒤 새 예제의 관절 태그로 옮긴다. 이 폴더가 없을 때만 예제 3종과 [테스트 리그](../test-plugin/src/main/resources/pm_player.bbmodel)를 복사한다. 신뢰할 수 있는 로컬 파일만 넣는다.

* `skins/blue.png`, `capes/banner.png`처럼 소문자 영숫자, 밑줄, 하이픈으로 이름을 짓는다. 크기는 64×32 또는 64×64다. 기본 파일명은 예약된다. `reload`, `pack`, `spawn pm_steve` 뒤 `/pmtest skin file:blue slim`, `/pmtest cape file:banner`로 적용한다. 같은 팩에서 등록된 파일을 자유롭게 바꿀 수 있다.
* `assets/guild/equipment/heavy/guard.bbmodel`은 `guild:heavy/guard`로 등록된다. [장비 작성 규칙](../docs/custom-equipment.md#authoring-and-coordinates)을 따른다. BBModel만 추가해도 된다. 예를 들어 [knight.bbmodel](../examples/assets/example/equipment/knight.bbmodel)을 이 경로에 복사하고 `reload`, `pack`, `spawn` 후 `/pmtest equip chest guild:heavy/guard`를 실행한다.
* `assets/guild/definitions/heavy/guard.json`은 아래와 같은 선택 파일이다. `slot`은 실제 슬롯 하나 또는 네 슬롯을 모두 가진 모델에 한해 `all`을 사용한다. `binding`은 BBModel 텍스처 배열의 0부터 시작하는 인덱스다. 바닐라는 0을 쓴다.
* `image`는 확장자를 제외한 리소스 키다. 아래 예시는 `assets/metal/textures/guard/silver.png`와 `assets/guild/trim_textures/guard/stripe.png`를 읽는다. UV와 크기 비율을 원본에 맞춘다. 트림 마스크는 투명 배경과 [회색조 8단계](../docs/custom-equipment.md#paint-a-trim-mask)를 사용한다.
* `assets/metal/palettes/sunset.png`에 왼쪽부터 밝은 순으로 8×1 RGB 팔레트를 넣으면 `metal:sunset`을 모든 트림에서 선택할 수 있다.
* 바닐라는 `vanilla/26.4.jar`를 우선하고 없으면 갤러리 캐시 `../26.4.jar`를 읽는다. 수정할 파일만 `vanilla/26.4/assets/minecraft/...`에 원본 경로대로 둔다. 예를 들어 `textures/entity/equipment/humanoid/iron.png`를 덮어쓸 수 있다. 버전이 다르면 디렉터리 이름도 바꾼다. 원본 JAR이나 추출한 이미지를 배포하지 않는다.
* `models/pm_player.bbmodel`을 다른 파일명으로 복사하면 별도 리그로 등록된다. 12개 관절 태그와 추가 부착점을 유지하고 관절의 애니메이션을 편집한다. 리그에는 표면 큐브가 필요 없다. 게임 안에서 매퍼가 아이템을 채운다.

```json
[
    {"slot":"chest","kind":"texture","key":"metal:silver","binding":0,"image":"metal:guard/silver"},
    {"slot":"chest","kind":"trim","key":"guild:stripe","binding":0,"image":"guild:guard/stripe"}
]
```

### 기존 갤러리 명령

| 명령 | 사용법 |
| --- | --- |
| `/playermodeltest pack` | 기존 수동 갤러리 팩을 적용한다. 두 팩을 함께 쓸 때는 이 팩을 먼저 적용하고 `/pmtest pack`을 추가한다. |
| `/playermodeltest gallery` | 고정 전시 공간을 만들고 RPG 장비 세 벌을 표시한다. 인수를 생략해도 같다. |
| `/playermodeltest pose <scene>` | `/playermodeltest pose ranger_stride`처럼 장면을 고른다. `/playermodeltest ranger_stride`도 같은 동작이다. |
| `/playermodeltest camera <view>` | `front`, `back`, `side`, `angle`, `close` 중에서 선택한다. 예시로 `/playermodeltest camera angle`을 사용한다. |
| `/playermodeltest clear` | 수동 전시 엔티티와 비교용 트래커를 정리한다. `/pmtest` 모델은 별도로 제거한다. |

[장면 목록과 시나리오](mctest/README.md) 및 [통합 검증과 이식 참고](REPORT.md#bettermodel-직접-연동)를 참고한다.
