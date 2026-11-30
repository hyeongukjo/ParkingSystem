package api;

import java.util.List;
import java.util.Optional;

/**
 * 프론트엔드와 백엔드를 잇는 유일한 공용 인터페이스 (명세서 5.1).
 * 프론트엔드는 이 인터페이스의 메서드로만 백엔드 기능을 호출한다.
 * 구현체: backend.ParkingServiceImpl(실제), frontend.MockParkingService(개발용).
 */
public interface ParkingService {

    /**
     * 차량을 입차시키고 빈 공간을 식별자 순서(A-01 → D-10)에 따라 배정한다.
     *
     * @param plate 차량번호 (백엔드는 공백을 모두 제거한 값으로 저장·비교)
     * @param type  차량 유형
     * @return 배정된 공간의 정보
     * @throws ParkingException 잘못된 입력, 중복 입차, 만차, 저장 실패 시
     */
    SlotInfo enter(String plate, VehicleType type) throws ParkingException;

    /**
     * 차량을 출차시키고 요금을 계산한다. 기록 저장이 성공해야 공간 해제가 확정된다.
     *
     * @param plate 차량번호
     * @return 출차 결과 (공간 번호, 차종, 이용 시간, 확정 요금 포함)
     * @throws ParkingException 미등록 차량, 요금 계산 오류, 저장 실패 시
     */
    Receipt exit(String plate) throws ParkingException;

    /**
     * 전체 40개 공간의 상태를 반환한다. 빈 공간도 포함하며 A-01부터 D-10까지 식별자 순서로 정렬한다.
     */
    List<SlotInfo> getSlots();

    /**
     * 현재 주차 중인 차량을 차량번호로 검색한다.
     *
     * @return 차량이 있으면 해당 공간 정보, 없으면 Optional.empty()
     */
    Optional<SlotInfo> findByPlate(String plate);

    /**
     * 완료된 출차 기록을 최근 출차 시각순으로 반환한다. 기록이 없으면 빈 목록을 반환한다.
     */
    List<Receipt> getHistory();
}
