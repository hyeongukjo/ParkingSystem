# 소프트웨어공학 프로젝트 작업 명세서

**Software Requirements Specification (SRS)**

| 항목       | 내용                                            |
| ---------- | ----------------------------------------------- |
| 프로젝트명 | Java 기반 2D 주차장 관리 시스템 (ParkingSystem) |
| 문서 | 구현 반영본 (v0.7) |
| 백엔드     | 박준후 (2024245122)                             |
| 프론트엔드 | 조현국 (2021240487)                             |
| GitHub     | https://github.com/hyeongukjo/ParkingSystem     |

본 문서는 프로젝트 제안서를 바탕으로 프로그램의 요구사항, 데이터 규격 및 팀원 간 인터페이스를 구체화한다. 공용 인터페이스는 유지하며, 개발 범위와 세부 설계는 팀원 간 협의를 통해 수정 및 보완한다. 개발 과정에서 변경되는 사항은 본 문서에 반영한다.

## 1. 프로젝트 개요

### 1.1 개발 목적

차량 입차, 주차 공간 자동 배정, 차량 검색, 출차 및 요금 계산을 하나의 프로그램에서 관리한다. Java Swing과 Graphics2D를 이용하여 주차장을 위에서 내려다보는 탑다운(Top-down) 방식으로 표현하고, 차량이 주차 공간으로 이동하거나 출구로 이동하는 과정을 시각적으로 제공한다.

차량 정보, 주차 공간, 요금 계산, 기록 저장 등을 객체 단위로 분리하고 프론트엔드와 백엔드는 하나의 공용 인터페이스인 `ParkingService`를 통해 연동한다. 이를 통해 각 모듈의 내부 구현에 대한 의존성을 줄이고 두 팀원이 독립적으로 개발할 수 있도록 한다.

### 1.2 개발 환경 및 범위

| 항목              | 명세                                                              |
| ----------------- | ----------------------------------------------------------------- |
| 개발 언어 및 도구 | Java, Eclipse                                                     |
| GUI               | Java Swing, Graphics2D 커스텀 렌더링 (외부 UI 라이브러리 미사용)  |
| 애니메이션        | javax.swing.Timer                                                 |
| 주차장 규모       | 총 40개 주차 공간                                                 |
| 주차장 구성       | A, B, C, D 총 4개 구역, 구역별 10개 공간                          |
| 주차 공간 식별자  | A-01 ~ D-10                                                       |
| 지원 차종         | 승용차, 트럭, 이륜차                                              |
| 데이터 저장       | 완료된 출차 기록(`parking_history.csv`)과 현재 주차 상태(`parking_state.csv`)를 입·출차 시마다 파일에 저장, 재실행 시 복원 |
| 협업              | GitHub, Eclipse EGit을 이용한 Pull/Commit/Push                    |
| 테스트            | `backendtest` 패키지의 main 메서드 기반 테스트 5종 (8.2)           |

사용자는 GUI에서 입차 시 차량번호와 차종을, 출차 및 검색 시 차량번호를 입력하여 요청한다.

### 1.3 주차장 구성

주차장은 지상 1층을 기준으로 A, B, C, D의 4개 구역으로 구성하며, 각 구역에는 10개의 주차 공간을 배치한다.

- 전체 주차 공간: 40개
- 모든 주차 공간은 일반 주차 공간으로 동일하게 관리하며, 별도의 공간 유형 구분은 두지 않는다.
- 입구 및 출구: 각각 1개
- 주차 공간 식별자: A-01 ~ D-10

프론트엔드와 백엔드는 주차 공간 식별자를 기준으로 차량의 위치와 주차 상태를 관리한다. 실제 화면 좌표와 차량 이동 경로는 프론트엔드에서 관리한다.

### 1.4 화면 구성

![실행 화면](docs/demo.png)

| 영역 | 구성 및 기능 |
| --- | --- |
| 상단 헤더 | 프로그램명, 범례(빈자리·사용 중·선택/배정), 현재 날짜와 시각 |
| 주차장 맵 (좌측) | A~D 구역 40개 공간, 차로, 입구(IN)·출구(OUT) 차단봉, 화단을 탑다운 방식으로 렌더링. 차량 클릭 시 상세 말풍선 표시 |
| 실시간 현황 (우측 상단) | 점유율(%), 사용 중/전체 공간 수, 공간 1개당 1칸으로 표시하는 점유 막대, 빈자리 수 |
| 입력 영역 (우측 중앙) | 차량번호 입력창, 차종 선택(승용·트럭·이륜), 입차 등록·출차·검색 버튼, 입력창 아래 안내 문구(오류는 빨간색, 배정 공간·출차 요금 등 처리 결과는 초록색) |
| 최근 입출차 (우측 하단) | 최근 입차·출차 기록 최대 5건 (차량번호, 차종, 시각, 출차 요금) |

## 2. 기능적 요구사항 FR (Functional Requirement)

