package backend;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;

import api.Receipt;
import api.VehicleType;

/** 주차 상태와 출차 기록의 CSV 저장, 복원 및 복구를 담당한다. */
public class HistoryRepository {

    private static final String STATE_HEADER = "slotId,plate,type,entryTime";
    private static final String HISTORY_HEADER =
            "plate,type,slotId,entryTime,exitTime,durationMinutes,fee";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    private static final String JOURNAL_HEADER = "PARKING_EXIT_V1";

    private final Path historyPath;
    private final Path statePath;
    private final Path journalPath;

    public HistoryRepository(Path directory) {
        Path base = directory.toAbsolutePath().normalize();
        historyPath = base.resolve("parking_history.csv");
        statePath = base.resolve("parking_state.csv");
        journalPath = base.resolve("parking_exit.pending");
    }

    // 파일이 없으면 빈 목록, 형식이 잘못되면 오류 반환
    private List<String> readRows(Path path, String header) throws IOException {
        if (Files.notExists(path)) {
            return List.of();
        }
        if (!Files.isRegularFile(path)) {
            throw new IOException("일반 파일이 아닙니다: " + path.getFileName());
        }
        List<String> rows = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (rows.isEmpty() || !header.equals(rows.get(0))) {
            throw new IOException("CSV 헤더 오류: " + path.getFileName());
        }
        return rows.subList(1, rows.size());
    }

    private boolean validPlate(String plate) {
        return plate.matches("[0-9]{2,3}[가-힣][0-9]{4}");
    }

    private boolean validSlotId(String slotId) {
        return slotId.matches("[A-D]-(0[1-9]|10)");
    }

    // 출차 기록 전체를 읽는다. 한 행이라도 잘못되면 전체 읽기를 실패 처리한다.
    public List<Receipt> loadHistory() throws IOException {
        List<Receipt> result = new ArrayList<>();
        List<String> rows = readRows(historyPath, HISTORY_HEADER);
        FeeCalculator calculator = new FeeCalculator();

        for (int i = 0; i < rows.size(); i++) {
            String[] fields = rows.get(i).split(",", -1);
            try {
                if (fields.length != 7 || !validPlate(fields[0])
                        || !validSlotId(fields[2])) {
                    throw new IllegalArgumentException("필드 형식 오류");
                }
                VehicleType type = VehicleType.valueOf(fields[1]);
                LocalDateTime entry = LocalDateTime.parse(fields[3], TIME_FORMAT);
                LocalDateTime exit = LocalDateTime.parse(fields[4], TIME_FORMAT);
                long minutes = Long.parseLong(fields[5]);
                long fee = Long.parseLong(fields[6]);

                if (minutes != calculator.calculateMinutes(entry, exit)
                        || fee != calculator.calculateFee(minutes)) {
                    throw new IllegalArgumentException("주차 시간 또는 요금 불일치");
                }
                result.add(new Receipt(fields[0], type, fields[2],
                        entry, exit, minutes, fee));
            } catch (RuntimeException e) {
                throw new IOException("출차 기록 CSV " + (i + 2) + "행 오류", e);
            }
        }
        return result;
    }

    // 전체 행을 검증한 다음에만 실제 주차 공간에 차량을 배정한다.
    public void loadState(List<ParkingSlot> slots) throws IOException {
        List<String> rows = readRows(statePath, STATE_HEADER);
        Map<String, Vehicle> loaded = new HashMap<>();
        Set<String> plates = new HashSet<>();
        Set<String> slotIds = new HashSet<>();
        for (ParkingSlot slot : slots) {
            slotIds.add(slot.getSlotId());
        }

        for (int i = 0; i < rows.size(); i++) {
            String[] fields = rows.get(i).split(",", -1);
            try {
                if (fields.length != 4 || !slotIds.contains(fields[0])
                        || !validPlate(fields[1])) {
                    throw new IllegalArgumentException("필드 형식 오류");
                }
                if (loaded.containsKey(fields[0]) || !plates.add(fields[1])) {
                    throw new IllegalArgumentException("공간 또는 차량번호 중복");
                }
                VehicleType type = VehicleType.valueOf(fields[2]);
                LocalDateTime entry = LocalDateTime.parse(fields[3], TIME_FORMAT);
                Vehicle vehicle = switch (type) {
                    case CAR -> new Car(fields[1], entry);
                    case TRUCK -> new Truck(fields[1], entry);
                    case MOTORCYCLE -> new Motorcycle(fields[1], entry);
                };
                loaded.put(fields[0], vehicle);
            } catch (RuntimeException e) {
                throw new IOException("주차 상태 CSV " + (i + 2) + "행 오류", e);
            }
        }

        for (ParkingSlot slot : slots) {
            slot.releaseVehicle();
            Vehicle vehicle = loaded.get(slot.getSlotId());
            if (vehicle != null) {
                slot.assignVehicle(vehicle);
            }
        }
    }

