
package backendtest;

import java.time.LocalDateTime;

import api.VehicleType;
import backend.Vehicle;
import backend.Car;
import backend.Truck;
import backend.Motorcycle;

public class VehicleTest {

    public static void main(String[] args) {

        LocalDateTime time =
                LocalDateTime.of(2026, 12, 1, 10, 0);

        Vehicle[] vehicles = {
            new Car("12가3456", time),
            new Truck("34나5678", time),
            new Motorcycle("56다7890", time)
        };

        VehicleType[] types = {
            VehicleType.CAR,
            VehicleType.TRUCK,
            VehicleType.MOTORCYCLE
        };

        String[] names = {"승용차", "트럭", "이륜차"};
        String[] plates = {"12가3456", "34나5678", "56다7890"};

        for (int i = 0; i < vehicles.length; i++) {

            Vehicle v = vehicles[i];
            

            if (v.getType() != types[i]
                    || !names[i].equals(v.getDisplayName())
                    || !plates[i].equals(v.getPlate())
                    || !time.equals(v.getEntryTime())) {

                throw new AssertionError(
                        "차량 정보 테스트 실패: " + names[i]);
            }

            System.out.println(v.getPlate() + " / "
                    + v.getType() + " / "
                    + v.getDisplayName() + " : PASS");
        }

        System.out.println("전체 차량 클래스 테스트 통과");
    }
}