| ID    | 기능                  | 상세 요구사항                                                                                                                                                        |
| ----- | --------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| FR-01 | 차량 입차             | 차량번호와 차종을 입력받아 유효성을 검사하고, 현재 주차 중인 차량번호와 중복되지 않는 경우 입차를 등록한다. 차량번호, 차종, 입차 시각, 배정 공간을 관리한다.         |
| FR-02 | 공간 자동 배정        | 차종에 관계없이 이용 가능한 빈 공간을 식별자 순서에 따라 자동으로 배정한다. 빈 공간이 없으면(만차) 입차를 거부한다.                                                  |
| FR-03 | 차량 출차             | 차량번호 입력을 통해 출차를 요청한다. 차량이 존재하면 요금을 계산하고 기록을 저장한 후 공간을 비운다. 등록되지 않은 차량의 출차는 거부한다.                          |
| FR-04 | 주차장 시각화         | Graphics2D로 A~D 구역 40개 주차 공간, 차로, 입·출구, 화단 등을 탑다운 방식으로 렌더링한다. 차종별 도트 스프라이트(승용차·트럭·이륜차)로 점유 공간을 표시하고, 빈 공간은 초록 점으로 구분한다. |
| FR-05 | 입차 애니메이션       | 입차 성공 시 차량이 입구에서 배정 공간까지 이동한다. 이동 경로는 점선으로, 도착 공간은 테두리 강조 효과로 표시한다.                                                  |
| FR-06 | 출차 애니메이션       | 출차 성공 시 차량이 기존 주차 공간에서 출구까지 이동하고 애니메이션 종료 후 차량 그림을 제거한다.                                                                    |
| FR-07 | 주차 요금             | 입차 시각과 출차 시각의 차이를 기준으로 최초 30분 1,000원, 이후 10분당 500원(10분 미만 올림)으로 계산한다. 모든 차종에 동일한 요금 정책을 적용한다(2.4). 출차 시 이용 시간과 최종 요금을 표시한다.          |
| FR-08 | 차량 검색             | 사이드바 입력창에 차량번호를 입력하고 검색 버튼을 누르면 현재 주차 중인 차량과 해당 공간을 찾아 주차장 맵에서 강조하고 상세 말풍선을 표시한다. 검색 결과가 없으면 사용자에게 안내한다. |
| FR-09 | 차량 상세 조회        | 주차된 차량을 클릭하면 번호판, 입차 시각, 경과 시간, 예상 요금을 말풍선으로 표시한다. 말풍선에서 해당 차량의 출차를 요청할 수 있다.                                  |
| FR-10 | 주차 현황             | 전체 공간 수, 사용 중인 공간 수, 빈 공간 수 및 점유율을 사이드바에 표시한다. 입·출차에 따라 갱신한다. |
| FR-11 | 최근 입·출차 기록 | 프론트엔드는 `getSlots()`에서 현재 주차 중인 차량의 입차 기록을, `getHistory()`에서 출차가 완료된 차량의 입차 및 출차 기록을 가져와 최신순으로 최대 5건을 사이드바에 표시한다. |
| FR-12 | 기록 저장 및 복원     | 완료된 출차 기록(차량번호, 입차 시각, 출차 시각, 요금 등)과 현재 주차 상태(공간 식별자, 차량번호, 차종, 입차 시각)를 입·출차가 일어날 때마다 파일에 저장한다. 프로그램 재실행 시 주차 상태를 복원하고 완료된 기록을 조회할 수 있어야 한다. |
| FR-13 | 오류 안내             | 입력 형식 오류, 중복 입차, 만차, 미등록 차량 출차 등의 상황을 사용자에게 안내한다. 실패한 요청은 정상적인 주차 상태를 변경하지 않는다. |

### 2.1 입차 처리

1. 사용자가 차량번호와 차종을 입력하여 입차를 요청한다.
2. 프론트엔드는 차량번호 형식과 차종 선택 여부를 확인하고 `ParkingService.enter(plate, type)`을 호출한다.
3. 백엔드는 입력값, 차량번호 중복 여부 및 빈 공간의 존재 여부를 검사한다.
4. 주차 공간 배정 규칙에 따라 빈 공간을 배정하고 차종에 맞는 차량 객체를 생성하여 입차 시각을 기록한다.
5. 변경된 주차 상태를 파일에 저장하고 배정된 공간의 `SlotInfo`를 반환한다.
6. 프론트엔드는 반환된 `slotId`의 화면 좌표까지 차량 이동 애니메이션을 실행하고, 종료 후 주차 현황을 갱신한다.
7. 실패한 경우 `ParkingException`을 처리하여 안내 메시지를 표시하며 애니메이션을 실행하지 않는다.

### 2.2 출차 처리

1. 사용자가 차량번호를 입력하거나 주차된 차량의 말풍선에서 출차를 요청한다.
2. 프론트엔드는 `ParkingService.exit(plate)`를 호출한다.
3. 백엔드는 해당 차량을 검색하고 입차 시각과 출차 시각을 기준으로 이용 시간 및 최종 요금을 계산한다.
4. 출차 기록과 공간 해제 후의 주차 상태를 파일에 저장한다. 저장이 정상적으로 완료되면 공간 해제를 확정하고 `Receipt`를 반환한다.
5. 프론트엔드는 반환된 공간 번호(`slotId`)와 차종(`type`)을 이용해 애니메이션이 끝날 때까지 차량을 임시로 그리며 출차 애니메이션을 실행하고, 이용 시간과 최종 요금을 표시한다.
6. 애니메이션 종료 후 차량 그림을 제거하고 주차 현황 및 최근 기록을 갱신한다.
7. 미등록 차량 등 처리 실패 시 오류를 안내하고 출차 애니메이션을 실행하지 않는다.

### 2.3 차량 검색 및 상세 조회

차량번호 검색 시 `findByPlate(plate)`를 호출하여 검색된 차량의 주차 공간을 확인한다. 차량 그림을 클릭한 경우 해당 공간의 차량 정보를 조회하여 말풍선을 표시한다. 예상 요금은 백엔드에서 계산한 조회 시점의 요금으로 표시하고, 말풍선에서 출차를 요청하면 일반 출차 기능과 동일한 절차를 수행한다.

### 2.4 주차 요금 계산 규칙

요금은 기본요금과 기본시간 초과분에 대한 추가요금으로 구성하며, 모든 차종에 동일한 정책을 적용한다. 예상 요금과 최종 요금은 동일한 요금 계산 클래스(`FeeCalculator`)를 이용하되, 각각 조회 시각과 실제 출차 시각을 기준으로 계산한다.

| 항목 | 규칙 |
| --- | --- |
| 기본요금 | 최초 30분까지 1,000원 |
| 추가요금 | 30분 초과 시 10분마다 500원 (10분 미만은 올림) |
| 시간 기준 | 분 단위로 계산하며 초는 버림 |
| 적용 차종 | 전 차종 동일 |

요금 계산식: 주차 시간이 `m`분일 때, `m ≤ 30`이면 1,000원, `m > 30`이면 `1,000 + ⌈(m − 30) / 10⌉ × 500`원