    private byte[] stateBytes(List<ParkingSlot> slots) {
        StringBuilder csv = new StringBuilder(STATE_HEADER).append('\n');
        for (ParkingSlot slot : slots) {
            if (!slot.isOccupied()) {
                continue;
            }
            Vehicle vehicle = slot.getVehicle();
            csv.append(slot.getSlotId()).append(',')
               .append(vehicle.getPlate()).append(',')
               .append(vehicle.getType().name()).append(',')
               .append(vehicle.getEntryTime().format(TIME_FORMAT)).append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] historyBytes(Receipt receipt, byte[] previous) {
        StringBuilder csv = new StringBuilder();
        if (previous == null || previous.length == 0) {
            csv.append(HISTORY_HEADER).append('\n');
        } else if (previous[previous.length - 1] != '\n') {
            csv.append('\n');
        }
        csv.append(receipt.getPlate()).append(',')
           .append(receipt.getType().name()).append(',')
           .append(receipt.getSlotId()).append(',')
           .append(receipt.getEntryTime().format(TIME_FORMAT)).append(',')
           .append(receipt.getExitTime().format(TIME_FORMAT)).append(',')
           .append(receipt.getDurationMinutes()).append(',')
           .append(receipt.getFee()).append('\n');
        byte[] addition = csv.toString().getBytes(StandardCharsets.UTF_8);
        if (previous == null) {
            return addition;
        }
        byte[] result = Arrays.copyOf(previous, previous.length + addition.length);
        System.arraycopy(addition, 0, result, previous.length, addition.length);
        return result;
    }

    private void ensureNoPendingExit() throws IOException {
        if (!Files.notExists(journalPath)) {
            throw new IOException("미완료 출차 복구 파일이 남아 있습니다.");
        }
    }

    public void saveState(List<ParkingSlot> slots) throws IOException {
        ensureNoPendingExit();
        replaceFile(statePath, stateBytes(slots));
    }

    // 두 CSV의 기존 내용을 복구 파일에 남기고 두 파일을 순서대로 교체한다.
    public void saveExit(Receipt receipt, List<ParkingSlot> slots) throws IOException {
        ensureNoPendingExit();
        byte[] previousHistory = readOptional(historyPath);
        byte[] previousState = readOptional(statePath);
        byte[] nextHistory = historyBytes(receipt, previousHistory);
        byte[] nextState = stateBytes(slots);

        String payload = JOURNAL_HEADER + "\n" + encode(previousHistory)
                + "\n" + encode(previousState) + "\n";
        String journal = payload + checksum(payload) + "\n";
        replaceFile(journalPath, journal.getBytes(StandardCharsets.UTF_8));

        try {
            replaceFile(historyPath, nextHistory);
            replaceFile(statePath, nextState);
            // 복구 파일 삭제가 출차 저장의 완료 지점이다.
            Files.delete(journalPath);
        } catch (IOException e) {
            try {
                recoverPendingExit();
            } catch (IOException recoveryError) {
                e.addSuppressed(recoveryError);
            }
            throw e;
        }
    }

    // 프로그램 시작 시 미완료 출차를 이전 상태로 되돌린다.
    public void recoverPendingExit() throws IOException {
        if (Files.notExists(journalPath)) {
            return;
        }
        if (!Files.isRegularFile(journalPath)) {
            throw new IOException("출차 복구 파일을 읽을 수 없습니다.");
        }
        List<String> rows = Files.readAllLines(journalPath, StandardCharsets.UTF_8);
        if (rows.size() != 4 || !JOURNAL_HEADER.equals(rows.get(0))) {
            throw new IOException("출차 복구 파일 형식 오류");
        }
        String payload = String.join("\n", rows.subList(0, 3)) + "\n";
        if (!checksum(payload).equals(rows.get(3))) {
            throw new IOException("출차 복구 파일 검증값 불일치");
        }
        byte[] previousHistory;
        byte[] previousState;
        try {
            previousHistory = decode(rows.get(1));
            previousState = decode(rows.get(2));
        } catch (IllegalArgumentException e) {
            throw new IOException("출차 복구 파일 데이터 오류", e);
        }
        restoreFile(historyPath, previousHistory);
        restoreFile(statePath, previousState);
        Files.delete(journalPath);
    }

    // null은 저장 전 파일이 없었다는 뜻이다.
    private byte[] readOptional(Path path) throws IOException {
        if (Files.notExists(path)) {
            return null;
        }
        if (!Files.isRegularFile(path)) {
            throw new IOException("일반 파일이 아닙니다: " + path.getFileName());
        }
        return Files.readAllBytes(path);
    }

    private String checksum(String value) {
        CRC32 crc = new CRC32();
        crc.update(value.getBytes(StandardCharsets.UTF_8));
        return Long.toHexString(crc.getValue());
    }

    private String encode(byte[] bytes) {
        return bytes == null ? "-" : Base64.getEncoder().encodeToString(bytes);
    }

    private byte[] decode(String value) {
        return value.equals("-") ? null : Base64.getDecoder().decode(value);
    }

    private void restoreFile(Path path, byte[] previous) throws IOException {
        byte[] current = readOptional(path);
        if (Arrays.equals(previous, current)) {
            return;
        }
        if (previous == null) {
            Files.deleteIfExists(path);
        } else {
            replaceFile(path, previous);
        }
    }

    // 같은 폴더에 임시 파일을 완성한 뒤 원자적 교체를 요청한다.
    private void replaceFile(Path target, byte[] data) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), "parking-", ".tmp");
        try {
            Files.write(temp, data);
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
    }
}