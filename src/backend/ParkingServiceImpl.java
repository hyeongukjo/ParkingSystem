package backend;


import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
 * 주차장 전체의 입차, 출차 및 조회 기능을 관리하는 클래스
 */
public class ParkingServiceImpl implements ParkingService {

    private final List<ParkingSlot> slots = new ArrayList<>();
    private final List<Receipt> history = new ArrayList<>();
    private final FeeCalculator feeCalculator = new FeeCalculator();

    private final Clock clock;
    private final HistoryRepository repository;
    private boolean storageAvailable;

    public ParkingServiceImpl(Clock clock) {
        this(clock, Path.of("."));
    }

    public ParkingServiceImpl(Clock clock, Path directory) {
        this.clock = Objects.requireNonNull(clock, "clock");
        repository = new HistoryRepository(directory);

        initializeSlots();

        storageAvailable = repository.isFreshStorage();
    }

    // 현재 시각을 초 단위까지 반환
    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    // 파일 저장 가능 여부 확인
    private void ensureStorageAvailable() throws ParkingException {
        if (!storageAvailable) {
            throw new ParkingException(
                    "저장 파일을 확인해야 입·출차할 수 있습니다.");
        }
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
        return plate == null ? ""
                : plate.replaceAll("(?U)\\s+", "");
    }

    // 차량번호 형식 검사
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

    // 가장 앞에 있는 빈 주차 공간 검색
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

    // 내부 주차 공간을 조회용 데이터로 변환
    private SlotInfo toSlotInfo(ParkingSlot slot, LocalDateTime now) {

        if (!slot.isOccupied()) {
            return SlotInfo.empty(slot.getSlotId());
        }

        Vehicle vehicle = slot.getVehicle();
        LocalDateTime entryTime = vehicle.getEntryTime();

        long elapsedMinutes = now.isBefore(entryTime) ? 0
                : feeCalculator.calculateMinutes(entryTime, now);

        long estimatedFee =
                feeCalculator.calculateFee(elapsedMinutes);

        return new SlotInfo(slot.getSlotId(), vehicle.getPlate(),
                vehicle.getType(), entryTime,
                elapsedMinutes, estimatedFee);
    }

    // 차량 입차 처리
    @Override
    public SlotInfo enter(String plate, VehicleType type)
            throws ParkingException {

        ensureStorageAvailable();

        String normalizedPlate = normalizePlate(plate);

        if (!isValidPlate(normalizedPlate)) {
            throw new ParkingException(
                    "차량번호 형식이 올바르지 않습니다.");
        }

        if (type == null) {
            throw new ParkingException("차종을 선택해 주세요.");
        }

        if (findSlotByPlate(normalizedPlate).isPresent()) {
            throw new ParkingException(
                    "이미 주차 중인 차량입니다.");
        }

        ParkingSlot slot = findEmptySlot().orElseThrow(
                () -> new ParkingException("주차장이 만차입니다."));

        LocalDateTime entryTime = now();

        Vehicle vehicle = createVehicle(
                normalizedPlate, type, entryTime);

        slot.assignVehicle(vehicle);

        // 현재 주차 상태를 파일에 저장
        try {
            repository.saveState(slots);

        } catch (IOException e) {

            // 저장 실패 시 차량 배정을 취소
            slot.releaseVehicle();

            throw new ParkingException(
                    "주차 상태 저장에 실패했습니다.", e);
        }

        return toSlotInfo(slot, entryTime);
    }

    // 차량 출차 처리
    @Override
    public Receipt exit(String plate) throws ParkingException {

        ensureStorageAvailable();

        String normalizedPlate = normalizePlate(plate);

        if (!isValidPlate(normalizedPlate)) {
            throw new ParkingException(
                    "차량번호 형식이 올바르지 않습니다.");
        }

        // 출차할 차량 검색
        ParkingSlot slot = findSlotByPlate(normalizedPlate)
                .orElseThrow(() -> new ParkingException(
                        "주차 중인 차량이 아닙니다."));

        Vehicle vehicle = slot.getVehicle();
        LocalDateTime exitTime = now();

        Receipt receipt;

        // 주차 시간 및 최종 요금 계산
        try {
            long minutes = feeCalculator.calculateMinutes(
                    vehicle.getEntryTime(), exitTime);

            long fee = feeCalculator.calculateFee(minutes);

            receipt = new Receipt(
                    vehicle.getPlate(),
                    vehicle.getType(),
                    slot.getSlotId(),
                    vehicle.getEntryTime(),
                    exitTime,
                    minutes,
                    fee);

        } catch (IllegalArgumentException | ArithmeticException e) {

            throw new ParkingException(
                    "주차 요금 계산에 실패했습니다.", e);
        }

     // 차량이 출차한 상태로 변경
        slot.releaseVehicle();

        try {
            repository.saveExit(receipt, slots);

        } catch (IOException e) {

            // 저장 실패 시 기존 차량을 다시 배정
            slot.assignVehicle(vehicle);

            // 추가적인 파일 복구 및 정리 오류가 있으면
            // 이후 입·출차를 제한하여 데이터 손상 방지
            if (e.getSuppressed().length > 0) {
                storageAvailable = false;
            }

            throw new ParkingException(
                    "출차 기록 및 주차 상태 저장에 실패했습니다.", e);
        }

        // 저장 성공 후 출차 기록 등록
        history.add(receipt);

        return receipt;
    }

    // 전체 주차 공간의 현재 상태 반환
    @Override
    public List<SlotInfo> getSlots() {

        List<SlotInfo> result = new ArrayList<>();
        LocalDateTime now = now();

        for (ParkingSlot slot : slots) {
            result.add(toSlotInfo(slot, now));
        }

        return List.copyOf(result);
    }

    // 차량번호 검색 및 상세 조회
    @Override
    public Optional<SlotInfo> findByPlate(String plate) {

        String normalizedPlate = normalizePlate(plate);

        if (!isValidPlate(normalizedPlate)) {
            return Optional.empty();
        }

        LocalDateTime now = now();

        return findSlotByPlate(normalizedPlate)
                .map(slot -> toSlotInfo(slot, now));
    }

    // 완료된 출차 기록을 최근 출차 시각순으로 반환
    @Override
    public List<Receipt> getHistory() {

        return history.stream()
                .sorted(Comparator.comparing(
                        Receipt::getExitTime).reversed())
                .toList();
    }
}