| 주차 시간 | 요금 |
| --- | --- |
| 0~30분 | 1,000원 |
| 31~40분 | 1,500원 |
| 60분 | 2,500원 |
| 120분 | 5,500원 |

현재 시각은 `LocalDateTime.now()`를 직접 호출하지 않고, `ParkingServiceImpl`이 생성자로 주입받은 `java.time.Clock`을 기준으로 구한다. 이를 통해 테스트 및 시연 시 시각을 조정하여 요금 계산을 검증할 수 있다.

### 2.5 주차 공간 배정 규칙

모든 주차 공간은 일반 주차 공간으로, 차종에 관계없이 동일한 규칙으로 배정한다.

- 승용차, 트럭, 이륜차 모두 빈 주차 공간 중 하나에 배정한다.
- 빈 공간이 여러 개 존재하면 주차 공간 식별자 순서(A-01 → D-10)에 따라 가장 앞선 공간을 배정한다.
- 빈 공간이 존재하지 않으면(만차) 입차를 거부한다.

## 3. 비기능적 요구사항 NFR (Non-Functional Requirement)

| ID     | 항목          | 요구사항                                                                                                                                                                                                |
| ------ | ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| NFR-01 | 사용성        | 입·출차, 검색, 상세 조회를 GUI에서 수행할 수 있으며 점유 공간과 빈 공간을 직관적으로 구별할 수 있어야 한다.                                                                                             |
| NFR-02 | 데이터 일관성 | 하나의 주차 공간에는 최대 한 대의 차량만 존재하며, 동일 차량번호는 현재 주차 목록에 중복 등록될 수 없다. 모든 주차 공간은 고유한 식별자를 가지며, 주차 공간 배정 규칙(2.5)을 준수해야 한다. |
| NFR-03 | 응답성        | Swing Timer를 이용하여 애니메이션을 처리하며 화면 갱신을 장시간 차단하지 않도록 한다.                                                                                                                   |
| NFR-04 | 모듈화        | GUI, 차량 및 공간 관리, 요금 계산, 파일 저장 기능을 분리하고 각 클래스는 담당 기능에 집중하도록 설계한다.                                                                                               |
| NFR-05 | 캡슐화        | 프론트엔드는 ParkingService와 조회용 데이터만 사용하며 백엔드의 Vehicle, ParkingSlot 내부 상태를 직접 변경하지 않는다.                                                                                  |
| NFR-06 | 데이터 보존   | 완료된 출차 기록과 현재 주차 상태는 입·출차 시마다 저장되어, 프로그램이 비정상 종료되더라도 마지막 입·출차 시점의 상태로 복원할 수 있어야 한다. |
| NFR-07 | 개발 및 협업  | 외부 UI 라이브러리 없이 구현하며, 공유 인터페이스와 데이터 규격의 변경 사항을 GitHub에서 관리한다.                                                                                                      |

## 4. 데이터 규격

아래 필드명과 자료형은 공용 인터페이스 구현을 위한 1차 설계안이다. `SlotInfo`, `Receipt`는 내부 차량 객체를 전달하지 않는 조회용 데이터로 정의한다.

### 4.1 차량 유형 (VehicleType)

| 값           | 의미        |
| ------------ | ----------- |
| CAR          | 일반 승용차 |
| TRUCK        | 트럭        |
| MOTORCYCLE   | 이륜차      |

`VehicleType`은 enum으로 관리하며 프론트엔드는 차종별 스프라이트를 선택할 때 해당 값을 사용한다.

### 4.2 차량 및 주차 공간 (백엔드 내부 데이터)

| 클래스      | 필드      | 자료형        | 설명                                         |
| ----------- | --------- | ------------- | -------------------------------------------- |
| Vehicle     | plate     | String        | 현재 주차 중인 차량 사이에서 유일한 차량번호 |
| Vehicle     | entryTime | LocalDateTime | 입차 처리 시 기록한 시각                     |
| ParkingSlot | slotId    | String        | 고유한 주차 공간 식별자 (A-01 ~ D-10)         |
| ParkingSlot | vehicle   | Vehicle       | 배정된 차량 객체, 빈 공간인 경우 null        |

Vehicle을 추상 클래스로 정의하고 Car, Motorcycle, Truck을 하위 클래스로 구성한다.

각 하위 클래스는 `getType()`과 `getDisplayName()`을 재정의하여 자신의 차량 유형과 차종 이름을 반환한다.

| 하위 클래스 | getType() 반환값 | getDisplayName() 반환값 |
| --- | --- | --- |
| Car | VehicleType.CAR | 승용차 |
| Truck | VehicleType.TRUCK | 트럭 |
| Motorcycle | VehicleType.MOTORCYCLE | 이륜차 |

차량의 배정 공간은 ParkingSlot의 차량 참조를 기준으로 관리한다.

### 4.3 주차 공간 조회 데이터 (SlotInfo)

| 필드           | 자료형        | 설명                                           |
| -------------- | ------------- | ---------------------------------------------- |
| slotId         | String        | 고유한 주차 공간 식별자                        |
| occupied       | boolean       | 공간의 점유 여부                               |
| plate          | String        | 주차 중인 차량번호, 빈 공간이면 null           |
| type           | VehicleType   | 차종, 빈 공간이면 null                         |
| entryTime      | LocalDateTime | 입차 시각, 빈 공간이면 null                    |
| elapsedMinutes | Long          | 조회 시점 기준 경과 시간(분), 빈 공간이면 null |
| estimatedFee   | Long          | 조회 시점 기준 예상 요금(원), 빈 공간이면 null |

`SlotInfo`는 특정 조회 시점의 공간 상태를 나타내며, 내부 `ParkingSlot` 및 `Vehicle` 참조를 노출하지 않는다. `elapsedMinutes`와 `estimatedFee`는 제안서의 말풍선 기능을 별도 인터페이스 추가 없이 구현하기 위한 필드 제안이다. 프론트엔드는 상세 정보를 갱신할 때 `findByPlate()`를 다시 호출한다.

### 4.4 출차 결과 및 기록 (Receipt)

