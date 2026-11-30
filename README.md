# ParkingSystem

소프트웨어 공학 기말 프로젝트 - Java 기반 2D 주차장 관리 시스템 (Java Swing)

주차장을 위에서 내려다보는 탑다운(Top-down) 화면으로 표현하고, 차량의 입차·출차 과정을 도트 그래픽 애니메이션으로 보여주는 주차장 관리 프로그램입니다. 외부 라이브러리 없이 Java Swing과 Graphics2D만으로 구현합니다.

![실행 화면](docs/demo.png)

## 팀원

| 이름 | GitHub | 담당 |
| --- | --- | --- |
| 조현국 | [hyeongukjo](https://github.com/hyeongukjo) | 프론트엔드 (GUI, Graphics2D 렌더링, 애니메이션) |
| 박준후 | [phu890](https://github.com/phu890) | 백엔드 (입·출차 처리, 요금 계산, 기록 저장) |

## 주요 기능

- **입차**: 차량번호와 차종(승용·트럭·이륜)을 입력하면 빈 공간을 A-01부터 순서대로 자동 배정하고, 차량이 입구에서 배정 공간까지 이동합니다.
- **출차**: 차량번호를 입력하거나 말풍선의 출차 버튼을 누르면 요금을 계산하고, 차량이 출구로 이동한 뒤 사라집니다.
- **차량 검색**: 차량번호로 주차 위치를 찾아 강조하고 상세 정보를 보여줍니다.
- **상세 조회**: 주차된 차량을 클릭하면 번호판, 입차 시각, 경과 시간, 예상 요금을 말풍선으로 보여줍니다.
- **주차 현황**: 점유율, 사용 중·빈 공간 수, 최근 입출차 기록 5건을 사이드바에 표시합니다.
- **기록 저장**: 출차 기록과 현재 주차 상태를 파일로 저장하여, 프로그램을 다시 실행해도 복원됩니다.
- **오류 안내**: 번호판 형식 오류, 중복 입차, 만차, 미등록 차량 출차를 안내합니다.

## 실행 방법

### 필요 환경

- Java 21 (JavaSE-21)
- Eclipse IDE for Java Developers

### 프로젝트 가져오기

1. Eclipse에서 `File > Import > Git > Projects from Git` 선택
2. `Clone URI`에 `https://github.com/hyeongukjo/ParkingSystem.git` 입력
3. 브랜치 `master` 선택 후 `Import existing Eclipse projects`로 가져오기
4. `Window > Preferences > General > Workspace`에서 Text file encoding을 `UTF-8`로 설정 (한글 깨짐 방지)

### 실행

`src/Main.java`를 우클릭하고 `Run As > Java Application`을 선택합니다.

> 현재는 백엔드 개발 중이라 `Main.java`가 임시 구현체인 `MockParkingService`(샘플 차량 포함)로 실행됩니다. 백엔드 완성 후 `ParkingServiceImpl`로 교체합니다.

## 사용 방법

| 하고 싶은 일 | 방법 |
| --- | --- |
| 입차 | 오른쪽 입력창에 차량번호 입력 → 차종 선택 → `입차 등록` (또는 Enter) |
| 출차 | 입력창에 차량번호 입력 → `출차`, 또는 주차된 차량 클릭 → 말풍선의 `출차 처리` |
| 차량 찾기 | 입력창에 차량번호 입력 → `검색` |
| 상세 정보 보기 | 주차장 맵에서 차량 클릭 (빈 곳을 클릭하면 닫힘) |

- 차량번호 형식: 숫자 2~3자리 + 한글 1자 + 숫자 4자리 (예: `12가3456`, `123가 4567`). 공백은 있어도 되고 없어도 됩니다.
- 차량이 이동하는 동안에는 입력 버튼이 잠시 비활성화됩니다.

### 요금 정책 (전 차종 동일)

| 주차 시간 | 요금 |
| --- | --- |
| 최초 30분까지 | 1,000원 |
| 30분 초과 | 10분마다 500원 추가 (10분 미만은 올림) |

예: 60분 2,500원, 2시간 5,500원

## 프로젝트 구조

```
src/
├─ Main.java              프로그램 시작점 (ParkingService 구현체를 화면에 연결)
├─ api/                   프론트엔드와 백엔드가 공유하는 인터페이스와 데이터
│   ├─ ParkingService     공용 인터페이스 (enter, exit, getSlots, findByPlate, getHistory)
│   ├─ SlotInfo           주차 공간 조회 데이터
│   ├─ Receipt            출차 결과 및 기록
│   ├─ VehicleType        차량 유형 (CAR, TRUCK, MOTORCYCLE)
│   └─ ParkingException   입·출차 오류
├─ frontend/              화면 (담당: 조현국)
│   ├─ ParkingFrame       메인 창, ParkingService 호출
│   ├─ LotPanel           주차장 맵, 도트 차량, 이동 애니메이션, 상세 말풍선
│   ├─ SidebarPanel       현황, 입력 영역, 최근 입출차 기록
│   └─ MockParkingService 백엔드 완성 전 화면 검증용 임시 구현체
└─ backend/               입·출차 처리, 요금 계산, 파일 저장 (담당: 박준후)
```

### 설계 구조

프론트엔드와 백엔드는 공용 인터페이스 `ParkingService` 하나로만 연결됩니다. 화면은 내부 차량 객체 대신 `SlotInfo`, `Receipt` 데이터만 받아서 그리므로, 백엔드 내부 상태를 직접 바꿀 수 없습니다. 백엔드 완성 전에는 같은 인터페이스를 구현한 `MockParkingService`로 화면을 먼저 개발합니다.

```mermaid
flowchart LR
    UI["frontend<br/>ParkingFrame · LotPanel · SidebarPanel"] -->|"enter / exit / getSlots<br/>findByPlate / getHistory"| API["api<br/>ParkingService"]
    API -->|"SlotInfo / Receipt<br/>ParkingException"| UI
    API -.->|구현| IMPL["backend<br/>ParkingServiceImpl"]
    API -.->|구현| MOCK["frontend<br/>MockParkingService"]
    IMPL --> FILE[("parking_history.csv<br/>parking_state.csv")]
```

## 데이터 파일

| 파일 | 내용 | 저장 시점 |
| --- | --- | --- |
| `parking_history.csv` | 출차 완료 기록 (차량번호, 차종, 공간, 입·출차 시각, 주차 시간, 요금) | 출차할 때마다 추가 |
| `parking_state.csv` | 현재 주차 중인 차량 (공간, 차량번호, 차종, 입차 시각) | 입·출차할 때마다 덮어쓰기 |

## 문서

- [프로젝트 제안서](Project_proposal/Project_proposal.md)
- [작업 명세서 (SRS)](Project_SRS_v0.6.md)
