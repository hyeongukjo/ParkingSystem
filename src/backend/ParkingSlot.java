package backend;


/**
 * 개별 주차 공간과 해당 공간의 차량을 관리하는 클래스
 */
public class ParkingSlot {

    // 주차 공간의 고유 식별자
    private final String slotId;

    // 현재 주차 중인 차량
    private Vehicle vehicle;

    public ParkingSlot(String slotId) {
        this.slotId = slotId;
        this.vehicle = null;
    }

    // 주차 공간 식별자 반환
    public String getSlotId() {
        return slotId;
    }

    // 현재 주차 중인 차량 반환
    public Vehicle getVehicle() {
        return vehicle;
    }

    // 주차 공간의 점유 여부 확인
    public boolean isOccupied() {
        return vehicle != null;
    }

    // 빈 주차 공간에 차량 배정
    public void assignVehicle(Vehicle vehicle) {

        if (vehicle == null) {
            throw new IllegalArgumentException(
                    "차량 정보가 없습니다.");
        }

        if (isOccupied()) {
            throw new IllegalStateException(
                    "이미 사용 중인 주차 공간입니다.");
        }

        this.vehicle = vehicle;
    }

    // 주차 공간 해제
    public void releaseVehicle() {
        this.vehicle = null;
    }
}
