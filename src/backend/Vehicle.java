package backend;


import java.time.LocalDateTime;
import api.VehicleType;


/**
 * 모든 차량의 공통 정보를 관리하는 추상 클래스
 */
public abstract class Vehicle {

    private final String plate;
    private final LocalDateTime entryTime;

    protected Vehicle(String plate, LocalDateTime entryTime) {
        this.plate = plate;
        this.entryTime = entryTime;
    }

    // 차량번호 반환
    public String getPlate() {
        return plate;
    }

    // 입차 시각 반환
    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    // 하위 클래스에서 차량 유형을 결정
    public abstract VehicleType getType();

    // 하위 클래스에서 차종 이름을 결정
    public abstract String getDisplayName();
}