| 필드            | 자료형        | 설명                                |
| --------------- | ------------- | ----------------------------------- |
| plate           | String        | 출차한 차량번호                     |
| type            | VehicleType   | 출차 차량의 유형                    |
| slotId          | String        | 출차 전 차량이 위치했던 공간 식별자 |
| entryTime       | LocalDateTime | 입차 시각                           |
| exitTime        | LocalDateTime | 출차 시각                           |
| durationMinutes | long          | 총 주차 시간(분)                    |
| fee             | long          | 확정된 주차 요금(원)                |

출차 후에는 해당 공간이 비워지므로 출차 애니메이션에 필요한 공간 번호와 차종을 `Receipt`에 포함한다. `Receipt`는 출차 결과 표시와 완료 기록 조회에 공통으로 사용한다. 시간은 음수일 수 없으며 출차 시각은 입차 시각보다 이전일 수 없다.

### 4.5 기록 파일 형식

완료된 출차 기록과 현재 주차 상태는 각각 UTF-8 CSV 파일에 저장한다. 두 파일 모두 프로그램 종료 시가 아니라 입·출차가 일어날 때마다 저장하여, 비정상 종료 시에도 데이터가 유지되도록 한다.

**완료된 출차 기록 (`parking_history.csv`)**: 출차가 완료될 때마다 한 행씩 추가한다. 한 행은 한 건의 완료된 주차 기록을 의미하며, 입차 및 출차 시간은 연도, 월, 일, 시, 분, 초를 포함한 형식(예: 2026-11-24T10:30:00)으로 기록한다.

```csv
plate,type,slotId,entryTime,exitTime,durationMinutes,fee
12가3456,CAR,A-05,2026-11-24T10:00:00,2026-11-24T11:00:00,60,2500
```

**현재 주차 상태 (`parking_state.csv`)**: 입·출차가 일어날 때마다 현재 주차 중인 차량 전체로 파일을 덮어쓴다. 빈 공간은 기록하지 않는다.

```csv
slotId,plate,type,entryTime
A-01,12가3456,CAR,2026-11-24T10:00:00
B-03,34나7812,TRUCK,2026-11-24T10:15:00
```

프로그램 시작 시 `parking_state.csv`를 읽어 주차 상태를 복원하며, 복원된 차량의 경과 시간과 예상 요금은 기록된 입차 시각을 기준으로 계산한다. 파일이 없으면 빈 주차장으로 시작한다.

**저장 방식**: 두 파일은 같은 폴더에 임시 파일을 먼저 완성한 뒤 원본과 교체하는 방식으로 저장하여, 저장 도중 프로그램이 종료되어도 파일 내용이 반쯤 쓰인 상태로 남지 않도록 한다.

**출차 복구 파일 (`parking_exit.pending`)**: 출차는 두 파일(`parking_history.csv`, `parking_state.csv`)을 모두 바꿔야 하므로, 교체 전에 두 파일의 이전 내용을 복구 파일에 기록하고 두 파일 교체가 끝나면 복구 파일을 삭제한다. 프로그램 시작 시 복구 파일이 남아 있으면 출차 저장이 중간에 멈춘 것으로 보고 두 파일을 이전 상태로 되돌린다. 복구 파일에는 내용 손상 여부를 확인하기 위한 검증값(CRC32)을 함께 기록한다.

`getHistory()`는 출차가 완료된 차량의 기록을 반환한다.
최근 입·출차 기록은 현재 주차 중인 차량의 입차 기록과 출차가 완료된 차량의 입차 및 출차 기록을 합쳐 최신 시간순으로 최대 5건을 표시한다(FR-11).

## 5. 핵심 인터페이스 규약

### 5.1 ParkingService

최종 프로젝트 제안서의 공용 인터페이스를 사용한다. 프론트엔드는 아래 메서드를 통해서만 백엔드의 기능을 호출한다.

```java
import java.util.List;
import java.util.Optional;

public interface ParkingService {
    SlotInfo enter(String plate, VehicleType type) throws ParkingException;
    Receipt exit(String plate) throws ParkingException;
    List<SlotInfo> getSlots();
    Optional<SlotInfo> findByPlate(String plate);
    List<Receipt> getHistory();
}
```

| 메서드      | 입력        | 반환값 및 처리 규약                                                                                                                                           |
| ----------- | ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| enter | plate, type | 빈 공간을 식별자 순서에 따라 배정하고 SlotInfo를 반환한다. 잘못된 입력, 중복 입차, 이용 가능한 공간 부족 또는 저장 실패 시 ParkingException을 발생시킨다. |
| exit        | plate       | 출차를 완료하고 Receipt를 반환한다. 미등록 차량, 요금 계산 오류 또는 저장 실패 시 ParkingException을 발생시킨다.                                              |
| getSlots    | 없음        | 전체 40개 공간의 조회용 SlotInfo 목록을 반환한다. 빈 공간도 포함하며 A-01부터 D-10까지 식별자 순서로 정렬한다.                                                |
| findByPlate | plate       | 차량번호를 이용하여 현재 주차 중인 차량을 검색한다. 차량이 존재하면 주차 공간 및 차량 정보(SlotInfo)를 반환하고, 존재하지 않으면 Optional.empty()를 반환한다. |
| getHistory  | 없음        | 완료된 출차 기록의 Receipt 목록을 반환한다. 기록이 없으면 빈 목록을 반환한다. 최근 출차 시각순 정렬을 초기 규약으로 한다.                                     |

프론트엔드에서 전달받은 차량 및 주차 공간 정보를 수정하더라도 백엔드의 원본 데이터에는 영향을 주지 않도록 한다.
차량번호 입력 규칙은 다음과 같다.

- 허용 형식: 숫자 2~3자리 + 한글 1자 + 숫자 4자리 (예: `12가3456`, `123가 4567`)
- 프론트엔드는 정규식 `\d{2,3}[가-힣] ?\d{4}`로 형식만 검사하고, 형식 오류 시 백엔드를 호출하지 않고 입력창 아래에 안내 문구를 표시한다.
- 백엔드는 공백을 모두 제거한 값으로 차량번호를 저장·비교한다. (예: `12가 3456` → `12가3456`)

