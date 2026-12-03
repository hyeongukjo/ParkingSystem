package backendtest;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import api.Receipt;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import api.ParkingException;
import api.ParkingService;
import api.SlotInfo;
import api.VehicleType;

import backend.ParkingServiceImpl;

public class ParkingServiceTest {

	public static void main(String[] args)
	        throws ParkingException, IOException {

        // 테스트 시작 시각을 오전 10시로 설정
        TestClock clock = new TestClock(
                new AtomicReference<>(
                        Instant.parse("2026-12-02T01:00:00Z")),
                ZoneId.of("Asia/Seoul"));

        Path directory =
                Files.createTempDirectory("parking-service-test-");

        // 테스트 종료 후 임시 파일 및 폴더 삭제
        directory.toFile().deleteOnExit();

        directory.resolve("parking_state.csv")
                .toFile().deleteOnExit();

        directory.resolve("parking_history.csv")
                .toFile().deleteOnExit();

        ParkingService service =
                new ParkingServiceImpl(clock, directory);
        List<SlotInfo> initialSlots = service.getSlots();

        // 1. 전체 주차 공간 수 검사
        check(initialSlots.size() == 40,
                "전체 주차 공간 40개 생성");

        // 2. 공간 식별자 및 초기 상태 검사
        for (int i = 0; i < 40; i++) {

            SlotInfo slot = initialSlots.get(i);

            String expectedId = String.format(
                    Locale.ROOT, "%c-%02d",
                    (char) ('A' + i / 10), i % 10 + 1);

            if (!expectedId.equals(slot.getSlotId())
                    || slot.isOccupied()
                    || slot.getPlate() != null
                    || slot.getType() != null
                    || slot.getEntryTime() != null
                    || slot.getElapsedMinutes() != null
                    || slot.getEstimatedFee() != null) {

                throw new AssertionError(
                        "초기 공간 정보 오류: " + expectedId);
            }
        }

        System.out.println(
                "공간 식별자 순서 및 초기 빈 상태 : PASS");

        // 3. 승용차 입차 및 공백 제거 검사
        SlotInfo car = service.enter(
                "12가 3456", VehicleType.CAR);

        check(car.isOccupied()
                && "A-01".equals(car.getSlotId())
                && "12가3456".equals(car.getPlate())
                && car.getType() == VehicleType.CAR
                && LocalDateTime.of(2026, 12, 2, 10, 0)
                        .equals(car.getEntryTime())
                && Long.valueOf(0).equals(car.getElapsedMinutes())
                && Long.valueOf(1000).equals(car.getEstimatedFee()),
                "승용차 입차 및 공백 제거");

        // 4. 트럭 입차 검사
        SlotInfo truck = service.enter(
                "34나5678", VehicleType.TRUCK);

        check("A-02".equals(truck.getSlotId())
                && truck.getType() == VehicleType.TRUCK,
                "트럭 입차 및 자동 배정");

        // 5. 이륜차 입차 검사
        SlotInfo motorcycle = service.enter(
                "56다7890", VehicleType.MOTORCYCLE);

        check("A-03".equals(motorcycle.getSlotId())
                && motorcycle.getType() == VehicleType.MOTORCYCLE,
                "이륜차 입차 및 자동 배정");

        // 6. 차량 검색 검사
        check(service.findByPlate("12가 3456")
                .orElseThrow().getSlotId().equals("A-01"),
                "차량번호 검색");

        // 7. 존재하지 않는 차량 및 잘못된 검색 검사
        check(service.findByPlate("99라9999").isEmpty()
                && service.findByPlate(null).isEmpty()
                && service.findByPlate("ABC").isEmpty(),
                "검색 결과 없음 및 잘못된 검색");

        // 8. 기존 조회 데이터가 변경되지 않는지 검사
        check(!initialSlots.get(0).isOccupied(),
                "기존 조회 데이터 유지");

        // 9. 테스트 시각을 60분 증가
        clock.advanceMinutes(60);

        SlotInfo detail = service.findByPlate(
                "12가3456").orElseThrow();

        check(Long.valueOf(60).equals(detail.getElapsedMinutes())
                && Long.valueOf(2500).equals(detail.getEstimatedFee()),
                "60분 경과 및 예상 요금 갱신");

        // 10. 전체 주차 공간 조회 데이터 갱신 검사
        SlotInfo current = service.getSlots().get(0);

        check(current.isOccupied()
                && Long.valueOf(60).equals(current.getElapsedMinutes())
                && Long.valueOf(2500).equals(current.getEstimatedFee()),
                "전체 공간 조회 정보 갱신");

        // 11. 중복 입차 검사
        expectEnterFailure(service, "12가 3456",
                VehicleType.TRUCK, "중복 입차 거부");

        // 12. 잘못된 차량번호 검사
        expectEnterFailure(service, "ABC",
                VehicleType.CAR, "잘못된 번호판 거부");

        // 13. 차량번호가 null인 경우 검사
        expectEnterFailure(service, null,
                VehicleType.CAR, "null 번호판 거부");

        // 14. 차종이 null인 경우 검사
        expectEnterFailure(service, "78라1234",
                null, "null 차종 거부");

        // 15. 실패한 입차 요청 이후 기존 상태 검사
        check(service.getSlots().stream()
                .filter(SlotInfo::isOccupied).count() == 3
                && !service.getSlots().get(3).isOccupied(),
                "실패한 요청 후 기존 상태 유지");

        // 16. 남은 주차 공간 37개 채우기
        for (int i = 0; i < 37; i++) {

            String plate = String.format(
                    Locale.ROOT, "99마%04d", i);

            service.enter(plate, VehicleType.CAR);
        }

        check(service.getSlots().stream()
                .allMatch(SlotInfo::isOccupied)
                && "D-10".equals(
                    service.findByPlate("99마0036")
                    .orElseThrow().getSlotId()),
                "40개 주차 공간 만차 및 마지막 공간 배정");

        // 17. 만차 상태에서 추가 입차 검사
        expectEnterFailure(service, "88바8888",
                VehicleType.CAR, "만차 입차 거부");

        // 18. 만차 입차 실패 이후 기존 상태 검사
        check(service.getSlots().stream()
                .filter(SlotInfo::isOccupied).count() == 40
                && service.findByPlate("88바8888").isEmpty(),
                "만차 실패 후 상태 유지");


     // 19. 출차 기록 초기 상태 검사
     check(service.getHistory().isEmpty(),
             "초기 출차 기록 없음");

     // 20. 정상 출차 및 최종 요금 검사
     Receipt receipt = service.exit("12가 3456");

     check("12가3456".equals(receipt.getPlate())
             && receipt.getType() == VehicleType.CAR
             && "A-01".equals(receipt.getSlotId())
             && LocalDateTime.of(2026, 12, 2, 10, 0)
                     .equals(receipt.getEntryTime())
             && LocalDateTime.of(2026, 12, 2, 11, 0)
                     .equals(receipt.getExitTime())
             && receipt.getDurationMinutes() == 60
             && receipt.getFee() == 2500,
             "정상 출차 및 최종 요금");

     // 21. 출차 후 공간 해제 검사
     check(service.findByPlate("12가3456").isEmpty()
             && !service.getSlots().get(0).isOccupied(),
             "출차 후 공간 해제");

     // 22. 출차 기록 등록 검사
     check(service.getHistory().size() == 1
             && service.getHistory().get(0) == receipt,
             "출차 기록 등록");

     // 23. 이미 출차한 차량의 재출차 요청
     try {
         service.exit("12가3456");

         throw new AssertionError(
                 "미등록 차량 출차 실패");

     } catch (ParkingException e) {

         check(service.getHistory().size() == 1,
                 "미등록 차량 출차 거부");
     }

     // 24. 출차로 해제된 공간에 차량 재배정
     check("A-01".equals(service.enter(
             "88바8888", VehicleType.CAR).getSlotId()),
             "해제 공간 재배정");

     // 25. 최근 출차 시각순 기록 검사
     clock.advanceMinutes(10);

     Receipt second = service.exit("34나5678");

     check(second.getDurationMinutes() == 70
             && second.getFee() == 3000
             && service.getHistory().get(0) == second,
             "최근 출차 시각순 기록");

     // 26. 입차 시각보다 이전인 출차 시각 검사
     clock.advanceMinutes(-130);

     try {
         service.exit("56다7890");

         throw new AssertionError(
                 "역순 시각 출차 검사 실패");

     } catch (ParkingException e) {

         check(service.findByPlate("56다7890").isPresent()
                 && service.getHistory().size() == 2,
                 "역순 시각 출차 거부 및 상태 유지");
     }

     System.out.println(
             "전체 입·출차 및 차량 조회 테스트 통과");

    }

    // 예상 결과와 실제 결과 비교
    private static void check(boolean condition, String name) {

        if (!condition) {
            throw new AssertionError(name + " 실패");
        }

        System.out.println(name + " : PASS");
    }

    // 실패해야 하는 입차 요청을 검사
    private static void expectEnterFailure(
            ParkingService service, String plate,
            VehicleType type, String name) {

        try {
            service.enter(plate, type);

            throw new AssertionError(name + " 실패");

        } catch (ParkingException e) {
            System.out.println(name + " : PASS");
        }
    }

    // 실제로 기다리지 않고 시간 흐름을 재현하는 테스트 전용 Clock
    private static class TestClock extends Clock {

        private final AtomicReference<Instant> time;
        private final ZoneId zone;

        TestClock(AtomicReference<Instant> time, ZoneId zone) {
            this.time = time;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new TestClock(time, zone);
        }

        @Override
        public Instant instant() {
            return time.get();
        }

        void advanceMinutes(long minutes) {
            time.updateAndGet(
                    value -> value.plusSeconds(minutes * 60));
        }
    }
}
