package backendtest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;

import api.ParkingException;
import api.VehicleType;
import backend.ParkingServiceImpl;

/** 실제 CSV 저장, 재실행 복원 및 저장 오류를 검증한다. */
public class HistoryRepositoryTest {

    private static final String STATE_HEADER = "slotId,plate,type,entryTime";
    private static final String HISTORY_HEADER =
            "plate,type,slotId,entryTime,exitTime,durationMinutes,fee";
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-04T01:00:00Z"), ZoneId.of("Asia/Seoul"));

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("parking-final-test-");
        try {
            testStorage(directory.resolve("normal"));
            testReadErrors(directory.resolve("bad-read"));
            testWriteErrors(directory.resolve("bad-write"));
            testRecovery(directory.resolve("recovery"));
            System.out.println("전체 CSV 저장·복원 및 오류 처리 테스트 통과");
        } finally {
            // 테스트 전용 폴더만 삭제한다.
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void testStorage(Path dir) throws Exception {
        Files.createDirectory(dir);
        Path state = dir.resolve("parking_state.csv");
        Path history = dir.resolve("parking_history.csv");
        ParkingServiceImpl first = new ParkingServiceImpl(CLOCK, dir);
        check(first.getStorageError() == null && first.getSlots().size() == 40
                && first.getHistory().isEmpty(), "파일 없음: 정상 초기화");
        first.enter("12가 3456", VehicleType.CAR);
        first.enter("34나5678", VehicleType.TRUCK);
        check(!Files.exists(history) && Files.readAllLines(state).equals(List.of(
                STATE_HEADER, "A-01,12가3456,CAR,2026-12-04T10:00:00",
                "A-02,34나5678,TRUCK,2026-12-04T10:00:00")), "입차 CSV 저장");
        // 새 서비스 객체로 프로그램 재실행을 재현한다.
        Clock later = Clock.offset(CLOCK, java.time.Duration.ofHours(1));
        ParkingServiceImpl second = new ParkingServiceImpl(later, dir);
        var restored = second.findByPlate("34나 5678").orElseThrow();
        check(second.getStorageError() == null && restored.getSlotId().equals("A-02")
                && restored.getType() == VehicleType.TRUCK
                && restored.getElapsedMinutes() == 60 && restored.getEstimatedFee() == 2500,
                "재실행 후 공간·차종·시간·요금 복원");
        expectFailure(() -> second.enter("12가3456", VehicleType.CAR), "복원 후 중복 입차 거부");
        second.exit("12가3456");
        second.exit("34나5678");
        check(Files.readAllLines(history).equals(List.of(HISTORY_HEADER,
                "12가3456,CAR,A-01,2026-12-04T10:00:00,2026-12-04T11:00:00,60,2500",
                "34나5678,TRUCK,A-02,2026-12-04T10:00:00,2026-12-04T11:00:00,60,2500")),
                "출차 기록 누적 및 헤더 유지");
        check(Files.readAllLines(state).equals(List.of(STATE_HEADER)), "전체 출차 후 빈 상태 저장");
        ParkingServiceImpl third = new ParkingServiceImpl(later, dir);
        check(third.getStorageError() == null && third.getHistory().size() == 2
                && third.getSlots().stream().noneMatch(s -> s.isOccupied()), "빈 공간과 출차 기록 복원");
        check(third.enter("56다7890", VehicleType.MOTORCYCLE).getSlotId().equals("A-01"),
                "복원 후 정상 입차 및 공간 재사용");
        check(!Files.exists(dir.resolve("parking_exit.pending")), "정상 출차 복구 파일 정리");
    }

    private static void testReadErrors(Path dir) throws Exception {
        Files.createDirectory(dir);
        Path state = dir.resolve("parking_state.csv");
        Path history = dir.resolve("parking_history.csv");
        String goodState = STATE_HEADER + "\nA-01,12가3456,CAR,2026-12-04T10:00:00\n";
        // 중복 번호, 존재하지 않는 공간, 잘못된 날짜, 잘못된 차종을 검사한다.
        for (String badRow : List.of("A-02,12가3456,TRUCK,2026-12-04T10:00:00",
                "E-01,34나5678,CAR,2026-12-04T10:00:00",
                "A-02,34나5678,CAR,2026-02-30T10:00:00",
                "A-02,34나5678,BUS,2026-12-04T10:00:00",
                "A-01,34나5678,TRUCK,2026-12-04T10:00:00")) {
            Files.writeString(state, goodState + badRow + "\n");
            byte[] before = Files.readAllBytes(state);
            ParkingServiceImpl service = new ParkingServiceImpl(CLOCK, dir);
            if (service.getStorageError() == null || service.getSlots().stream().anyMatch(s -> s.isOccupied())) {
                throw new AssertionError("잘못된 주차 상태 복원: " + badRow);
            }
            try {
                service.enter("88바8888", VehicleType.CAR);
                throw new AssertionError("오류 상태 입차 허용");
            } catch (ParkingException expected) { }
            if (!Arrays.equals(before, Files.readAllBytes(state))) {
                throw new AssertionError("손상 파일 덮어쓰기");
            }
        }
        check(true, "잘못된 주차 상태 5종: 전체 복원 거부 및 원본 보호");
        Files.writeString(state, goodState);
        Files.writeString(history, HISTORY_HEADER + "\n12가3456,CAR,A-01,2026-12-04T09:00:00,2026-12-04T10:00:00,60,999\n");
        byte[] badHistory = Files.readAllBytes(history);
        ParkingServiceImpl service = new ParkingServiceImpl(CLOCK, dir);
        check(service.getStorageError() != null && service.getHistory().isEmpty()
                && service.findByPlate("12가3456").isPresent(), "출차 기록 오류: 정상 주차 상태만 복원");
        expectFailure(() -> service.exit("12가3456"), "읽기 오류 발생 후 출차 제한");
        check(Arrays.equals(badHistory, Files.readAllBytes(history))
                && Files.readString(state).equals(goodState), "읽기 실패 파일 보존");
    }

    private static void testWriteErrors(Path dir) throws Exception {
        Files.createDirectory(dir);
        Path state = dir.resolve("parking_state.csv");
        Path history = dir.resolve("parking_history.csv");
        ParkingServiceImpl service = new ParkingServiceImpl(CLOCK, dir);
        service.enter("12가3456", VehicleType.CAR);
        service.exit("12가3456");
        service.enter("34나5678", VehicleType.TRUCK);
        byte[] beforeState = Files.readAllBytes(state);
        byte[] beforeHistory = Files.readAllBytes(history);
        Path backup = dir.resolve("backup.csv");
        Files.move(state, backup);
        Files.createDirectory(state);
        try {
            expectFailure(() -> service.enter("56다7890", VehicleType.CAR), "주차 상태 저장 실패: 입차 거부");
            expectFailure(() -> service.exit("34나5678"), "주차 상태 저장 실패: 출차 거부");
            check(service.findByPlate("56다7890").isEmpty() && service.findByPlate("34나5678").isPresent()
                    && service.getHistory().size() == 1 && Arrays.equals(beforeHistory, Files.readAllBytes(history)),
                    "상태 저장 실패 후 메모리 및 출차 기록 유지");
        } finally {
            Files.delete(state);
            Files.move(backup, state);
        }
        Files.move(history, backup);
        Files.createDirectory(history);
        try {
            expectFailure(() -> service.exit("34나5678"), "출차 기록 저장 실패: 출차 거부");
            check(Arrays.equals(beforeState, Files.readAllBytes(state)) && service.findByPlate("34나5678").isPresent(),
                    "기록 저장 실패 후 주차 상태 유지");
        } finally {
            Files.delete(history);
            Files.move(backup, history);
        }
        service.exit("34나5678");
        check(service.getHistory().size() == 2 && Files.readAllLines(state).size() == 1, "오류 해결 후 정상 출차");
    }

    private static void testRecovery(Path dir) throws Exception {
        Files.createDirectory(dir);
        Path state = dir.resolve("parking_state.csv");
        Path history = dir.resolve("parking_history.csv");
        Path pending = dir.resolve("parking_exit.pending");
        ParkingServiceImpl service = new ParkingServiceImpl(CLOCK, dir);
        service.enter("12가3456", VehicleType.CAR);
        byte[] beforeState = Files.readAllBytes(state);
        // 첫 출차가 두 파일을 갱신한 뒤 완료 표시 전에 중단된 상황을 재현한다.
        writeJournal(pending, null, beforeState);
        Files.writeString(history, HISTORY_HEADER + "\n12가3456,CAR,A-01,2026-12-04T10:00:00,2026-12-04T10:00:00,0,1000\n");
        Files.writeString(state, STATE_HEADER + "\n");
        ParkingServiceImpl restored = new ParkingServiceImpl(CLOCK, dir);
        check(restored.getStorageError() == null && restored.findByPlate("12가3456").isPresent()
                && restored.getHistory().isEmpty() && !Files.exists(history) && !Files.exists(pending)
                && Arrays.equals(beforeState, Files.readAllBytes(state)), "미완료 첫 출차 복구 (기록 파일 삭제)");
        restored.exit("12가3456");
        restored.enter("34나5678", VehicleType.TRUCK);
        byte[] oldState = Files.readAllBytes(state);
        byte[] oldHistory = Files.readAllBytes(history);
        writeJournal(pending, oldHistory, oldState);
        Files.writeString(history, "34나5678,TRUCK,A-01,2026-12-04T10:00:00,2026-12-04T10:00:00,0,1000\n",
                java.nio.file.StandardOpenOption.APPEND);
        ParkingServiceImpl partial = new ParkingServiceImpl(CLOCK, dir);
        check(partial.getStorageError() == null && partial.getHistory().size() == 1
                && partial.findByPlate("34나5678").isPresent() && Arrays.equals(oldHistory, Files.readAllBytes(history))
                && !Files.exists(pending), "기록만 저장된 미완료 출차 복구");
        // 복구 파일 손상 시 정상 파일은 덮어쓰지 않아야 한다.
        Files.writeString(pending, "corrupt\n");
        ParkingServiceImpl blocked = new ParkingServiceImpl(CLOCK, dir);
        check(blocked.getStorageError() != null && Files.exists(pending)
                && Arrays.equals(oldHistory, Files.readAllBytes(history))
                && Arrays.equals(oldState, Files.readAllBytes(state)), "손상 복구 파일: 원본 보호");
        expectFailure(() -> blocked.enter("99가9999", VehicleType.CAR), "복구 실패 후 입차 제한");
        // 정상 복구 파일이 있어도 대상 파일에 접근할 수 없는 상황을 재현한다.
        writeJournal(pending, oldHistory, oldState);
        Path backup = dir.resolve("state-backup.csv");
        Files.move(state, backup);
        Files.createDirectory(state);
        try {
            ParkingServiceImpl failed = new ParkingServiceImpl(CLOCK, dir);
            check(failed.getStorageError() != null && Files.exists(pending), "복구 실패 시 복구 파일 유지");
            expectFailure(() -> failed.enter("99가9999", VehicleType.CAR), "복구 실패 후 추가 작업 차단");
        } finally {
            Files.delete(state);
            Files.move(backup, state);
        }
        ParkingServiceImpl retry = new ParkingServiceImpl(CLOCK, dir);
        check(retry.getStorageError() == null && retry.getHistory().size() == 1
                && retry.findByPlate("34나5678").isPresent() && !Files.exists(pending), "재실행 후 복구 재시도 성공");
    }

    // 테스트에서만 미완료 출차의 복구 파일을 직접 구성한다.
    private static void writeJournal(Path path, byte[] history, byte[] state) throws Exception {
        String payload = "PARKING_EXIT_V1\n" + encode(history) + "\n" + encode(state) + "\n";
        CRC32 crc = new CRC32();
        crc.update(payload.getBytes(StandardCharsets.UTF_8));
        Files.writeString(path, payload + Long.toHexString(crc.getValue()) + "\n");
    }

    private static String encode(byte[] bytes) {
        return bytes == null ? "-" : Base64.getEncoder().encodeToString(bytes);
    }

    @FunctionalInterface
    private interface Request { void run() throws ParkingException; }

    private static void expectFailure(Request request, String name) {
        try {
            request.run();
            throw new AssertionError(name + " 실패");
        } catch (ParkingException e) {
            System.out.println(name + " : PASS");
        }
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError(name + " 실패");
        }
        System.out.println(name + " : PASS");
    }
}