### 5.2 프론트엔드 및 백엔드 연동 구조

프론트엔드와 백엔드는 공용 인터페이스인 `ParkingService`를 통해 연결한다.

백엔드 개발이 완료되기 전에는 Mock(임시 구현체, `MockParkingService`)을 이용하여 프론트엔드 개발을 진행하였으며, 백엔드 완성 후 프로그램 시작점(`Main`)에서 실제 구현체로 교체하여 통합하였다. 구현체 교체는 `Main`의 생성 코드 한 줄만 바꾸면 되며, 프론트엔드 코드는 수정하지 않는다.

```java
Clock clock = Clock.systemDefaultZone();
ParkingServiceImpl service = new ParkingServiceImpl(clock);   // Mock 사용 시: new MockParkingService(clock)
ParkingFrame frame = new ParkingFrame(service);
frame.setVisible(true);
if (service.getStorageError() != null) { /* 저장 파일 오류 경고 창 표시 (8.1) */ }
```

`getStorageError()`는 시작 시 저장 파일 오류를 안내하기 위해 `ParkingServiceImpl`에만 둔 조회 메서드로, 공용 인터페이스(`ParkingService`)에는 포함하지 않는다. 시연 시에는 `Clock.offset()`으로 시각을 조정한 `Clock`을 주입하여 요금 변화를 확인할 수 있다.

### 5.3 상태 갱신 규칙

프론트엔드는 백엔드에서 전달받은 주차 상태를 기준으로 화면을 갱신한다.

- 입·출차가 정상 처리된 경우에만 애니메이션을 실행한다.
- 애니메이션 진행 중에는 입차·출차 버튼을 비활성화하여 추가 요청을 받지 않는다.
- 출차 시 백엔드의 공간은 `exit()` 호출 즉시 해제되지만, 프론트엔드는 `Receipt`의 `slotId`와 `type`으로 애니메이션이 끝날 때까지 차량을 임시로 그린다.
- 애니메이션 종료 후 `getSlots()`를 다시 호출하여 화면을 백엔드 상태와 동기화한다.
- 경과 시간과 예상 요금이 최신 상태로 보이도록, 애니메이션 중이 아닐 때 30초마다 `getSlots()`와 `getHistory()`를 다시 호출하여 화면을 갱신한다.

### 5.4 차량 이동 경로

이동 경로는 백엔드와 무관한 프론트엔드 내부 사항으로, 공간 식별자를 기준으로 `LotPanel`에서 계산한다.

- 입차: 입구(1차로 좌측) → 좌측 통로 → 해당 구역 차로(A·B 구역은 1차로, C·D 구역은 2차로) → 배정 공간
- 출차: 주차 공간 → 해당 구역 차로 → 좌측 통로 → 출구(2차로 좌측)
- 이동 경로는 점선으로, 도착 공간은 테두리 강조 효과로 표시한다.

## 6. UML Use Case Diagram

주차장 관리 프로그램을 직접 조작하는 사용자를 액터로 정의한다. 입차에는 공간 자동 배정, 출차에는 요금 계산 및 기록 저장이 포함된다. 아래는 GitHub에서 확인할 수 있도록 Mermaid로 표현한 유스케이스 다이어그램이다.

```mermaid
flowchart LR
    User["사용자<br/>"]
    subgraph System["ParkingSystem"]
        direction TB
        UC1([차량 입차])
        UC2([공간 자동 배정])
        UC3([차량 출차])
        UC4([최종 요금 계산])
        UC5([주차장 및 현황 조회])
        UC6([차량 검색])
        UC7([차량 상세 조회])
        UC8([예상 요금 조회])
        UC9([출차 기록 저장])
        UC10([최근 입출차 기록 조회])
        UC1 -.->|«include»| UC2
        UC3 -.->|«include»| UC4
        UC3 -.->|«include»| UC9
        UC7 -.->|«include»| UC8
    end
    User --- UC1
    User --- UC3
    User --- UC5
    User --- UC6
    User --- UC7
    User --- UC10
```

### 6.1 주요 유스케이스 명세

| 항목      | UC-01 차량 입차                                                      | UC-02 차량 출차                                              | UC-03 차량 상세 조회                    |
| --------- | -------------------------------------------------------------------- | ------------------------------------------------------------ | --------------------------------------- |
| 액터      | 사용자                                                               | 사용자                                                       | 사용자                                  |
| 시작 조건 | 입차 버튼 선택                                                       | 차량번호 입력 또는 말풍선 출차 버튼 선택                     | 주차 차량 클릭 또는 차량번호 검색       |
| 사전 조건 | 프로그램 실행 상태                                                   | 프로그램 실행 상태                                           | 프로그램 실행 상태                      |
| 정상 흐름 | 검증 → 빈 공간 확인 → 공간 배정 → 등록 → 이동 및 현황 갱신           | 검색 → 요금 계산 → 기록 저장 → 공간 해제 → 이동 및 결과 표시 | 차량 조회 → 경과 시간 및 예상 요금 표시 |
| 예외 흐름 | 입력 오류, 중복, 만차 안내                                           | 미등록 차량, 계산 또는 저장 오류 안내                        | 대상 없음 안내                          |
| 사후 조건 | 차량과 공간의 점유 상태 등록                                         | 공간 해제 및 완료 기록 저장                                  | 주차 상태 변경 없음                     |

## 7. UML Class Diagram

차량은 상속 구조로 표현하고, 프론트엔드 및 백엔드는 ParkingService를 통해 연동한다. 프론트엔드는 화면 단위(메인 창, 주차장, 사이드바)로 3개 클래스를 두며, 주차장 그리기에만 쓰이는 좌표 계산, 스프라이트, 애니메이션 기능은 별도 클래스로 나누지 않고 `LotPanel`의 private 메서드와 필드로 둔다.

