package api;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 특정 조회 시점의 주차 공간 상태를 전달하는 조회용 데이터 (명세서 4.3).
 * 내부 ParkingSlot, Vehicle 객체를 노출하지 않기 위해 값만 복사해서 담는다.
 * 모든 필드가 final이므로 프론트엔드가 받은 값을 바꿔도 백엔드 원본에는 영향이 없다.
 */
public final class SlotInfo {

    private final String slotId;
    private final boolean occupied;
    private final String plate;              // 빈 공간이면 null
    private final VehicleType type;          // 빈 공간이면 null
    private final LocalDateTime entryTime;   // 빈 공간이면 null
    private final Long elapsedMinutes;       // 조회 시점 기준 경과 시간(분), 빈 공간이면 null
    private final Long estimatedFee;         // 조회 시점 기준 예상 요금(원), 빈 공간이면 null

    /** 차량이 주차된 공간의 정보를 만든다. */
    public SlotInfo(String slotId, String plate, VehicleType type, LocalDateTime entryTime,
                    long elapsedMinutes, long estimatedFee) {
        this.slotId = Objects.requireNonNull(slotId, "slotId");
        this.occupied = true;
        this.plate = Objects.requireNonNull(plate, "plate");
        this.type = Objects.requireNonNull(type, "type");
        this.entryTime = Objects.requireNonNull(entryTime, "entryTime");
        this.elapsedMinutes = elapsedMinutes;
        this.estimatedFee = estimatedFee;
    }

    private SlotInfo(String slotId) {
        this.slotId = Objects.requireNonNull(slotId, "slotId");
        this.occupied = false;
        this.plate = null;
        this.type = null;
        this.entryTime = null;
        this.elapsedMinutes = null;
        this.estimatedFee = null;
    }

    /** 빈 공간의 정보를 만든다. */
    public static SlotInfo empty(String slotId) {
        return new SlotInfo(slotId);
    }

    public String getSlotId() { return slotId; }
    public boolean isOccupied() { return occupied; }
    public String getPlate() { return plate; }
    public VehicleType getType() { return type; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public Long getElapsedMinutes() { return elapsedMinutes; }
    public Long getEstimatedFee() { return estimatedFee; }

    @Override
    public String toString() {
        return occupied
                ? "SlotInfo[" + slotId + ", " + plate + ", " + type + ", " + elapsedMinutes + "분, " + estimatedFee + "원]"
                : "SlotInfo[" + slotId + ", 빈 공간]";
    }
}
