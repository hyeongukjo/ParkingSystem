package backendtest;


import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import api.ParkingException;
import api.ParkingService;
import api.VehicleType;
import backend.ParkingServiceImpl;

public class HistoryRepositoryTest {

    public static void main(String[] args) throws Exception {

        // 테스트용 임시 저장 폴더 생성
        Path directory =
                Files.createTempDirectory("parking-file-test-");

        Path state = directory.resolve("parking_state.csv");
        Path history = directory.resolve("parking_history.csv");

        // 테스트 종료 후 임시 파일 삭제
        directory.toFile().deleteOnExit();
        state.toFile().deleteOnExit();
        history.toFile().deleteOnExit();

        // 테스트 시각을 오전 10시로 고정
        Clock clock = Clock.fixed(
                Instant.parse("2026-12-03T01:00:00Z"),
                ZoneId.of("Asia/Seoul"));

        ParkingService service =
                new ParkingServiceImpl(clock, directory);

        // 1. 차량 두 대 입차 및 CSV 저장 확인
        service.enter("12가 3456", VehicleType.CAR);
        service.enter("34나5678", VehicleType.TRUCK);

        List<String> rows =
                Files.readAllLines(state, StandardCharsets.UTF_8);

        check(rows.equals(List.of(
                "slotId,plate,type,entryTime",
                "A-01,12가3456,CAR,2026-12-03T10:00:00",
                "A-02,34나5678,TRUCK,2026-12-03T10:00:00")),
                "입차 시 CSV 형식 및 현재 상태 저장");

        // 2. 첫 번째 차량 출차 후 CSV 확인
        service.exit("12가3456");

        check(Files.readAllLines(
                state, StandardCharsets.UTF_8).equals(List.of(
                "slotId,plate,type,entryTime",
                "A-02,34나5678,TRUCK,2026-12-03T10:00:00")),
                "출차 차량 제외 및 기존 차량 유지");

        // 3. 모든 차량 출차 후 CSV 확인
        service.exit("34나5678");

        check(Files.readAllLines(
                state, StandardCharsets.UTF_8).equals(
                List.of("slotId,plate,type,entryTime")),
                "빈 주차장 저장");

        // 4. 새로운 차량 입차
        service.enter("56다7890", VehicleType.MOTORCYCLE);

        check(service.findByPlate("56다7890")
                .orElseThrow().getSlotId().equals("A-01"),
                "출차 후 빈 공간 재사용");

        // 5. 저장 오류를 발생시키기 위한 파일 백업
        byte[] before = Files.readAllBytes(state);

        Path backup =
                directory.resolve("state-backup.csv");

        Files.move(state, backup);
        Files.createDirectory(state);

        try {

            // 입차 시 파일 저장 실패 검사
            try {
                service.enter("78라1234", VehicleType.CAR);

                throw new AssertionError(
                        "입차 저장 실패 검사 실패");

            } catch (ParkingException e) {

                check(service.findByPlate("78라1234").isEmpty(),
                        "입차 저장 실패 후 배정 취소");
            }

            // 출차 시 파일 저장 실패 검사
            try {
                service.exit("56다7890");

                throw new AssertionError(
                        "출차 저장 실패 검사 실패");

            } catch (ParkingException e) {

                check(service.findByPlate("56다7890").isPresent()
                        && service.getHistory().size() == 2,
                        "출차 저장 실패 후 기존 상태 유지");
            }

        } finally {

            // 테스트용 파일을 원래 상태로 복구
            Files.delete(state);
            Files.move(backup, state);
        }

        check(java.util.Arrays.equals(
                before, Files.readAllBytes(state)),
                "테스트용 원본 상태 파일 복구");

        System.out.println(
                "현재 주차 상태 저장 테스트 통과");

        System.out.println(
                "테스트 파일 위치: " + directory);
    }

    private static void check(boolean condition, String name) {

        if (!condition) {
            throw new AssertionError(name + " 실패");
        }

        System.out.println(name + " : PASS");
    }
}