```mermaid
---
config:
  class:
    hideEmptyMembersBox: true
    nodeSpacing: 80
    rankSpacing: 100
    diagramPadding: 30
  flowchart:
    nodeSpacing: 80
    rankSpacing: 100
---
classDiagram
    direction TB

    class ParkingFrame {
        -ParkingService service
        -LotPanel lotPanel
        -SidebarPanel sidebar
        +ParkingFrame(ParkingService service)
        +handleEnter(String plate, VehicleType type) void
        +handleExit(String plate) void
        +handleSearch(String plate) void
        +refreshAll() void
    }
    class LotPanel {
        -List~SlotInfo~ slots
        -Map~String, Rectangle~ slotBounds
        -Map~String, BufferedImage~ spriteCache
        -Timer animationTimer
        -List~Point~ animationPath
        -String selectedSlotId
        -SlotInfo detailInfo
        +LotPanel(Consumer~String~ onVehicleClick, Consumer~String~ onExitRequest)
        +updateSlots(List~SlotInfo~ slots) void
        +highlight(String slotId) void
        +showDetail(SlotInfo info) void
        +playEnter(String slotId, VehicleType type, Runnable onFinish) void
        +playExit(String slotId, VehicleType type, Runnable onFinish) void
        +isAnimating() boolean
        +getDetailPlate() String
        ~iconFor(VehicleType type)$ BufferedImage
        #paintComponent(Graphics g) void
        -findSlotAt(Point p) String
        -getEntryPath(String slotId) List~Point~
        -getExitPath(String slotId) List~Point~
        -getSprite(VehicleType type, String slotId) BufferedImage
    }
    class SidebarPanel {
        -JTextField plateField
        -VehicleType selectedType
        -JButton enterButton
        -JButton exitButton
        -JButton searchButton
        +SidebarPanel(BiConsumer~String, VehicleType~ onEnter, Consumer~String~ onExit, Consumer~String~ onSearch)
        +updateSummary(List~SlotInfo~ slots) void
        +updateRecentLogs(List~SlotInfo~ slots, List~Receipt~ history) void
        +isValidPlate(String plate) boolean
        +showInputError(String message) void
        +showNotice(String message) void
        +setInputEnabled(boolean enabled) void
    }

        class ParkingService {
        <<interface>>
        +enter(String plate, VehicleType type) SlotInfo
        +exit(String plate) Receipt
        +getSlots() List~SlotInfo~
        +findByPlate(String plate) Optional~SlotInfo~
        +getHistory() List~Receipt~
    }

    class MockParkingService {
        -Clock clock
        +MockParkingService(Clock clock)
    }

    class Main {
        +main(String[] args)$ void
    }

    class ParkingServiceImpl {
        -List~ParkingSlot~ slots
        -List~Receipt~ history
        -FeeCalculator feeCalculator
        -HistoryRepository repository
        -Clock clock
        -boolean storageAvailable
        -String storageError
        +ParkingServiceImpl(Clock clock)
        +ParkingServiceImpl(Clock clock, Path directory)
        +getStorageError() String
        +enter(String plate, VehicleType type) SlotInfo
        +exit(String plate) Receipt
        +getSlots() List~SlotInfo~
        +findByPlate(String plate) Optional~SlotInfo~
        +getHistory() List~Receipt~
    }

    class ParkingSlot {
        -String slotId
        -Vehicle vehicle
        +ParkingSlot(String slotId)
        +getSlotId() String
        +getVehicle() Vehicle
        +isOccupied() boolean
        +assignVehicle(Vehicle vehicle) void
        +releaseVehicle() void
    }

    class Vehicle {
        <<abstract>>
        -String plate
        -LocalDateTime entryTime
        #Vehicle(String plate, LocalDateTime entryTime)
        +getPlate() String
        +getEntryTime() LocalDateTime
        +getType() VehicleType*
        +getDisplayName() String*
    }

    class Car {
        +Car(String plate, LocalDateTime entryTime)
        +getType() VehicleType
        +getDisplayName() String
    }

    class Motorcycle {
        +Motorcycle(String plate, LocalDateTime entryTime)
        +getType() VehicleType
        +getDisplayName() String
    }

    class Truck {
        +Truck(String plate, LocalDateTime entryTime)
        +getType() VehicleType
        +getDisplayName() String
    }

    class VehicleType {
        <<enumeration>>
        CAR
        TRUCK
        MOTORCYCLE
    }

    class SlotInfo {
        -String slotId
        -boolean occupied
        -String plate
        -VehicleType type
        -LocalDateTime entryTime
        -Long elapsedMinutes
        -Long estimatedFee
        +getSlotId() String
        +isOccupied() boolean
        +getPlate() String
        +getType() VehicleType
        +getEntryTime() LocalDateTime
        +getElapsedMinutes() Long
        +getEstimatedFee() Long
    }

    class Receipt {
        -String plate
        -VehicleType type
        -String slotId
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -long durationMinutes
        -long fee
        +getPlate() String
        +getType() VehicleType
        +getSlotId() String
        +getEntryTime() LocalDateTime
        +getExitTime() LocalDateTime
        +getDurationMinutes() long
        +getFee() long
    }

    class FeeCalculator {
        +calculateMinutes(LocalDateTime entryTime, LocalDateTime endTime) long
        +calculateFee(long durationMinutes) long
    }

    class HistoryRepository {
        -Path historyPath
        -Path statePath
        -Path journalPath
        +HistoryRepository(Path directory)
        +loadHistory() List~Receipt~
        +loadState(List~ParkingSlot~ slots) void
        +saveState(List~ParkingSlot~ slots) void
        +saveExit(Receipt receipt, List~ParkingSlot~ slots) void
        +recoverPendingExit() void
    }

    class ParkingException {
    +ParkingException(String message)
    +ParkingException(String message, Throwable cause)
}

    ParkingFrame *-- LotPanel
    ParkingFrame *-- SidebarPanel

    ParkingFrame --> ParkingService
    Main ..> ParkingServiceImpl
    Main ..> ParkingFrame
    ParkingService <|.. MockParkingService
    ParkingService <|.. ParkingServiceImpl

    ParkingService ..> SlotInfo
    ParkingService ..> Receipt
    ParkingService ..> VehicleType
    ParkingService ..> ParkingException

        ParkingServiceImpl "1" *-- "40" ParkingSlot
    ParkingServiceImpl --> FeeCalculator
    ParkingServiceImpl --> HistoryRepository

    ParkingSlot "1" --> "0..1" Vehicle

    Vehicle <|-- Car
    Vehicle <|-- Motorcycle
    Vehicle <|-- Truck

    Vehicle ..> VehicleType

    HistoryRepository ..> Receipt
    HistoryRepository ..> ParkingSlot
    ParkingServiceImpl ..> SlotInfo
    ParkingServiceImpl ..> Receipt
    LotPanel ..> SlotInfo
    SidebarPanel ..> SlotInfo
    SidebarPanel ..> Receipt
    LotPanel ..> VehicleType
```

