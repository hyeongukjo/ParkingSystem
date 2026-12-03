package frontend;

import api.ParkingException;
import api.ParkingService;
import api.Receipt;
import api.SlotInfo;
import api.VehicleType;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * 백엔드(ParkingServiceImpl) 완성 전에 화면을 개발·검증하기 위한 임시 구현체 (명세서 5.2).
 * ParkingService 규약(명세서 5.1)과 요금 규칙(명세서 2.4)을 그대로 따르지만,
 * 파일 저장은 하지 않고 메모리에서만 동작한다.
 */
public class MockParkingService implements ParkingService {

    private static final String ROWS = "ABCD";
    private static final int SLOTS_PER_ROW = 10;
    private static final String PLATE_PATTERN = "\\d{2,3}[가-힣]\\d{4}";

    /** Mock 내부에서만 쓰는 주차 차량 정보. */
    private record Parked(String plate, VehicleType type, LocalDateTime entryTime) { }

    private final Clock clock;
    private final Map<String, Parked> slots = new LinkedHashMap<>(); // 공간 ID → 차량 (빈 공간은 null)
    private final List<Receipt> history = new ArrayList<>();

    public MockParkingService(Clock clock) {
        this.clock = clock;
        for (int r = 0; r < ROWS.length(); r++) {
            for (int c = 1; c <= SLOTS_PER_ROW; c++) {
                slots.put(ROWS.charAt(r) + "-" + String.format("%02d", c), null);
            }
        }
        seedSampleData();
    }

    /** 화면 확인용 샘플 데이터: 약 70% 공간에 차량을 채우고 출차 기록 몇 건을 만든다. */
    private void seedSampleData() {
        Random random = new Random(11);
        LocalDateTime now = now();
        String hangul = "가나다라마거너더러머버서어저고노도로모보소오조구누두루무부수우주하허호";
        for (String slotId : slots.keySet()) {
            if (random.nextDouble() > 0.70) continue;
            double p = random.nextDouble();
            VehicleType type = p < 0.78 ? VehicleType.CAR : p < 0.90 ? VehicleType.TRUCK : VehicleType.MOTORCYCLE;
            String plate = (10 + random.nextInt(90)) + "" + hangul.charAt(random.nextInt(hangul.length()))
                    + (1000 + random.nextInt(9000));
            slots.put(slotId, new Parked(plate, type, now.minusMinutes(8 + random.nextInt(290))));
        }
        addSampleHistory("12가3456", VehicleType.CAR, "A-05", now.minusMinutes(75), now.minusMinutes(9));
        addSampleHistory("305도7713", VehicleType.TRUCK, "B-02", now.minusMinutes(160), now.minusMinutes(21));
        addSampleHistory("47러1290", VehicleType.MOTORCYCLE, "C-08", now.minusMinutes(50), now.minusMinutes(33));
    }

    private void addSampleHistory(String plate, VehicleType type, String slotId,
                                  LocalDateTime entry, LocalDateTime exit) {
        long minutes = Duration.between(entry, exit).toMinutes();
        history.add(new Receipt(plate, type, slotId, entry, exit, minutes, calculateFee(minutes)));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    private static String normalize(String plate) {
        return plate == null ? "" : plate.replaceAll("\\s", "");
    }

    /** 명세서 2.4: 최초 30분 1,000원, 이후 10분마다 500원(10분 미만 올림). */
    private static long calculateFee(long minutes) {
        if (minutes <= 30) return 1000;
        return 1000 + (long) Math.ceil((minutes - 30) / 10.0) * 500;
    }

    private SlotInfo toInfo(String slotId) {
        Parked p = slots.get(slotId);
        if (p == null) return SlotInfo.empty(slotId);
        long minutes = Math.max(0, Duration.between(p.entryTime(), now()).toMinutes());
        return new SlotInfo(slotId, p.plate(), p.type(), p.entryTime(), minutes, calculateFee(minutes));
    }

    private String findSlotOf(String plate) {
        for (Map.Entry<String, Parked> e : slots.entrySet()) {
            if (e.getValue() != null && e.getValue().plate().equals(plate)) return e.getKey();
        }
        return null;
    }

    @Override
    public SlotInfo enter(String plate, VehicleType type) throws ParkingException {
        String normalized = normalize(plate);
        if (!normalized.matches(PLATE_PATTERN) || type == null) {
            throw new ParkingException("차량번호 또는 차종이 올바르지 않습니다.");
        }
        if (findSlotOf(normalized) != null) {
            throw new ParkingException("이미 주차 중인 차량입니다: " + normalized);
        }
        for (Map.Entry<String, Parked> e : slots.entrySet()) { // 식별자 순서대로 첫 빈 공간 배정 (명세서 2.5)
            if (e.getValue() == null) {
                e.setValue(new Parked(normalized, type, now()));
                return toInfo(e.getKey());
            }
        }
        throw new ParkingException("빈 공간이 없습니다. (만차)");
    }

    @Override
    public Receipt exit(String plate) throws ParkingException {
        String normalized = normalize(plate);
        String slotId = findSlotOf(normalized);
        if (slotId == null) {
            throw new ParkingException("주차 중인 차량이 아닙니다: " + normalized);
        }
        Parked p = slots.get(slotId);
        LocalDateTime exitTime = now();
        long minutes = Math.max(0, Duration.between(p.entryTime(), exitTime).toMinutes());
        Receipt receipt = new Receipt(p.plate(), p.type(), slotId, p.entryTime(), exitTime,
                minutes, calculateFee(minutes));
        history.add(receipt);
        slots.put(slotId, null);
        return receipt;
    }

    @Override
    public List<SlotInfo> getSlots() {
        List<SlotInfo> result = new ArrayList<>();
        for (String slotId : slots.keySet()) result.add(toInfo(slotId));
        return result;
    }

    @Override
    public Optional<SlotInfo> findByPlate(String plate) {
        String slotId = findSlotOf(normalize(plate));
        return slotId == null ? Optional.empty() : Optional.of(toInfo(slotId));
    }

    @Override
    public List<Receipt> getHistory() {
        List<Receipt> result = new ArrayList<>(history);
        result.sort(Comparator.comparing(Receipt::getExitTime).reversed());
        return result;
    }
}
