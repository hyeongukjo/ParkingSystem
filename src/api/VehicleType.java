package api;

/**
 * 지원하는 차량 유형 (명세서 4.1).
 * 프론트엔드는 이 값으로 차종별 스프라이트를 선택하고,
 * 백엔드는 이 값으로 알맞은 Vehicle 하위 클래스를 생성한다.
 */
public enum VehicleType {
    CAR,        // 일반 승용차
    TRUCK,      // 트럭
    MOTORCYCLE  // 이륜차
}
