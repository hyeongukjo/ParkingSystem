package backend;

import java.time.LocalDateTime;
import api.VehicleType;


/**
 * 트럭 클래스
 */
public class Truck extends Vehicle {

	public Truck(String plate, LocalDateTime entryTime) {
		super(plate, entryTime);
		// TODO Auto-generated constructor stub
	}

	@Override
	public VehicleType getType() {
	    return VehicleType.TRUCK;
	}

	@Override
	public String getDisplayName() {
	    return "트럭";
	}

}
