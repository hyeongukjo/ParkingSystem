package backend;

import java.time.LocalDateTime;
import api.VehicleType;


/**
 * 승용차 클래스
 */

public class Car extends Vehicle {

	public Car(String plate, LocalDateTime entryTime) {
		super(plate, entryTime);
		// TODO Auto-generated constructor stub
	}

	@Override
	public VehicleType getType() {
	    return VehicleType.CAR;
	}

	@Override
	public String getDisplayName() {
	    return "승용차";
	}

}
