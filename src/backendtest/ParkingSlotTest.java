package backendtest;


import java.time.LocalDateTime;

import backend.Car;
import backend.Truck;
import backend.Vehicle;
import backend.ParkingSlot;

public class ParkingSlotTest {

    public static void main(String[] args) {

        LocalDateTime time =
                LocalDateTime.of(2026, 12, 2, 10, 0);

        ParkingSlot slot = new ParkingSlot("A-01");

        Vehicle car = new Car("12가3456", time);
        Vehicle truck = new Truck("34나5678", time);

        // 1. 주차 공간 초기 상태 검사
        check("A-01".equals(slot.getSlotId())
                && !slot.isOccupied()
                && slot.getVehicle() == null,
                "주차 공간 초기 상태");

        // 2. 차량 배정 검사
        slot.assignVehicle(car);

        check(slot.isOccupied()
                && slot.getVehicle() == car,
                "차량 배정");

        // 3. 이미 사용 중인 공간에 차량 배정 시도
        try {
            slot.assignVehicle(truck);

            throw new AssertionError(
                    "중복 배정 방지 실패");

        } catch (IllegalStateException e) {
            check(slot.getVehicle() == car,
                    "중복 배정 방지 및 기존 차량 유지");
        }

        // 4. 주차 공간 해제 검사
        slot.releaseVehicle();

        check(!slot.isOccupied()
                && slot.getVehicle() == null,
                "주차 공간 해제");

        // 5. 잘못된 차량 정보 배정 시도
        try {
            slot.assignVehicle(null);

            throw new AssertionError(
                    "null 차량 배정 방지 실패");

        } catch (IllegalArgumentException e) {
            check(!slot.isOccupied(),
                    "null 차량 배정 방지");
        }

        // 6. 해제된 공간에 새로운 차량 배정
        slot.assignVehicle(truck);

        check(slot.isOccupied()
                && slot.getVehicle() == truck,
                "빈 공간 재배정");

        System.out.println(
                "전체 주차 공간 테스트 통과");
    }

    // 예상 결과와 실제 결과 비교
    private static void check(boolean condition,
                              String name) {

        if (!condition) {
            throw new AssertionError(name + " 실패");
        }

        System.out.println(name + " : PASS");
    }
}
