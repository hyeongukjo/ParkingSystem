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

/** 주차장 전체의 입차, 출차 및 조회 기능을 관리한다. */
public class ParkingServiceImpl implements ParkingService {

    private final List<ParkingSlot> slots = new ArrayList<>();
    private final List<Receipt> history = new ArrayList<>();
    private final FeeCalculator feeCalculator = new FeeCalculator();
    private final Clock clock;
    private final HistoryRepository repository;
    private boolean storageAvailable;
    private String storageError;

    public ParkingServiceImpl(Clock clock) {
        this(clock, Path.of("."));
    }

    public ParkingServiceImpl(Clock clock, Path directory) {
        this.clock = Objects.requireNonNull(clock, "clock");
        repository = new HistoryRepository(directory);
        initializeSlots();
        restoreData();
    }

    // 미완료 출차를 복구한 후 두 CSV를 각각 읽는다.
    private void restoreData() {
        storageAvailable = true;
        try {
            repository.recoverPendingExit();
        } catch (IOException e) {
            blockStorage("미완료 출차 복구에 실패했습니다.");
            return;
        }

        try {
            history.addAll(repository.loadHistory());
        } catch (IOException e) {
            blockStorage("출차 기록 파일을 읽을 수 없습니다.");
        }
        try {
            repository.loadState(slots);
        } catch (IOException e) {
            blockStorage("주차 상태 파일을 읽을 수 없습니다.");
        }
    }

    private void blockStorage(String message) {
        storageAvailable = false;
        storageError = storageError == null ? message : storageError + "\n" + message;
    }

    // Main에서 시작 시 오류를 안내하기 위한 조회 메서드 (정상일 때 null)
    public String getStorageError() {
        return storageError;
    }

    private void ensureStorageAvailable() throws ParkingException {
        if (!storageAvailable) {
            throw new ParkingException("저장 파일 오류로 입·출차가 제한되었습니다.");
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    private void initializeSlots() {
        for (char zone = 'A'; zone <= 'D'; zone++) {
            for (int number = 1; number <= 10; number++) {
                String slotId = String.format(Locale.ROOT, "%c-%02d", zone, number);
                slots.add(new ParkingSlot(slotId));
            }
        }
    }

    private String normalizePlate(String plate) {
        return plate == null ? "" : plate.replaceAll("(?U)\\s+", "");
    }

    private boolean isValidPlate(String plate) {
        return plate.matches("[0-9]{2,3}[가-힣][0-9]{4}");
    }

    private Optional<ParkingSlot> findSlotByPlate(String plate) {
        for (ParkingSlot slot : slots) {
            if (slot.isOccupied() && slot.getVehicle().getPlate().equals(plate)) {
                return Optional.of(slot);
            }
        }
        return Optional.empty();
    }

    private Optional<ParkingSlot> findEmptySlot() {
        for (ParkingSlot slot : slots) {
            if (!slot.isOccupied()) {
                return Optional.of(slot);
            }
        }
        return Optional.empty();
    }

    private Vehicle createVehicle(String plate, VehicleType type, LocalDateTime entryTime) {
        return switch (type) {
            case CAR -> new Car(plate, entryTime);
            case TRUCK -> new Truck(plate, entryTime);
            case MOTORCYCLE -> new Motorcycle(plate, entryTime);
        };
    }

    private SlotInfo toSlotInfo(ParkingSlot slot, LocalDateTime now) {
        if (!slot.isOccupied()) {
            return SlotInfo.empty(slot.getSlotId());
        }
        Vehicle vehicle = slot.getVehicle();
        LocalDateTime entryTime = vehicle.getEntryTime();
        long elapsedMinutes = now.isBefore(entryTime) ? 0
                : feeCalculator.calculateMinutes(entryTime, now);
        long estimatedFee = feeCalculator.calculateFee(elapsedMinutes);
        return new SlotInfo(slot.getSlotId(), vehicle.getPlate(), vehicle.getType(),
                entryTime, elapsedMinutes, estimatedFee);
    }

    @Override
    public SlotInfo enter(String plate, VehicleType type) throws ParkingException {
        ensureStorageAvailable();
        String normalizedPlate = normalizePlate(plate);
        if (!isValidPlate(normalizedPlate)) {
            throw new ParkingException("차량번호 형식이 올바르지 않습니다.");
        }
        if (type == null) {
            throw new ParkingException("차종을 선택해 주세요.");
        }
        if (findSlotByPlate(normalizedPlate).isPresent()) {
            throw new ParkingException("이미 주차 중인 차량입니다.");
        }
        ParkingSlot slot = findEmptySlot().orElseThrow(
                () -> new ParkingException("주차장이 만차입니다."));
        LocalDateTime entryTime = now();
        Vehicle vehicle = createVehicle(normalizedPlate, type, entryTime);
        slot.assignVehicle(vehicle);
        try {
            repository.saveState(slots);
        } catch (IOException e) {
            slot.releaseVehicle();
            if (e.getSuppressed().length > 0) {
                blockStorage("주차 상태 저장 후 정리에 실패했습니다.");
            }
            throw new ParkingException("주차 상태 저장에 실패했습니다.", e);
        }
        return toSlotInfo(slot, entryTime);
    }

    @Override
    public Receipt exit(String plate) throws ParkingException {
        ensureStorageAvailable();
        String normalizedPlate = normalizePlate(plate);
        if (!isValidPlate(normalizedPlate)) {
            throw new ParkingException("차량번호 형식이 올바르지 않습니다.");
        }
        ParkingSlot slot = findSlotByPlate(normalizedPlate).orElseThrow(
                () -> new ParkingException("주차 중인 차량이 아닙니다."));
        Vehicle vehicle = slot.getVehicle();
        LocalDateTime exitTime = now();
        Receipt receipt;
        try {
            long minutes = feeCalculator.calculateMinutes(vehicle.getEntryTime(), exitTime);
            long fee = feeCalculator.calculateFee(minutes);
            receipt = new Receipt(vehicle.getPlate(), vehicle.getType(), slot.getSlotId(),
                    vehicle.getEntryTime(), exitTime, minutes, fee);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new ParkingException("주차 요금 계산에 실패했습니다.", e);
        }
        slot.releaseVehicle();
        try {
            repository.saveExit(receipt, slots);
        } catch (IOException e) {
            slot.assignVehicle(vehicle);
            if (e.getSuppressed().length > 0) {
                blockStorage("출차 파일 복구에 실패했습니다.");
            }
            throw new ParkingException("출차 기록 및 주차 상태 저장에 실패했습니다.", e);
        }
        history.add(receipt);
        return receipt;
    }

    @Override
    public List<SlotInfo> getSlots() {
        List<SlotInfo> result = new ArrayList<>();
        LocalDateTime now = now();
        for (ParkingSlot slot : slots) {
            result.add(toSlotInfo(slot, now));
        }
        return List.copyOf(result);
    }

    @Override
    public Optional<SlotInfo> findByPlate(String plate) {
        String normalizedPlate = normalizePlate(plate);
        if (!isValidPlate(normalizedPlate)) {
            return Optional.empty();
        }
        LocalDateTime now = now();
        return findSlotByPlate(normalizedPlate).map(slot -> toSlotInfo(slot, now));
    }

    @Override
    public List<Receipt> getHistory() {
        return history.stream().sorted(Comparator.comparing(Receipt::getExitTime).reversed())
                .toList();
    }
}