### 7.1 주요 클래스의 역할

| 클래스                 | 역할                                                                      |
| ---------------------- | ------------------------------------------------------------------------- |
| ParkingFrame           | 메인 창, 패널 배치, ParkingService 주입 및 호출, 결과 및 오류 표시        |
| LotPanel               | Graphics2D 기반 주차장 렌더링, 공간 식별자와 화면 좌표 매핑, 입·출차 이동 경로 계산, 차종별 도트 스프라이트 생성, Swing Timer 기반 이동 애니메이션, 차량 클릭 처리 및 상세 말풍선 표시 |
| SidebarPanel           | 실시간 현황, 입력 영역(입차·출차·검색) 및 입력 형식 검증, 오류 및 처리 결과 안내, 최근 입출차 기록 표시 |
| ParkingService | 프론트엔드와 백엔드 사이의 공용 인터페이스 |
| ParkingServiceImpl | 입·출차, 빈 공간 자동 배정, 중복 검사, 차량 검색, 현황 및 기록 조회 처리. Clock을 이용한 현재 시각 관리, 시작 시 저장 파일 오류 조회(`getStorageError()`) |
| MockParkingService | 실제 백엔드 완성 전 동일 인터페이스를 이용한 화면 검증 (샘플 차량 포함, 파일 저장 없음) |
| Main | 프로그램 시작점. ParkingServiceImpl을 생성하여 ParkingFrame에 주입하고 저장 파일 오류를 안내 |
| Vehicle | 차량번호와 입차 시각 등 차량의 공통 정보 관리 |
| Car, Truck, Motorcycle | Vehicle을 상속받으며 각 차량의 유형과 차종 이름을 반환 |
| VehicleType | 승용차, 트럭, 이륜차를 구분하는 enum |
| ParkingSlot | 개별 주차 공간의 식별자 및 차량 배정 상태 관리 |
| SlotInfo, Receipt | 주차 상태와 출차 결과를 프론트엔드에 전달하는 조회용 데이터 |
| FeeCalculator | 주차 시간 및 예상·최종 요금 계산 |
| HistoryRepository | 완료된 출차 기록과 현재 주차 상태의 파일 저장 및 불러오기, 미완료 출차 복구(`parking_exit.pending`) |
| ParkingException | 규칙 위반 및 입·출차 처리 오류 전달 |

## 8. 예외 처리 및 검증 기준

### 8.1 예외 처리

| 상황                              | 처리 방식                                                                             |
| --------------------------------- | ------------------------------------------------------------------------------------- |
| 빈 차량번호 또는 잘못된 입력      | 사용자 안내, 입·출차 미수행                                                           |
| 지원하지 않는 차종                | 입차 거부, 기존 상태 유지                                                             |
| 중복 입차                         | ParkingException 발생, 기존 차량 정보 유지                                            |
| 만차                              | ParkingException 발생, 신규 배정 없음                                                 |
| 미등록 차량 출차                  | ParkingException 발생, 기존 공간 상태 유지                                            |
| 차량 검색 결과 없음               | Optional.empty() 반환, 사용자 안내                                                    |
| 요금 계산 오류 | ParkingException 발생, 기존 차량 및 주차 상태 유지 |
| 파일 저장 실패 | 입·출차 실패로 처리하고 오류를 안내한다. 기존 차량 및 주차 상태를 유지하며 저장 파일의 복구를 시도한다. |
| 출차 기록 파일 없음 | 빈 출차 기록으로 시작 |
| 출차 기록 파일 읽기 실패 | 오류 안내 후 기존 파일 보호 및 추가 입·출차 제한 |
| 주차 상태 파일 없음 | 빈 주차장으로 시작 |
| 주차 상태 파일 읽기 실패 | 오류 안내 후 빈 주차장으로 시작하며, 기존 파일 보호를 위해 추가 입·출차를 제한한다. |
| 출차 저장 중 비정상 종료 | 다음 실행 시 `parking_exit.pending`을 이용해 두 파일을 출차 이전 상태로 되돌린 뒤 정상 시작 |
| 출차 복구 파일 손상 또는 복구 실패 | 원본 파일과 복구 파일을 보존하고 입·출차를 제한 |
| 시작 시 저장 파일 오류 안내 | `Main`이 `getStorageError()`로 오류를 확인하여 경고 창을 표시한다. 이후 입·출차 요청은 "저장 파일 오류로 입·출차가 제한되었습니다." 메시지의 `ParkingException`으로 거부된다. |

### 8.2 테스트 및 검증

백엔드 기능은 `backendtest` 패키지의 main 메서드 기반 테스트로 검증한다. 각 테스트는 항목별로 PASS를 출력하며, 하나라도 실패하면 `AssertionError`로 중단된다.

