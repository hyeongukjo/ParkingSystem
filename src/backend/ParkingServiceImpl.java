package backend;



import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import api.ParkingException;
import api.ParkingService;
import api.Receipt;
import api.SlotInfo;
import api.VehicleType;



/**
 * 주차장 전체의 입차 및 조회 기능을 관리하는 클래스
 */
public class ParkingServiceImpl implements ParkingService {

    private final List<ParkingSlot> slots = new ArrayList<>();
    private final List<Receipt> history = new ArrayList<>();
    private final FeeCalculator feeCalculator = new FeeCalculator();
    private final Clock clock;

    public ParkingServiceImpl(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        initializeSlots();
    }

    // 주차 공간 40개를 식별자 순서대로 생성
    private void initializeSlots() {
        for (char zone = 'A'; zone <= 'D'; zone++) {
            for (int number = 1; number <= 10; number++) {
                String slotId = String.format(
                        Locale.ROOT, "%c-%02d", zone, number);

                slots.add(new ParkingSlot(slotId));
            }
        }
    }

    // 차량번호에 포함된 공백 제거
    private String normalizePlate(String plate) {
        return plate == null ? "" : plate.replaceAll("(?U)\\s+", "");
    }

    // 공백을 제거한 차량번호의 형식 검사
    private boolean isValidPlate(String plate) {
        return plate.matches("[0-9]{2,3}[가-힣][0-9]{4}");
    }

    // 현재 주차 중인 차량의 공간 검색
    private Optional<ParkingSlot> findSlotByPlate(String plate) {
        for (ParkingSlot slot : slots) {
            if (slot.isOccupied()
                    && slot.getVehicle().getPlate().equals(plate)) {

                return Optional.of(slot);
            }
        }

        return Optional.empty();
    }

    // 식별자 순서상 가장 앞에 있는 빈 공간 검색
    private Optional<ParkingSlot> findEmptySlot() {
        for (ParkingSlot slot : slots) {
            if (!slot.isOccupied()) {
                return Optional.of(slot);
            }
        }

        return Optional.empty();
    }

    // 선택한 차종에 맞는 차량 객체 생성
    private Vehicle createVehicle(String plate, VehicleType type,
                                  LocalDateTime entryTime) {
        switch (type) {
        case CAR:
            return new Car(plate, entryTime);

        case TRUCK:
            return new Truck(plate, entryTime);

        case MOTORCYCLE:
            return new Motorcycle(plate, entryTime);

        default:
            throw new IllegalArgumentException(
                    "지원하지 않는 차종입니다.");
        }
    }

    // 내부 주차 공간을 프론트엔드 전달용 데이터로 변환
    private SlotInfo toSlotInfo(ParkingSlot slot, LocalDateTime now) {

        if (!slot.isOccupied()) {
            return SlotInfo.empty(slot.getSlotId());
        }

        Vehicle vehicle = slot.getVehicle();
        LocalDateTime entryTime = vehicle.getEntryTime();

        // 시스템 시각이 입차 시각보다 이전이면 조회 시간은 0분으로 표시
        long elapsedMinutes = now.isBefore(entryTime) ? 0
                : feeCalculator.calculateMinutes(entryTime, now);

        long estimatedFee = feeCalculator.calculateFee(elapsedMinutes);

        return new SlotInfo(slot.getSlotId(), vehicle.getPlate(),
                vehicle.getType(), entryTime, elapsedMinutes, estimatedFee);
    }

    // 차량 입차 처리 (현재는 메모리에만 저장)
    @Override
    public SlotInfo enter(String plate, VehicleType type)
            throws ParkingException {

        String normalizedPlate = normalizePlate(plate);

        // 차량번호 형식 검사
        if (!isValidPlate(normalizedPlate)) {
            throw new ParkingException(
                    "차량번호 형식이 올바르지 않습니다.");
        }

        // 차종 선택 여부 검사
        if (type == null) {
            throw new ParkingException("차종을 선택해 주세요.");
        }

        // 중복 입차 검사
        if (findSlotByPlate(normalizedPlate).isPresent()) {
            throw new ParkingException("이미 주차 중인 차량입니다.");
        }

        // 빈 공간 검색 및 만차 검사
        ParkingSlot slot = findEmptySlot().orElseThrow(
                () -> new ParkingException("주차장이 만차입니다."));

        // 현재 입차 시각 기록 및 차량 객체 생성
        LocalDateTime entryTime = LocalDateTime.now(clock);

        Vehicle vehicle = createVehicle(
                normalizedPlate, type, entryTime);

        // 차량을 주차 공간에 배정
        slot.assignVehicle(vehicle);

        // CSV 저장은 이후 단계에서 추가
        return toSlotInfo(slot, entryTime);
    }

    // 차량 출차 (7단계에서 구현)
    @Override
    public Receipt exit(String plate) throws ParkingException {
        throw new ParkingException(
                "출차 기능은 아직 구현되지 않았습니다.");
    }

    // 전체 주차 공간의 현재 상태 반환
    @Override
    public List<SlotInfo> getSlots() {
        List<SlotInfo> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(clock);

        for (ParkingSlot slot : slots) {
            result.add(toSlotInfo(slot, now));
        }

        return List.copyOf(result);
    }

    // 차량번호로 검색하여 상세 조회 정보 반환
    @Override
    public Optional<SlotInfo> findByPlate(String plate) {

        String normalizedPlate = normalizePlate(plate);

        if (!isValidPlate(normalizedPlate)) {
            return Optional.empty();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        return findSlotByPlate(normalizedPlate)
                .map(slot -> toSlotInfo(slot, now));
    }

    // 완료된 출차 기록 반환
    @Override
    public List<Receipt> getHistory() {
        return List.copyOf(history);
    }
}
