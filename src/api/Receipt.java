package api;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 출차 결과이자 완료된 주차 기록 (명세서 4.4).
 * exit()의 반환값과 getHistory()의 목록 항목으로 함께 사용한다.
 * 출차 후에는 공간이 비워지므로, 출차 애니메이션에 필요한 slotId와 type을 포함한다.
 */
public final class Receipt {

    private final String plate;
    private final VehicleType type;
    private final String slotId;
    private final LocalDateTime entryTime;
    private final LocalDateTime exitTime;
    private final long durationMinutes;
    private final long fee;

    public Receipt(String plate, VehicleType type, String slotId,
                   LocalDateTime entryTime, LocalDateTime exitTime,
                   long durationMinutes, long fee) {
        this.plate = Objects.requireNonNull(plate, "plate");
        this.type = Objects.requireNonNull(type, "type");
        this.slotId = Objects.requireNonNull(slotId, "slotId");
        this.entryTime = Objects.requireNonNull(entryTime, "entryTime");
        this.exitTime = Objects.requireNonNull(exitTime, "exitTime");
        // 명세서 4.4: 시간은 음수일 수 없으며 출차 시각은 입차 시각보다 이전일 수 없다.
        if (exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("출차 시각이 입차 시각보다 이전입니다.");
        }
        if (durationMinutes < 0 || fee < 0) {
            throw new IllegalArgumentException("주차 시간과 요금은 음수일 수 없습니다.");
        }
        this.durationMinutes = durationMinutes;
        this.fee = fee;
    }

    public String getPlate() { return plate; }
    public VehicleType getType() { return type; }
    public String getSlotId() { return slotId; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public LocalDateTime getExitTime() { return exitTime; }
    public long getDurationMinutes() { return durationMinutes; }
    public long getFee() { return fee; }

    @Override
    public String toString() {
        return "Receipt[" + plate + ", " + type + ", " + slotId + ", " + durationMinutes + "분, " + fee + "원]";
    }
}