| 테스트 클래스 | 검증 항목 수 | 주요 검증 내용 |
| --- | --- | --- |
| VehicleTest | 3 | 차종별 `getType()`·`getDisplayName()` 반환값, 차량번호와 입차 시각 보관 |
| ParkingSlotTest | 6 | 초기 빈 상태, 차량 배정·해제, 중복 배정 및 null 차량 배정 방지, 해제 후 재배정 |
| FeeCalculatorTest | 13 | 0·29·30·31·40·41·60·120분 요금, 초 단위 버림, 날짜 변경, 음수 시간 및 역순 시각 거부 |
| ParkingServiceTest | 26 | 40개 공간 생성과 정렬, 차종별 입차와 자동 배정, 공백 제거, 검색, 경과 시간·예상 요금 갱신, 중복·잘못된 번호판·null 거부, 만차, 출차 요금, 공간 재배정, 기록 정렬, 실패 시 상태 유지 |
| HistoryRepositoryTest | 26 | 파일 없음 초기화, 입·출차 CSV 저장과 재실행 복원, 잘못된 CSV 거부와 원본 보호, 저장 실패 시 입·출차 거부와 상태 유지, 미완료 출차 복구, 복구 파일 손상 시 입·출차 제한 |

화면 기능은 백엔드 구현체를 연결한 상태에서 다음 시나리오로 확인한다.

| 시나리오 | 기대 결과 |
| --- | --- |
| 잘못된 형식의 번호판 입력 | 백엔드 호출 없이 입력창 아래에 빨간 안내 문구 표시 |
| 정상 입차 | 배정 공간 안내 후 입구에서 배정 공간까지 이동, 이동 중 입력 버튼 비활성화 |
| 중복 입차, 미등록 차량 출차, 만차 | 백엔드 예외 메시지를 빨간 안내 문구로 표시, 주차 상태 변화 없음 |
| 차량 검색 및 차량 클릭 | 해당 공간 강조 및 말풍선(번호판, 입차 시각, 경과 시간, 예상 요금) 표시 |
| 출차 (입력창 또는 말풍선) | 이용 시간과 요금 안내 후 출구까지 이동, 종료 후 공간이 빈 상태로 갱신 |
| 프로그램 재실행 | 주차 중이던 차량과 출차 기록이 그대로 복원 |

## 9. 팀원별 역할 분담

| 담당       | 이름           | 주요 개발 내용                                                                                                                                                                                                   |
| ---------- | -------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 프론트엔드 | 조현국         | GUI, Graphics2D 커스텀 렌더링, 차종별 도트 스프라이트, 사이드바 입력창(입차·출차·검색) 및 입력 형식 검증 안내, 입·출차 이동 애니메이션, 상세 말풍선, 현황·최근 기록 표시, 주차 공간 식별자와 화면 좌표 매핑, Mock 구현체를 통한 화면 검증 |
| 백엔드     | 박준후         | Vehicle 상속 구조, ParkingSlot 관리, 입·출차 및 빈 공간 자동 배정, 중복 검사, 요금 계산, 차량 검색, 주차 현황, 기록 저장, ParkingService 실제 구현체                                        |
| 공동       | 조현국, 박준후 | 요구사항 및 클래스 설계, 공유 데이터와 인터페이스 규격 정의, 주차 공간 식별자 및 배정 정책 협의, GitHub 기반 코드 통합, 기능 검증 및 오류 수정, 문서와 발표 준비                                                 |

## 10. 추후 협의 사항 및 변경 이력

### 10.1 추후 협의 사항

| 항목 | 현재 상태 |
| --- | --- |
| UML Class Diagram | 실제 구현 기준으로 필드와 메서드 반영 완료(v0.7). 이후 코드 변경 시 함께 갱신 |

### 10.2 변경 이력

| 버전 | 작성일     | 변경 내용                                                                                                                                                               |
| ---- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| v0.1 | 2026.11.24 | 최종 프로젝트 제안서 및 초기 UI 설계안을 바탕으로 기능적·비기능적 요구사항, 주차장 구성, 공간 배정 규칙, 데이터 규격, 공용 인터페이스, UML 및 검증 기준 최초 작성(초안) |
| v0.2 | 2026.11.24 | 전기차 및 전기차 충전 공간 관련 내용 전체 삭제(전 공간 일반 주차 공간으로 통일, `ElectricCar`·`ELECTRIC_CAR`·`SlotType` 제거), 화면 구성(1.4) 추가, FR-04 작성, FR-08·10·11 구체화, 차량번호 입력 규칙 확정(5.1), 상태 갱신 규칙 확정 및 이동 경로 추가(5.3·5.4), 프론트엔드 클래스 구조 반영(7장), 역할 분담 및 협의 사항 갱신 |
| v0.3 | 2026.11.27 | 프로젝트 개요 수정, 최근 입·출차 기록 조회 및 표시 방식 개선(FR-11, 4.5), 주차 공간 배정 규칙과 추후 협의 사항 간 불일치 수정, 확정된 협의 항목 제거 |
| v0.4 | 2026.11.27 | 요금 정책 확정 및 계산 예시 추가(2.4, FR-07), `Clock` 주입 방식 명시, 현재 주차 상태 저장·복원 확정 및 `parking_state.csv` 형식 추가(1.2, FR-12, NFR-06, 4.5, 8.1), 프론트엔드 클래스 필드·메서드 구체화(7장), 협의 사항 갱신 |
| v0.5 | 2026.11.27 | Vehicle 상속 구조 개선 및 데이터 규격 수정(4.2), CSV 요금 예시 수정(4.5), 백엔드 클래스의 주요 필드 및 메서드 구체화와 다중성 추가(7장), 주요 클래스 역할 및 파일 저장 예외 처리 보완 |
| v0.6 | 2026.11.30 | 핵심 기능 중심으로 범위 정리: 오늘 매출 표시 제외(1.4, FR-10), 프론트엔드 클래스를 6개에서 3개로 통합(`SlotLayout`·`SpriteFactory`·`AnimationController`를 `LotPanel`로 통합, 5.4·7장·7.1), 역할 분담 갱신 |
| v0.7 | 2026.12.04 | 구현 결과 반영: 실행 화면 갱신(1.4), 출차 복구 파일과 저장 방식 추가(4.5), Mock에서 실제 구현체로의 통합 방식과 `getStorageError()` 명시(5.2), 30초 자동 갱신 추가(5.3), 클래스 다이어그램을 실제 코드 기준으로 갱신 및 `Main` 추가(7장, 7.1), 저장 오류 처리 보완(8.1), 테스트 및 검증 항목 추가(8.2) |
