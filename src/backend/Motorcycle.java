package backend;

import java.time.LocalDateTime;
import api.VehicleType;


/**
 * 이륜차 클래스
 */
public class Motorcycle extends Vehicle {

	public Motorcycle(String plate, LocalDateTime entryTime) {
		super(plate, entryTime);
		// TODO Auto-generated constructor stub
	}

	@Override
	public VehicleType getType() {
	    return VehicleType.MOTORCYCLE;
	}

	@Override
	public String getDisplayName() {
	    return "이륜차";
	}

}
